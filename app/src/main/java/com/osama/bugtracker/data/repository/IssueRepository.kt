/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueRepository.kt
 * Purpose: Implements offline-first issue CRUD and safe, failure-isolated synchronization.
 * Author: Abdulmalik Mohsen
 */
package com.osama.bugtracker.data.repository

import com.osama.bugtracker.data.local.IssueDao
import com.osama.bugtracker.data.local.IssueEntity
import com.osama.bugtracker.data.local.IssuePriority
import com.osama.bugtracker.data.local.IssueStatus
import com.osama.bugtracker.data.local.SyncState
import com.osama.bugtracker.data.remote.IssueApi
import com.osama.bugtracker.data.remote.RemoteIssue
import com.osama.bugtracker.data.remote.buildIssueRequest
import com.osama.bugtracker.data.remote.toRemoteIssue
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.Flow

private const val NETWORK_ERROR = "Connection problem. Your change will sync later."
private const val REJECTED_ERROR = "The server could not accept this change."
private const val UNKNOWN_ERROR = "Synchronization could not be completed."
private const val MISSING_ERROR = "The remote record is no longer available."

/** Small, display-safe outcome of a synchronization run. */
sealed interface SyncResult {
    /** All attempted work completed without errors. */
    data object Success : SyncResult

    /** At least one issue failed; the message is suitable for display. */
    data class Failed(val message: String) : SyncResult
}

/** Outcome of a remote workspace lookup by stable client identifier. */
private sealed interface LookupResult {
    data class Found(val issue: RemoteIssue) : LookupResult

    data object Absent : LookupResult

    data object Uncertain : LookupResult
}

/** Single source of truth for issue data: Room first, remote backend second. */
class IssueRepository(
    private val dao: IssueDao,
    private val api: IssueApi,
    private val requestSync: () -> Unit,
) {
    companion object {
        /** Attempts after which a pending issue is treated as permanently failed. */
        const val MAX_ATTEMPTS_PER_ISSUE = 5
    }

    /** Observes visible issues ordered by last local update. */
    fun observeIssues(): Flow<List<IssueEntity>> =
        dao.observeIssues(SyncState.PENDING_DELETE)

    /** Observes one visible issue, emitting null when it disappears. */
    fun observeIssue(id: Long): Flow<IssueEntity?> =
        dao.observeIssue(id, SyncState.PENDING_DELETE)

    /** Returns one issue by local identifier. */
    suspend fun getIssue(id: Long): IssueEntity? = dao.getById(id)

    /** Stores a new issue locally before requesting synchronization. */
    suspend fun createIssue(
        title: String,
        description: String,
        priority: IssuePriority,
        clientIssueId: String = UUID.randomUUID().toString(),
    ): Long {
        val now = System.currentTimeMillis()
        val id = dao.insert(
            IssueEntity(
                clientIssueId = clientIssueId,
                title = title.trim(),
                description = description.trim(),
                priority = priority,
                status = IssueStatus.OPEN,
                createdAt = now,
                updatedAt = now,
                syncState = SyncState.PENDING_CREATE,
            ),
        )
        requestSync()
        return id
    }

    /** Updates editable fields locally while preserving stable identifiers. */
    suspend fun updateIssue(
        id: Long,
        title: String,
        description: String,
        priority: IssuePriority,
        status: IssueStatus? = null,
    ) {
        val existing = dao.getById(id) ?: return
        val nextState = if (existing.syncState == SyncState.SYNCED) {
            SyncState.PENDING_UPDATE
        } else {
            existing.syncState
        }
        dao.update(
            existing.copy(
                title = title.trim(),
                description = description.trim(),
                priority = priority,
                status = status ?: existing.status,
                updatedAt = System.currentTimeMillis(),
                syncState = nextState,
                syncAttempts = 0,
                lastSyncError = null,
            ),
        )
        requestSync()
    }

    /** Changes issue status locally before requesting synchronization. */
    suspend fun changeStatus(id: Long, status: IssueStatus) {
        val existing = dao.getById(id) ?: return
        val nextState = if (existing.syncState == SyncState.SYNCED) {
            SyncState.PENDING_UPDATE
        } else {
            existing.syncState
        }
        dao.update(
            existing.copy(
                status = status,
                updatedAt = System.currentTimeMillis(),
                syncState = nextState,
                syncAttempts = 0,
                lastSyncError = null,
            ),
        )
        requestSync()
    }

    /** Hides or removes an issue after deciding whether remote deletion is required. */
    suspend fun deleteIssue(id: Long) {
        val existing = dao.getById(id) ?: return
        if (existing.remoteId == null && !existing.remoteCreateMayHaveSucceeded) {
            dao.deleteById(id)
        } else {
            dao.update(
                existing.copy(
                    syncState = SyncState.PENDING_DELETE,
                    syncAttempts = 0,
                    lastSyncError = null,
                ),
            )
        }
        requestSync()
    }

    /** Pushes local changes, then pulls remote changes when appropriate. */
    suspend fun sync(forcePull: Boolean = false): SyncResult {
        val errors = mutableListOf<String>()
        val hadPendingChanges = pushPendingChanges(errors)
        if (forcePull || !hadPendingChanges) {
            pullRemoteChanges(errors)
        }
        return errors.firstOrNull()?.let { SyncResult.Failed(it) } ?: SyncResult.Success
    }

    private suspend fun pushPendingChanges(errors: MutableList<String>): Boolean {
        val states = listOf(
            SyncState.PENDING_CREATE,
            SyncState.PENDING_UPDATE,
            SyncState.PENDING_DELETE,
        )
        if (dao.getByStates(states).isEmpty()) return false

        pushCreates(errors)
        pushUpdates(errors)
        pushDeletes(errors)
        return true
    }

    private suspend fun pushCreates(errors: MutableList<String>) {
        for (issue in dao.getByState(SyncState.PENDING_CREATE)) {
            try {
                when {
                    issue.remoteId != null -> markSynced(issue)
                    issue.remoteCreateMayHaveSucceeded -> {
                        when (val lookup = lookupByClientIssueId(issue.clientIssueId)) {
                            is LookupResult.Found -> {
                                dao.update(
                                    issue.copy(
                                        remoteId = lookup.issue.remoteId,
                                        syncState = SyncState.SYNCED,
                                        syncAttempts = 0,
                                        lastSyncError = null,
                                        remoteCreateMayHaveSucceeded = false,
                                    ),
                                )
                            }
                            is LookupResult.Absent -> createRemote(issue, errors)
                            is LookupResult.Uncertain -> recordFailure(issue, UNKNOWN_ERROR, errors)
                        }
                    }
                    else -> createRemote(issue, errors)
                }
            } catch (e: IOException) {
                recordFailure(issue, NETWORK_ERROR, errors)
            } catch (e: Exception) {
                recordFailure(issue, UNKNOWN_ERROR, errors)
            }
        }
    }

    private suspend fun createRemote(issue: IssueEntity, errors: MutableList<String>) {
        dao.update(issue.copy(remoteCreateMayHaveSucceeded = true))
        val response = api.createObject(issue.request())
        val remoteId = response.body()?.id?.takeIf { it.isNotBlank() }
        if (response.isSuccessful && remoteId != null) {
            dao.update(
                issue.copy(
                    remoteId = remoteId,
                    syncState = SyncState.SYNCED,
                    syncAttempts = 0,
                    lastSyncError = null,
                    remoteCreateMayHaveSucceeded = false,
                ),
            )
        } else {
            errors.add(errorCategory(response.code()))
            recordFailure(issue, errorCategory(response.code()), errors, addToErrors = false)
        }
    }

    private suspend fun pushUpdates(errors: MutableList<String>) {
        for (issue in dao.getByState(SyncState.PENDING_UPDATE)) {
            val remoteId = issue.remoteId
            if (remoteId == null) {
                recordFailure(issue, UNKNOWN_ERROR, errors)
                continue
            }
            try {
                val response = api.updateObject(remoteId, issue.request())
                when {
                    response.isSuccessful -> markSynced(issue)
                    response.code() == 404 || response.code() == 410 ->
                        recoverMissingRemoteOnUpdate(issue, errors)

                    else -> {
                        val message = errorCategory(response.code())
                        recordFailure(issue, message, errors, addToErrors = false)
                        errors.add(message)
                    }
                }
            } catch (e: IOException) {
                recordFailure(issue, NETWORK_ERROR, errors)
            } catch (e: Exception) {
                recordFailure(issue, UNKNOWN_ERROR, errors)
            }
        }
    }

    /**
     * Recovers an update whose remote record disappeared.
     *
     * A complete lookup either finds a replacement record to reuse or confirms
     * that recreation is safe. An uncertain lookup keeps the issue pending.
     */
    private suspend fun recoverMissingRemoteOnUpdate(
        issue: IssueEntity,
        errors: MutableList<String>,
    ) {
        when (val lookup = lookupByClientIssueId(issue.clientIssueId)) {
            is LookupResult.Found -> {
                val recovered = issue.copy(
                    remoteId = lookup.issue.remoteId,
                    remoteCreateMayHaveSucceeded = false,
                )
                dao.update(recovered)
                val retry = api.updateObject(lookup.issue.remoteId, recovered.request())
                if (retry.isSuccessful) {
                    markSynced(recovered)
                } else {
                    val message = errorCategory(retry.code())
                    recordFailure(recovered, message, errors, addToErrors = false)
                    errors.add(message)
                }
            }

            is LookupResult.Absent -> {
                dao.update(issue.copy(remoteCreateMayHaveSucceeded = true))
                val created = api.createObject(issue.request())
                val newRemoteId = created.body()?.id?.takeIf { it.isNotBlank() }
                if (created.isSuccessful && newRemoteId != null) {
                    dao.update(
                        issue.copy(
                            remoteId = newRemoteId,
                            syncState = SyncState.SYNCED,
                            syncAttempts = 0,
                            lastSyncError = null,
                            remoteCreateMayHaveSucceeded = false,
                        ),
                    )
                } else {
                    val message = errorCategory(created.code())
                    recordFailure(issue, message, errors, addToErrors = false)
                    errors.add(message)
                }
            }

            is LookupResult.Uncertain -> recordFailure(issue, UNKNOWN_ERROR, errors)
        }
    }

    private suspend fun pushDeletes(errors: MutableList<String>) {
        for (issue in dao.getByState(SyncState.PENDING_DELETE)) {
            try {
                val remoteId = resolveRemoteIdForDelete(issue, errors) ?: continue
                val response = api.deleteObject(remoteId)
                if (response.isSuccessful || response.code() == 404 || response.code() == 410) {
                    dao.deleteById(issue.id)
                } else {
                    val message = errorCategory(response.code())
                    recordFailure(issue, message, errors, addToErrors = false)
                    errors.add(message)
                }
            } catch (e: IOException) {
                recordFailure(issue, NETWORK_ERROR, errors)
            } catch (e: Exception) {
                recordFailure(issue, UNKNOWN_ERROR, errors)
            }
        }
    }

    private suspend fun resolveRemoteIdForDelete(
        issue: IssueEntity,
        errors: MutableList<String>,
    ): String? {
        issue.remoteId?.let { return it }
        if (!issue.remoteCreateMayHaveSucceeded) {
            dao.deleteById(issue.id)
            return null
        }
        return when (val lookup = lookupByClientIssueId(issue.clientIssueId)) {
            is LookupResult.Found -> lookup.issue.remoteId
            is LookupResult.Absent -> {
                dao.deleteById(issue.id)
                null
            }
            is LookupResult.Uncertain -> {
                recordFailure(issue, UNKNOWN_ERROR, errors)
                null
            }
        }
    }

    private suspend fun lookupByClientIssueId(clientIssueId: String): LookupResult {
        val response = try {
            api.listObjects()
        } catch (e: Exception) {
            return LookupResult.Uncertain
        }
        if (!response.isSuccessful) return LookupResult.Uncertain

        val matches = response.body().orEmpty()
            .mapNotNull { it.toRemoteIssue() }
            .filter { it.clientIssueId == clientIssueId }
        return when (matches.size) {
            0 -> LookupResult.Absent
            1 -> LookupResult.Found(matches.first())
            else -> LookupResult.Uncertain
        }
    }

    private suspend fun pullRemoteChanges(errors: MutableList<String>) {
        val response = try {
            api.listObjects()
        } catch (e: IOException) {
            errors.add(NETWORK_ERROR)
            return
        } catch (e: Exception) {
            errors.add(UNKNOWN_ERROR)
            return
        }
        if (!response.isSuccessful) {
            errors.add(errorCategory(response.code()))
            return
        }

        val remoteIssues = response.body().orEmpty().mapNotNull { it.toRemoteIssue() }
        for (remote in remoteIssues) {
            val local = dao.getByClientIssueId(remote.clientIssueId)
                ?: dao.getByRemoteId(remote.remoteId)
            when {
                local == null -> dao.insert(remote.toEntity())
                local.syncState == SyncState.SYNCED && remote.updatedAt > local.updatedAt ->
                    dao.update(local.copyFrom(remote))
            }
        }
    }

    private suspend fun markSynced(issue: IssueEntity) {
        dao.update(
            issue.copy(
                syncState = SyncState.SYNCED,
                syncAttempts = 0,
                lastSyncError = null,
                remoteCreateMayHaveSucceeded = false,
            ),
        )
    }

    private suspend fun recordFailure(
        issue: IssueEntity,
        message: String,
        errors: MutableList<String>,
        addToErrors: Boolean = true,
    ) {
        val current = dao.getById(issue.id) ?: return
        dao.update(current.copy(syncAttempts = current.syncAttempts + 1, lastSyncError = message))
        if (addToErrors) errors.add(message)
    }

    private fun errorCategory(code: Int): String = when {
        code == 408 || code == 429 || code in 500..599 -> NETWORK_ERROR
        code == 404 || code == 410 -> MISSING_ERROR
        else -> REJECTED_ERROR
    }

    private fun IssueEntity.request() = buildIssueRequest(
        clientIssueId = clientIssueId,
        title = title,
        description = description,
        priority = priority,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun RemoteIssue.toEntity() = IssueEntity(
        clientIssueId = clientIssueId,
        remoteId = remoteId,
        title = title,
        description = description,
        priority = priority,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt,
        syncState = SyncState.SYNCED,
    )

    private fun IssueEntity.copyFrom(remote: RemoteIssue) = copy(
        title = remote.title,
        description = remote.description,
        priority = remote.priority,
        status = remote.status,
        updatedAt = remote.updatedAt,
    )
}

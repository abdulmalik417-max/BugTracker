/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueRepository.kt
 * Purpose: Implements offline-first issue CRUD, safe synchronization, and structured retry state.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.data.repository

import com.Abdulmalik.bugtracker.data.local.IssueDao
import com.Abdulmalik.bugtracker.data.local.IssueEntity
import com.Abdulmalik.bugtracker.data.local.IssuePriority
import com.Abdulmalik.bugtracker.data.local.IssueStatus
import com.Abdulmalik.bugtracker.data.local.SyncState
import com.Abdulmalik.bugtracker.data.remote.IssueApi
import com.Abdulmalik.bugtracker.data.remote.RemoteIssue
import com.Abdulmalik.bugtracker.data.remote.buildIssueRequest
import com.Abdulmalik.bugtracker.data.remote.toRemoteIssue
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val NETWORK_ERROR = "Connection problem. Your change will sync later."
private const val REJECTED_ERROR = "The server could not accept this change."
private const val UNKNOWN_ERROR = "Synchronization could not be completed."
private const val MISSING_ERROR = "The remote record is no longer available."

/** Per-issue outcome of a synchronization run. */
enum class SyncIssueCategory {
    COMPLETED,
    TRANSIENT,
    PERMANENT,
    SKIPPED,
}

/** Structured result that distinguishes completion, retryable failures, and exhausted work. */
data class SyncReport(
    val completed: Int = 0,
    val transientFailures: Int = 0,
    val permanentFailures: Int = 0,
    val skipped: Int = 0,
    val pullSucceeded: Boolean = true,
) {
    /** True only while retryable transient failures remain. */
    val hasEligibleTransientFailures: Boolean get() = transientFailures > 0

    /** True when at least one issue still needs user attention. */
    val hasFailures: Boolean
        get() = transientFailures > 0 || permanentFailures > 0 || skipped > 0 || !pullSucceeded
}

/** Outcome of a remote workspace lookup by stable client identifier. */
private sealed interface LookupResult {
    data class Found(val issue: RemoteIssue) : LookupResult

    data object Absent : LookupResult

    data object Uncertain : LookupResult
}

/** Accumulates per-issue outcomes during one synchronization run. */
private class SyncTracker {
    val errors = mutableListOf<String>()
    private val categories = mutableListOf<SyncIssueCategory>()
    var pullSucceeded = true

    fun record(category: SyncIssueCategory, message: String? = null) {
        categories.add(category)
        if (message != null) errors.add(message)
    }

    fun build() = SyncReport(
        completed = categories.count { it == SyncIssueCategory.COMPLETED },
        transientFailures = categories.count { it == SyncIssueCategory.TRANSIENT },
        permanentFailures = categories.count { it == SyncIssueCategory.PERMANENT },
        skipped = categories.count { it == SyncIssueCategory.SKIPPED },
        pullSucceeded = pullSucceeded,
    )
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

    /** Observes the count of issues that still need synchronization. */
    fun observePendingCount(): Flow<Int> = dao.observePendingCount(SyncState.SYNCED)

    /** Observes the count of pending issues that exhausted their retry attempts. */
    fun observeFailedCount(): Flow<Int> =
        dao.observeFailedCount(SyncState.SYNCED, MAX_ATTEMPTS_PER_ISSUE)

    private val _lastSyncReport = MutableStateFlow<SyncReport?>(null)

    /** Latest synchronization outcome for UI feedback. */
    val lastSyncReport: StateFlow<SyncReport?> = _lastSyncReport.asStateFlow()

    /** Returns one issue by local identifier. */
    suspend fun getIssue(id: Long): IssueEntity? = dao.getById(id)

    /** Returns how many pending issues are still eligible for automatic retry. */
    suspend fun getRetryEligibleCount(): Int =
        dao.getRetryEligible(SyncState.SYNCED, MAX_ATTEMPTS_PER_ISSUE).size

    /** Resets retry metadata for failed issues without changing their data or identifiers. */
    suspend fun retryFailed() {
        val failed = dao.getFailedPending(SyncState.SYNCED, MAX_ATTEMPTS_PER_ISSUE)
        if (failed.isNotEmpty()) dao.resetAttempts(failed.map { it.id })
    }

    /** Stores a new issue locally before requesting synchronization. */
    suspend fun createIssue(
        title: String,
        description: String,
        priority: IssuePriority,
        status: IssueStatus = IssueStatus.OPEN,
        clientIssueId: String = UUID.randomUUID().toString(),
    ): Long {
        val now = System.currentTimeMillis()
        val id = dao.insert(
            IssueEntity(
                clientIssueId = clientIssueId,
                title = title.trim(),
                description = description.trim(),
                priority = priority,
                status = status,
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

    /** Pushes retry-eligible local changes, then pulls remote changes when appropriate. */
    suspend fun sync(forcePull: Boolean = false): SyncReport {
        val tracker = SyncTracker()
        val hadPendingChanges = pushPendingChanges(tracker)
        if (forcePull || !hadPendingChanges) pullRemoteChanges(tracker)
        val report = tracker.build()
        _lastSyncReport.value = report
        return report
    }

    private suspend fun pushPendingChanges(tracker: SyncTracker): Boolean {
        if (dao.getRetryEligible(SyncState.SYNCED, MAX_ATTEMPTS_PER_ISSUE).isEmpty()) {
            return false
        }
        pushCreates(tracker)
        pushUpdates(tracker)
        pushDeletes(tracker)
        return true
    }

    private suspend fun pushCreates(tracker: SyncTracker) {
        val candidates = dao.getByStateEligible(
            SyncState.PENDING_CREATE,
            MAX_ATTEMPTS_PER_ISSUE,
        )
        for (issue in candidates) {
            try {
                when {
                    issue.remoteId != null -> {
                        markSynced(issue)
                        tracker.record(SyncIssueCategory.COMPLETED)
                    }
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
                                tracker.record(SyncIssueCategory.COMPLETED)
                            }
                            is LookupResult.Absent -> createRemote(issue, tracker)
                            is LookupResult.Uncertain -> recordFailure(
                                issue, UNKNOWN_ERROR, tracker, SyncIssueCategory.TRANSIENT,
                            )
                        }
                    }
                    else -> createRemote(issue, tracker)
                }
            } catch (e: IOException) {
                recordFailure(issue, NETWORK_ERROR, tracker, SyncIssueCategory.TRANSIENT)
            } catch (e: Exception) {
                recordFailure(issue, UNKNOWN_ERROR, tracker, classifyFailure(0, e))
            }
        }
    }

    private suspend fun createRemote(issue: IssueEntity, tracker: SyncTracker) {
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
            tracker.record(SyncIssueCategory.COMPLETED)
        } else {
            val message = errorCategory(response.code())
            recordFailure(issue, message, tracker, classifyFailure(response.code()))
        }
    }

    private suspend fun pushUpdates(tracker: SyncTracker) {
        val candidates = dao.getByStateEligible(
            SyncState.PENDING_UPDATE,
            MAX_ATTEMPTS_PER_ISSUE,
        )
        for (issue in candidates) {
            val remoteId = issue.remoteId
            if (remoteId == null) {
                recordFailure(issue, UNKNOWN_ERROR, tracker, SyncIssueCategory.PERMANENT)
                continue
            }
            try {
                val response = api.updateObject(remoteId, issue.request())
                when {
                    response.isSuccessful -> {
                        markSynced(issue)
                        tracker.record(SyncIssueCategory.COMPLETED)
                    }
                    response.code() == 404 || response.code() == 410 ->
                        recoverMissingRemoteOnUpdate(issue, tracker)

                    else -> {
                        val message = errorCategory(response.code())
                        recordFailure(issue, message, tracker, classifyFailure(response.code()))
                    }
                }
            } catch (e: IOException) {
                recordFailure(issue, NETWORK_ERROR, tracker, SyncIssueCategory.TRANSIENT)
            } catch (e: Exception) {
                recordFailure(issue, UNKNOWN_ERROR, tracker, classifyFailure(0, e))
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
        tracker: SyncTracker,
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
                    tracker.record(SyncIssueCategory.COMPLETED)
                } else {
                    val message = errorCategory(retry.code())
                    recordFailure(recovered, message, tracker, classifyFailure(retry.code()))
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
                    tracker.record(SyncIssueCategory.COMPLETED)
                } else {
                    val message = errorCategory(created.code())
                    recordFailure(issue, message, tracker, classifyFailure(created.code()))
                }
            }

            is LookupResult.Uncertain -> recordFailure(
                issue, UNKNOWN_ERROR, tracker, SyncIssueCategory.TRANSIENT,
            )
        }
    }

    private suspend fun pushDeletes(tracker: SyncTracker) {
        val candidates = dao.getByStateEligible(
            SyncState.PENDING_DELETE,
            MAX_ATTEMPTS_PER_ISSUE,
        )
        for (issue in candidates) {
            try {
                val remoteId = resolveRemoteIdForDelete(issue, tracker) ?: continue
                val response = api.deleteObject(remoteId)
                if (response.isSuccessful || response.code() == 404 || response.code() == 410) {
                    dao.deleteById(issue.id)
                    tracker.record(SyncIssueCategory.COMPLETED)
                } else {
                    val message = errorCategory(response.code())
                    recordFailure(issue, message, tracker, classifyFailure(response.code()))
                }
            } catch (e: IOException) {
                recordFailure(issue, NETWORK_ERROR, tracker, SyncIssueCategory.TRANSIENT)
            } catch (e: Exception) {
                recordFailure(issue, UNKNOWN_ERROR, tracker, classifyFailure(0, e))
            }
        }
    }

    private suspend fun resolveRemoteIdForDelete(
        issue: IssueEntity,
        tracker: SyncTracker,
    ): String? {
        issue.remoteId?.let { return it }
        if (!issue.remoteCreateMayHaveSucceeded) {
            dao.deleteById(issue.id)
            tracker.record(SyncIssueCategory.COMPLETED)
            return null
        }
        return when (val lookup = lookupByClientIssueId(issue.clientIssueId)) {
            is LookupResult.Found -> lookup.issue.remoteId
            is LookupResult.Absent -> {
                dao.deleteById(issue.id)
                tracker.record(SyncIssueCategory.COMPLETED)
                null
            }
            is LookupResult.Uncertain -> {
                recordFailure(issue, UNKNOWN_ERROR, tracker, SyncIssueCategory.TRANSIENT)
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

    private suspend fun pullRemoteChanges(tracker: SyncTracker) {
        val response = try {
            api.listObjects()
        } catch (e: IOException) {
            tracker.pullSucceeded = false
            tracker.record(SyncIssueCategory.TRANSIENT, NETWORK_ERROR)
            return
        } catch (e: Exception) {
            tracker.pullSucceeded = false
            tracker.record(SyncIssueCategory.TRANSIENT, UNKNOWN_ERROR)
            return
        }
        if (!response.isSuccessful) {
            tracker.pullSucceeded = false
            tracker.record(SyncIssueCategory.TRANSIENT, errorCategory(response.code()))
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
        tracker: SyncTracker,
        category: SyncIssueCategory,
    ) {
        val current = dao.getById(issue.id) ?: return
        val attempts = if (category == SyncIssueCategory.PERMANENT) {
            MAX_ATTEMPTS_PER_ISSUE
        } else {
            current.syncAttempts + 1
        }
        dao.update(current.copy(syncAttempts = attempts, lastSyncError = message))

        val finalCategory = when {
            category == SyncIssueCategory.PERMANENT -> SyncIssueCategory.PERMANENT
            attempts >= MAX_ATTEMPTS_PER_ISSUE -> SyncIssueCategory.SKIPPED
            else -> SyncIssueCategory.TRANSIENT
        }
        tracker.record(finalCategory, message)
    }

    private fun classifyFailure(code: Int, error: Throwable? = null): SyncIssueCategory =
        if (error is IOException || code == 408 || code == 429 || code in 500..599) {
            SyncIssueCategory.TRANSIENT
        } else {
            SyncIssueCategory.PERMANENT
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

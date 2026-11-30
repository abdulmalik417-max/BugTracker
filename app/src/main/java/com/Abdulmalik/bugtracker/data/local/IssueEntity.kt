/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueEntity.kt
 * Purpose: Defines the issue table, its synchronization metadata, and the issue domain enums.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Urgency level assigned to an issue. */
enum class IssuePriority {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL,
}

/** Workflow stage of an issue. */
enum class IssueStatus {
    OPEN,
    IN_PROGRESS,
    RESOLVED,
    CLOSED,
}

/** Synchronization state of a locally stored issue. */
enum class SyncState {
    SYNCED,
    PENDING_CREATE,
    PENDING_UPDATE,
    PENDING_DELETE,
}

/** Local Room record for an issue, including safe synchronization metadata. */
@Entity(
    tableName = "issues",
    indices = [Index(value = ["clientIssueId"], unique = true)],
)
data class IssueEntity(
    /** Local database identifier, generated once when the record is inserted. */
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** Stable client-generated UUID that never changes during the issue lifetime. */
    val clientIssueId: String,

    /** Identifier assigned by the remote backend, null until creation is confirmed. */
    val remoteId: String? = null,

    /** Short issue title. */
    val title: String,

    /** Detailed issue description. */
    val description: String,

    /** Urgency of the issue. */
    val priority: IssuePriority = IssuePriority.MEDIUM,

    /** Current workflow status. */
    val status: IssueStatus = IssueStatus.OPEN,

    /** Creation time in epoch milliseconds. */
    val createdAt: Long,

    /** Last local modification time in epoch milliseconds. */
    val updatedAt: Long,

    /** Current synchronization state. */
    val syncState: SyncState = SyncState.PENDING_CREATE,

    /** Number of synchronization attempts made for the current pending change. */
    val syncAttempts: Int = 0,

    /** Friendly error category from the most recent failed synchronization. */
    val lastSyncError: String? = null,

    /** True when a previous POST may have reached the server without a recorded response. */
    val remoteCreateMayHaveSucceeded: Boolean = false,
)

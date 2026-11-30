/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueDao.kt
 * Purpose: Provides reactive observation, pending-work queries, and CRUD operations for issues.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Data access object for the local issues table. */
@Dao
interface IssueDao {
    /** Observes visible issues, hiding records that are waiting for remote deletion. */
    @Query("SELECT * FROM issues WHERE syncState != :excluded ORDER BY updatedAt DESC")
    fun observeIssues(excluded: SyncState): Flow<List<IssueEntity>>

    /** Observes a single visible issue by local identifier. */
    @Query("SELECT * FROM issues WHERE id = :id AND syncState != :excluded")
    fun observeIssue(id: Long, excluded: SyncState): Flow<IssueEntity?>

    /** Observes the number of issues that still require synchronization. */
    @Query("SELECT COUNT(*) FROM issues WHERE syncState != :synced")
    fun observePendingCount(synced: SyncState): Flow<Int>

    /** Observes the number of pending issues that have exhausted their retry attempts. */
    @Query("SELECT COUNT(*) FROM issues WHERE syncState != :synced AND syncAttempts >= :attempts")
    fun observeFailedCount(synced: SyncState, attempts: Int): Flow<Int>

    /** Returns an issue by its local identifier. */
    @Query("SELECT * FROM issues WHERE id = :id")
    suspend fun getById(id: Long): IssueEntity?

    /** Returns an issue by its remote identifier. */
    @Query("SELECT * FROM issues WHERE remoteId = :remoteId")
    suspend fun getByRemoteId(remoteId: String): IssueEntity?

    /** Returns an issue by its stable client identifier. */
    @Query("SELECT * FROM issues WHERE clientIssueId = :clientIssueId")
    suspend fun getByClientIssueId(clientIssueId: String): IssueEntity?

    /** Returns all issues in one synchronization state. */
    @Query("SELECT * FROM issues WHERE syncState = :state ORDER BY updatedAt ASC")
    suspend fun getByState(state: SyncState): List<IssueEntity>

    /** Returns all issues whose state is in the supplied set. */
    @Query("SELECT * FROM issues WHERE syncState IN (:states) ORDER BY updatedAt ASC")
    suspend fun getByStates(states: List<SyncState>): List<IssueEntity>

    /** Returns a set of issues in one state that are still eligible for automatic retry. */
    @Query("SELECT * FROM issues WHERE syncState = :state AND syncAttempts < :maxAttempts ORDER BY updatedAt ASC")
    suspend fun getByStateEligible(state: SyncState, maxAttempts: Int): List<IssueEntity>

    /** Returns pending issues whose attempts have reached the permanent-failure threshold. */
    @Query("SELECT * FROM issues WHERE syncState != :synced AND syncAttempts >= :attempts")
    suspend fun getFailedPending(synced: SyncState, attempts: Int): List<IssueEntity>

    /** Returns pending issues that are still eligible for automatic synchronization. */
    @Query("SELECT * FROM issues WHERE syncState != :synced AND syncAttempts < :attempts ORDER BY updatedAt ASC")
    suspend fun getRetryEligible(synced: SyncState, attempts: Int): List<IssueEntity>

    /** Inserts a new issue and returns its generated local identifier. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(issue: IssueEntity): Long

    /** Updates an existing issue. */
    @Update(onConflict = OnConflictStrategy.REPLACE)
    suspend fun update(issue: IssueEntity)

    /** Permanently removes an issue by local identifier. */
    @Query("DELETE FROM issues WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** Resets retry metadata for issues selected by an explicit manual retry. */
    @Query("UPDATE issues SET syncAttempts = 0, lastSyncError = NULL WHERE id IN (:ids)")
    suspend fun resetAttempts(ids: List<Long>)
}

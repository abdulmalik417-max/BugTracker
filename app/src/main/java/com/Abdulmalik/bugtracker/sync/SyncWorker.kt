/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: SyncWorker.kt
 * Purpose: Performs real background synchronization and maps issue-level outcomes to WorkManager results.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.Abdulmalik.bugtracker.BugTrackerApp
import com.Abdulmalik.bugtracker.data.repository.SyncReport

/** Background worker that synchronizes pending Room records with the remote backend. */
class SyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    /** Queries Room first, runs real sync, then requests retry only for retryable failures. */
    override suspend fun doWork(): Result {
        val app = applicationContext as BugTrackerApp
        val repository = app.repository
        val forcePull = inputData.getBoolean(KEY_FORCE_PULL, false)

        if (!forcePull && repository.getRetryEligibleCount() == 0) {
            return Result.success()
        }

        val report = repository.sync(forcePull = forcePull)
        return resultFor(report)
    }

    private fun resultFor(report: SyncReport): Result = when {
        report.hasEligibleTransientFailures -> Result.retry()
        else -> Result.success()
    }

    companion object {
        /** Maximum automatic attempts applied independently to each issue. */
        const val MAX_ATTEMPTS_PER_ISSUE = 5

        /** Initial exponential backoff delay for retryable work. */
        const val BACKOFF_INITIAL_SECONDS = 15L

        /** Periodic synchronization interval in minutes (12 hours). */
        const val PERIODIC_INTERVAL_MINUTES = 720L

        /** Input-data key distinguishing explicit pulls from normal queued writes. */
        const val KEY_FORCE_PULL = "forcePull"

        /** Unique name of the one-time synchronization chain. */
        const val UNIQUE_WORK_NAME = "issue-sync"

        /** Unique name of the periodic synchronization job. */
        const val PERIODIC_WORK_NAME = "issue-periodic-sync"
    }
}

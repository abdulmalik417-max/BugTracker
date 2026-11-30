/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: SyncScheduler.kt
 * Purpose: Enqueues one-time, manual-retry, and 12-hour periodic synchronization work.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.Abdulmalik.bugtracker.BugTrackerApp
import java.util.concurrent.TimeUnit

/** Central entry point for all WorkManager synchronization requests. */
object SyncScheduler {
    /** Appends a network-constrained sync request without dropping queued work. */
    fun requestSync(context: Context, forcePull: Boolean = false) {
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            SyncWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            oneTimeRequest(forcePull),
        )
    }

    /** Resets failed issues and replaces the current chain for an explicit manual retry. */
    suspend fun retryNow(context: Context) {
        val app = context.applicationContext as BugTrackerApp
        app.repository.retryFailed()
        WorkManager.getInstance(app).enqueueUniqueWork(
            SyncWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            oneTimeRequest(forcePull = false),
        )
    }

    /** Schedules the 12-hour periodic synchronization without creating duplicates. */
    fun schedulePeriodicSync(context: Context) {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(
            SyncWorker.PERIODIC_INTERVAL_MINUTES,
            TimeUnit.MINUTES,
        )
            .setConstraints(networkConstraints())
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            SyncWorker.PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    private fun oneTimeRequest(forcePull: Boolean): OneTimeWorkRequest =
        OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(networkConstraints())
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                SyncWorker.BACKOFF_INITIAL_SECONDS,
                TimeUnit.SECONDS,
            )
            .setInputData(workDataOf(SyncWorker.KEY_FORCE_PULL to forcePull))
            .build()

    private fun networkConstraints() = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()
}

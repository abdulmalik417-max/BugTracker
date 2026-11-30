/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: BugTrackerApp.kt
 * Purpose: Wires the database, API, repository, and application-level synchronization scope.
 * Author: Abdulmalik Mohsen
 */
package com.osama.bugtracker

import android.app.Application
import com.osama.bugtracker.data.local.AppDatabase
import com.osama.bugtracker.data.remote.RetrofitProvider
import com.osama.bugtracker.data.repository.IssueRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Application container that centralizes dependency creation in one small place. */
class BugTrackerApp : Application() {
    /** Application-scoped coroutine holder for temporary v1.0 synchronization triggers. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val database: AppDatabase by lazy { AppDatabase.get(this) }
    private val issueApi by lazy { RetrofitProvider.create(BuildConfig.DEBUG) }

    /** Single source of truth for issue data. */
    val repository: IssueRepository by lazy {
        IssueRepository(database.issueDao(), issueApi, ::requestSync)
    }

    private var syncJob: Job? = null

    /** Starts a background synchronization when the app process is created. */
    override fun onCreate() {
        super.onCreate()
        requestSync(forcePull = true)
    }

    /** Requests synchronization without blocking local Room writes. */
    fun requestSync(forcePull: Boolean = false) {
        if (syncJob?.isActive == true && !forcePull) return
        syncJob = applicationScope.launch {
            repository.sync(forcePull = forcePull)
        }
    }
}

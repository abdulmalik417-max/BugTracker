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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.osama.bugtracker.ui.detail.IssueDetailViewModel
import com.osama.bugtracker.ui.editor.IssueEditorViewModel
import com.osama.bugtracker.ui.list.IssueListViewModel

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

    /** Factory that creates ViewModels with the shared repository. */
    val viewModelFactory: BugTrackerViewModelFactory by lazy {
        BugTrackerViewModelFactory(repository)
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

/** Simple ViewModel factory that can later be extended with CreationExtras. */
class BugTrackerViewModelFactory(
    private val repository: IssueRepository,
) : ViewModelProvider.Factory {
    /** Creates the requested ViewModel using the application repository. */
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(IssueListViewModel::class.java) ->
            IssueListViewModel(repository) as T

        modelClass.isAssignableFrom(IssueDetailViewModel::class.java) ->
            IssueDetailViewModel(repository) as T

        modelClass.isAssignableFrom(IssueEditorViewModel::class.java) ->
            IssueEditorViewModel(repository) as T

        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

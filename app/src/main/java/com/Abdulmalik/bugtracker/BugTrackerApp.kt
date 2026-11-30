/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: BugTrackerApp.kt
 * Purpose: Wires the database, API, repository, synchronization scheduler, and ViewModel factory.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import com.Abdulmalik.bugtracker.data.local.AppDatabase
import com.Abdulmalik.bugtracker.data.remote.RetrofitProvider
import com.Abdulmalik.bugtracker.data.repository.IssueRepository
import com.Abdulmalik.bugtracker.sync.NetworkMonitor
import com.Abdulmalik.bugtracker.sync.SyncScheduler
import com.Abdulmalik.bugtracker.ui.detail.IssueDetailViewModel
import com.Abdulmalik.bugtracker.ui.editor.IssueEditorViewModel
import com.Abdulmalik.bugtracker.ui.list.IssueListViewModel

/** Application container that centralizes dependency creation in one small place. */
class BugTrackerApp : Application() {
    private val database: AppDatabase by lazy { AppDatabase.get(this) }
    private val issueApi by lazy { RetrofitProvider.create(BuildConfig.DEBUG) }

    /** Single source of truth for issue data. */
    val repository: IssueRepository by lazy {
        IssueRepository(database.issueDao(), issueApi) { requestSync(false) }
    }

    /** Real connectivity state used by the UI status bar. */
    val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(this) }

    /** Factory that creates ViewModels with the shared repository. */
    val viewModelFactory: BugTrackerViewModelFactory by lazy {
        BugTrackerViewModelFactory(repository, ::requestSync)
    }

    /** Starts periodic synchronization and an initial pull when the process is created. */
    override fun onCreate() {
        super.onCreate()
        SyncScheduler.schedulePeriodicSync(this)
        requestSync(forcePull = true)
    }

    /** Enqueues a network-constrained background synchronization request. */
    fun requestSync(forcePull: Boolean = false) {
        SyncScheduler.requestSync(this, forcePull)
    }
}

/** Simple ViewModel factory that can be extended with CreationExtras and SavedStateHandle. */
class BugTrackerViewModelFactory(
    private val repository: IssueRepository,
    private val syncRequester: (Boolean) -> Unit,
) : ViewModelProvider.Factory {
    /** Creates ViewModels that do not need saved state. */
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(IssueDetailViewModel::class.java) ->
            IssueDetailViewModel(repository) as T

        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }

    /** Uses CreationExtras to restore the platform-provided SavedStateHandle. */
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(
        modelClass: Class<T>,
        extras: CreationExtras,
    ): T = when {
        modelClass.isAssignableFrom(IssueListViewModel::class.java) ->
            IssueListViewModel(repository, syncRequester, extras.createSavedStateHandle()) as T

        modelClass.isAssignableFrom(IssueEditorViewModel::class.java) ->
            IssueEditorViewModel(repository, extras.createSavedStateHandle()) as T

        modelClass.isAssignableFrom(IssueDetailViewModel::class.java) -> create(modelClass)

        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

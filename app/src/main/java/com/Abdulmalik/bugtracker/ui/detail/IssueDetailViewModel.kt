/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueDetailViewModel.kt
 * Purpose: Observes one issue and exposes detail-screen actions.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.Abdulmalik.bugtracker.data.local.IssueEntity
import com.Abdulmalik.bugtracker.data.local.IssueStatus
import com.Abdulmalik.bugtracker.data.repository.IssueRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Exposes the currently observed issue and detail actions. */
class IssueDetailViewModel(
    private val repository: IssueRepository,
) : ViewModel() {
    private val issueId = MutableStateFlow<Long?>(null)

    /** Emits null when the observed issue is deleted or hidden. */
    val issue: StateFlow<IssueEntity?> = issueId.flatMapLatest { id ->
        if (id == null) flowOf(null) else repository.observeIssue(id)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    /** Starts observing the given issue. */
    fun load(id: Long) {
        issueId.value = id
    }

    /** Persists a status change locally before synchronization. */
    fun changeStatus(status: IssueStatus) {
        viewModelScope.launch(Dispatchers.IO) {
            issueId.value?.let { repository.changeStatus(it, status) }
        }
    }

    /** Requests deletion and notifies the caller when the local change is stored. */
    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            issueId.value?.let { repository.deleteIssue(it) }
            onDeleted()
        }
    }
}

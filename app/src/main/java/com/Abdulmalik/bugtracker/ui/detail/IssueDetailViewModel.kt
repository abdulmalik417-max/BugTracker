/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueDetailViewModel.kt
 * Purpose: Observes one issue and exposes detail actions with one-shot deletion outcomes.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.Abdulmalik.bugtracker.data.local.IssueEntity
import com.Abdulmalik.bugtracker.data.local.IssueStatus
import com.Abdulmalik.bugtracker.data.repository.IssueRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Outcome of a locally requested deletion. */
sealed interface DeleteEvent {
    /** The local deletion request was stored successfully. */
    data object Deleted : DeleteEvent

    /** Local persistence failed; no navigation should be claimed. */
    data object Failed : DeleteEvent
}

/** Exposes the currently observed issue and detail actions. */
class IssueDetailViewModel(
    private val repository: IssueRepository,
) : ViewModel() {
    private val issueId = MutableStateFlow<Long?>(null)
    private val _deleteEvents = MutableSharedFlow<DeleteEvent>(extraBufferCapacity = 1)
    private var isDeleting = false

    /** Emits null when the observed issue is deleted or hidden. */
    val issue: StateFlow<IssueEntity?> = issueId.flatMapLatest { id ->
        if (id == null) flowOf(null) else repository.observeIssue(id)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    /** One-shot deletion outcomes consumed by the screen. */
    val deleteEvents: SharedFlow<DeleteEvent> = _deleteEvents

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

    /** Requests deletion locally and emits one outcome; repeated calls are ignored. */
    fun delete() {
        if (isDeleting) return
        val id = issueId.value ?: return
        isDeleting = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.deleteIssue(id)
                _deleteEvents.emit(DeleteEvent.Deleted)
            } catch (e: Exception) {
                _deleteEvents.emit(DeleteEvent.Failed)
            } finally {
                isDeleting = false
            }
        }
    }
}

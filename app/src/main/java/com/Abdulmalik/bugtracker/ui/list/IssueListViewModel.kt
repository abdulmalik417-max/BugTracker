/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueListViewModel.kt
 * Purpose: Combines the reactive issue list with search text and status filters.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.ui.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.Abdulmalik.bugtracker.data.local.IssueEntity
import com.Abdulmalik.bugtracker.data.local.IssueStatus
import com.Abdulmalik.bugtracker.data.repository.IssueRepository
import com.Abdulmalik.bugtracker.data.repository.SyncReport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn

private const val KEY_SEARCH = "searchQuery"
private const val KEY_FILTER = "statusFilter"

/** Status tabs shown above the issue list. */
enum class StatusFilter(val status: IssueStatus? = null) {
    ALL,
    OPEN(IssueStatus.OPEN),
    IN_PROGRESS(IssueStatus.IN_PROGRESS),
    RESOLVED(IssueStatus.RESOLVED),
    CLOSED(IssueStatus.CLOSED),
}

/** Immutable list screen state. */
data class IssueListUiState(
    val issues: List<IssueEntity> = emptyList(),
    val searchQuery: String = "",
    val filter: StatusFilter = StatusFilter.ALL,
)

/** Holds and updates the reactive state of the issue list screen. */
class IssueListViewModel(
    private val repository: IssueRepository,
    private val syncRequester: (Boolean) -> Unit,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val searchQuery = MutableStateFlow(
        savedStateHandle.get<String>(KEY_SEARCH).orEmpty(),
    )
    private val selectedFilter = MutableStateFlow(
        savedStateHandle.get<String>(KEY_FILTER)
            ?.let { runCatching { StatusFilter.valueOf(it) }.getOrNull() }
            ?: StatusFilter.ALL,
    )

    /** Visible issues after applying the current search and status filter. */
    val uiState: StateFlow<IssueListUiState> = combine(
        repository.observeIssues(),
        searchQuery,
        selectedFilter,
    ) { issues, query, filter ->
        val needle = query.trim()
        val visible = issues.filter { issue ->
            val matchesQuery = needle.isBlank() ||
                issue.title.contains(needle, ignoreCase = true) ||
                issue.description.contains(needle, ignoreCase = true)
            val matchesStatus = filter.status == null || issue.status == filter.status
            matchesQuery && matchesStatus
        }
        IssueListUiState(visible, query, filter)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = IssueListUiState(),
    )

    /** Real synchronization outcomes for snackbar feedback. */
    val syncReports: SharedFlow<SyncReport> = repository.lastSyncReport
        .filterNotNull()
        .distinctUntilChanged()
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 0)

    /** Updates the search text. */
    fun onSearchQueryChange(value: String) {
        savedStateHandle[KEY_SEARCH] = value
        searchQuery.value = value
    }

    /** Selects a status filter tab. */
    fun onFilterSelected(filter: StatusFilter) {
        savedStateHandle[KEY_FILTER] = filter.name
        selectedFilter.value = filter
    }

    /** Requests a pull-to-refresh synchronization through WorkManager. */
    fun refresh() {
        syncRequester(true)
    }
}

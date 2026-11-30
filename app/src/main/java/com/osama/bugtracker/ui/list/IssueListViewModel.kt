/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueListViewModel.kt
 * Purpose: Combines the reactive issue list with search text and status filters.
 * Author: Abdulmalik Mohsen
 */
package com.osama.bugtracker.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.osama.bugtracker.data.local.IssueEntity
import com.osama.bugtracker.data.local.IssueStatus
import com.osama.bugtracker.data.repository.IssueRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
) : ViewModel() {
    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(StatusFilter.ALL)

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

    /** Updates the search text. */
    fun onSearchQueryChange(value: String) {
        searchQuery.value = value
    }

    /** Selects a status filter tab. */
    fun onFilterSelected(filter: StatusFilter) {
        selectedFilter.value = filter
    }

    /** Requests a pull-to-refresh synchronization. */
    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.sync(forcePull = true)
        }
    }
}

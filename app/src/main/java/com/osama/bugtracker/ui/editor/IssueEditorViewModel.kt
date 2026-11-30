/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueEditorViewModel.kt
 * Purpose: Manages editor form state, validation, and duplicate-submission protection.
 * Author: Abdulmalik Mohsen
 */
package com.osama.bugtracker.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.osama.bugtracker.data.local.IssuePriority
import com.osama.bugtracker.data.local.IssueStatus
import com.osama.bugtracker.data.repository.IssueRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val MAX_TITLE_LENGTH = 100

/** Immutable editor form state. */
data class IssueEditorUiState(
    val title: String = "",
    val description: String = "",
    val priority: IssuePriority = IssuePriority.MEDIUM,
    val status: IssueStatus = IssueStatus.OPEN,
    val isEditing: Boolean = false,
    val titleError: Boolean = false,
    val isSubmitting: Boolean = false,
)

/** Backs the shared create/edit screen. */
class IssueEditorViewModel(
    private val repository: IssueRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(IssueEditorUiState())
    private val _saved = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Current form state. */
    val uiState: StateFlow<IssueEditorUiState> = _uiState.asStateFlow()

    /** One-shot signal that the issue has been saved locally. */
    val saved: SharedFlow<Unit> = _saved.asSharedFlow()

    private var editingId: Long? = null

    /** Loads an existing issue into edit mode. */
    fun load(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val issue = repository.getIssue(id) ?: return@launch
            editingId = id
            _uiState.value = IssueEditorUiState(
                title = issue.title,
                description = issue.description,
                priority = issue.priority,
                status = issue.status,
                isEditing = true,
            )
        }
    }

    /** Resets the form for creating a new issue. */
    fun reset() {
        editingId = null
        _uiState.value = IssueEditorUiState()
    }

    /** Updates the title and clears the validation message. */
    fun onTitleChange(value: String) {
        _uiState.update {
            it.copy(title = value.take(MAX_TITLE_LENGTH), titleError = false)
        }
    }

    /** Updates the description. */
    fun onDescriptionChange(value: String) {
        _uiState.update { it.copy(description = value) }
    }

    /** Selects a priority. */
    fun onPriorityChange(value: IssuePriority) {
        _uiState.update { it.copy(priority = value) }
    }

    /** Selects a status in edit mode. */
    fun onStatusChange(value: IssueStatus) {
        _uiState.update { it.copy(status = value) }
    }

    /** Validates and saves the form locally; repeated calls during a save are ignored. */
    fun save() {
        val current = _uiState.value
        if (current.isSubmitting) return

        val title = current.title.trim()
        if (title.isEmpty()) {
            _uiState.update { it.copy(titleError = true) }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, titleError = false) }
        viewModelScope.launch(Dispatchers.IO) {
            val id = editingId
            if (id == null) {
                repository.createIssue(title, current.description, current.priority)
            } else {
                repository.updateIssue(
                    id,
                    title,
                    current.description,
                    current.priority,
                    current.status,
                )
            }
            _uiState.update { it.copy(isSubmitting = false) }
            _saved.emit(Unit)
        }
    }
}

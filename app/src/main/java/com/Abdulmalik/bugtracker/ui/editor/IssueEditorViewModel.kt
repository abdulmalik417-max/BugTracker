/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueEditorViewModel.kt
 * Purpose: Keeps lifecycle-safe form state in SavedStateHandle and guards duplicate submissions.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.Abdulmalik.bugtracker.data.local.IssueEntity
import com.Abdulmalik.bugtracker.data.local.IssuePriority
import com.Abdulmalik.bugtracker.data.local.IssueStatus
import com.Abdulmalik.bugtracker.data.repository.IssueRepository
import java.util.UUID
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
private const val KEY_TITLE = "title"
private const val KEY_DESCRIPTION = "description"
private const val KEY_PRIORITY = "priority"
private const val KEY_STATUS = "status"
private const val KEY_IS_EDITING = "isEditing"
private const val KEY_ISSUE_ID = "issueId"
private const val KEY_DRAFT_ID = "draftClientIssueId"

/** Snapshot used to detect unsaved changes. */
private data class FormSnapshot(
    val title: String,
    val description: String,
    val priority: IssuePriority,
    val status: IssueStatus,
)

/** Immutable editor form state. */
data class IssueEditorUiState(
    val title: String = "",
    val description: String = "",
    val priority: IssuePriority = IssuePriority.MEDIUM,
    val status: IssueStatus = IssueStatus.OPEN,
    val isEditing: Boolean = false,
    val titleError: Boolean = false,
    val isSubmitting: Boolean = false,
    val isDirty: Boolean = false,
)

/** Backs the shared create/edit screen with restored and stable state. */
class IssueEditorViewModel(
    private val repository: IssueRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val _uiState = MutableStateFlow(initialState())
    private val _saved = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Current form state. */
    val uiState: StateFlow<IssueEditorUiState> = _uiState.asStateFlow()

    /** One-shot signal that the issue has been saved locally. */
    val saved: SharedFlow<Unit> = _saved.asSharedFlow()

    private var editingId: Long? = savedStateHandle.get<Long>(KEY_ISSUE_ID)
    private var baseline = snapshotOf(_uiState.value)

    init {
        val editing = savedStateHandle.get<Boolean>(KEY_IS_EDITING) ?: false
        if (editing && savedStateHandle.get<String>(KEY_TITLE) == null) {
            editingId?.let { id ->
                viewModelScope.launch(Dispatchers.IO) {
                    repository.getIssue(id)?.let { applyLoaded(it) }
                }
            }
        }
    }

    /** Loads an existing issue into edit mode, ignoring repeated calls for the same issue. */
    fun load(id: Long) {
        if (editingId == id && _uiState.value.isEditing) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.getIssue(id)?.let { applyLoaded(it) }
        }
    }

    /** Resets the form with a fresh stable draft identifier. */
    fun reset() {
        editingId = null
        savedStateHandle.apply {
            set(KEY_TITLE, "")
            set(KEY_DESCRIPTION, "")
            set(KEY_PRIORITY, IssuePriority.MEDIUM.name)
            set(KEY_STATUS, IssueStatus.OPEN.name)
            set(KEY_IS_EDITING, false)
            remove<Long>(KEY_ISSUE_ID)
            set(KEY_DRAFT_ID, UUID.randomUUID().toString())
        }
        baseline = FormSnapshot("", "", IssuePriority.MEDIUM, IssueStatus.OPEN)
        _uiState.value = IssueEditorUiState()
    }

    /** Discards unsaved changes after explicit user confirmation. */
    fun discardChanges() {
        reset()
    }

    /** Updates the title and clears the validation message. */
    fun onTitleChange(value: String) {
        updateForm { it.copy(title = value.take(MAX_TITLE_LENGTH), titleError = false) }
    }

    /** Updates the description. */
    fun onDescriptionChange(value: String) {
        updateForm { it.copy(description = value) }
    }

    /** Selects a priority. */
    fun onPriorityChange(value: IssuePriority) {
        updateForm { it.copy(priority = value) }
    }

    /** Selects a status in edit mode. */
    fun onStatusChange(value: IssueStatus) {
        updateForm { it.copy(status = value) }
    }

    /** Validates and saves locally once; repeated calls during a save are ignored. */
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
                repository.createIssue(
                    title = title,
                    description = current.description.trim(),
                    priority = current.priority,
                    status = current.status,
                    clientIssueId = draftClientIssueId(),
                )
            } else {
                repository.updateIssue(
                    id,
                    title,
                    current.description.trim(),
                    current.priority,
                    current.status,
                )
            }
            reset()
            _saved.emit(Unit)
        }
    }

    private fun initialState(): IssueEditorUiState {
        val handle = savedStateHandle
        return IssueEditorUiState(
            title = handle.get<String>(KEY_TITLE).orEmpty(),
            description = handle.get<String>(KEY_DESCRIPTION).orEmpty(),
            priority = handle.get<String>(KEY_PRIORITY)
                ?.let { runCatching { IssuePriority.valueOf(it) }.getOrNull() }
                ?: IssuePriority.MEDIUM,
            status = handle.get<String>(KEY_STATUS)
                ?.let { runCatching { IssueStatus.valueOf(it) }.getOrNull() }
                ?: IssueStatus.OPEN,
            isEditing = handle.get<Boolean>(KEY_IS_EDITING) ?: false,
        )
    }

    private fun applyLoaded(issue: IssueEntity) {
        editingId = issue.id
        savedStateHandle.apply {
            set(KEY_ISSUE_ID, issue.id)
            set(KEY_IS_EDITING, true)
            set(KEY_TITLE, issue.title)
            set(KEY_DESCRIPTION, issue.description)
            set(KEY_PRIORITY, issue.priority.name)
            set(KEY_STATUS, issue.status.name)
        }
        val state = IssueEditorUiState(
            title = issue.title,
            description = issue.description,
            priority = issue.priority,
            status = issue.status,
            isEditing = true,
        )
        baseline = snapshotOf(state)
        _uiState.value = state
    }

    private fun updateForm(transform: (IssueEditorUiState) -> IssueEditorUiState) {
        _uiState.update { current ->
            val next = transform(current)
            val result = next.copy(isDirty = snapshotOf(next) != baseline)
            savedStateHandle.apply {
                set(KEY_TITLE, result.title)
                set(KEY_DESCRIPTION, result.description)
                set(KEY_PRIORITY, result.priority.name)
                set(KEY_STATUS, result.status.name)
            }
            result
        }
    }

    private fun draftClientIssueId(): String {
        savedStateHandle.get<String>(KEY_DRAFT_ID)?.let { return it }
        val generated = UUID.randomUUID().toString()
        savedStateHandle[KEY_DRAFT_ID] = generated
        return generated
    }

    private fun snapshotOf(state: IssueEditorUiState) = FormSnapshot(
        state.title,
        state.description,
        state.priority,
        state.status,
    )
}

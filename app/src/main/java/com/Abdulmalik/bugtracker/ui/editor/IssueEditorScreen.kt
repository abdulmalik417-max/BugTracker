/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueEditorScreen.kt
 * Purpose: Provides the shared create/edit form with validation and save protection.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.Abdulmalik.bugtracker.R
import com.Abdulmalik.bugtracker.data.local.IssuePriority
import com.Abdulmalik.bugtracker.data.local.IssueStatus
import com.Abdulmalik.bugtracker.ui.theme.PriorityCritical
import com.Abdulmalik.bugtracker.ui.theme.PriorityHigh
import com.Abdulmalik.bugtracker.ui.theme.PriorityLow
import com.Abdulmalik.bugtracker.ui.theme.PriorityMedium

/** Create/edit screen; an issueId of zero means a new issue. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueEditorScreen(
    factory: ViewModelProvider.Factory,
    issueId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: IssueEditorViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDiscardDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.saved.collect {
            snackbarHostState.showSnackbar(context.getString(R.string.saved_offline))
        }
    }

    BackHandler {
        if (state.isDirty) showDiscardDialog = true else onBack()
    }

    LaunchedEffect(issueId) {
        if (issueId == 0L) viewModel.reset() else viewModel.load(issueId)
    }
    LaunchedEffect(Unit) {
        viewModel.saved.collect { onBack() }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(
                            if (state.isEditing) R.string.editor_edit_title
                            else R.string.editor_new_title,
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = null,
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = viewModel::save,
                        enabled = !state.isSubmitting,
                    ) {
                        if (state.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(text = stringResource(R.string.save))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::onTitleChange,
                label = { Text(text = stringResource(R.string.field_title)) },
                singleLine = true,
                isError = state.titleError,
                supportingText = {
                    if (state.titleError) {
                        Text(text = stringResource(R.string.error_title_required))
                    } else {
                        Text(text = stringResource(R.string.title_max))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = state.description,
                onValueChange = viewModel::onDescriptionChange,
                label = { Text(text = stringResource(R.string.field_description)) },
                minLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = stringResource(R.string.field_priority),
                style = MaterialTheme.typography.titleSmall,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                IssuePriority.entries.forEach { priority ->
                    val color = priority.color()
                    FilterChip(
                        selected = state.priority == priority,
                        onClick = { viewModel.onPriorityChange(priority) },
                        label = { Text(text = stringResource(priority.label())) },
                        leadingIcon = {
                            if (state.priority == priority) SelectionDot(color)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = color.copy(alpha = 0.22f),
                            selectedLabelColor = color,
                            selectedLeadingIconColor = color,
                        ),
                    )
                }
            }

            Text(
                text = stringResource(R.string.field_status),
                style = MaterialTheme.typography.titleSmall,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                IssueStatus.entries.forEach { status ->
                    val color = MaterialTheme.colorScheme.primary
                    FilterChip(
                        selected = state.status == status,
                        onClick = { viewModel.onStatusChange(status) },
                        label = { Text(text = stringResource(status.label())) },
                        leadingIcon = {
                            if (state.status == status) SelectionDot(color)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = color.copy(alpha = 0.20f),
                            selectedLabelColor = color,
                            selectedLeadingIconColor = color,
                        ),
                    )
                }
            }
        }

        if (showDiscardDialog) {
            AlertDialog(
                onDismissRequest = { showDiscardDialog = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDiscardDialog = false
                            viewModel.discardChanges()
                            onBack()
                        },
                    ) {
                        Text(text = stringResource(R.string.discard_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDiscardDialog = false }) {
                        Text(text = stringResource(R.string.cancel))
                    }
                },
                title = { Text(text = stringResource(R.string.discard_title)) },
                text = { Text(text = stringResource(R.string.discard_message)) },
            )
        }
    }
}

@Composable
private fun SelectionDot(color: Color) {
    Box(
        modifier = Modifier
            .size(8.dp)
            .background(color, CircleShape),
    )
}

@Composable
private fun IssuePriority.color() = when (this) {
    IssuePriority.LOW -> PriorityLow
    IssuePriority.MEDIUM -> PriorityMedium
    IssuePriority.HIGH -> PriorityHigh
    IssuePriority.CRITICAL -> PriorityCritical
}

private fun IssuePriority.label() = when (this) {
    IssuePriority.LOW -> R.string.priority_low
    IssuePriority.MEDIUM -> R.string.priority_medium
    IssuePriority.HIGH -> R.string.priority_high
    IssuePriority.CRITICAL -> R.string.priority_critical
}

private fun IssueStatus.label() = when (this) {
    IssueStatus.OPEN -> R.string.status_open
    IssueStatus.IN_PROGRESS -> R.string.status_in_progress
    IssueStatus.RESOLVED -> R.string.status_resolved
    IssueStatus.CLOSED -> R.string.status_closed
}

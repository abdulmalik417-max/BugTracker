/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueDetailScreen.kt
 * Purpose: Shows complete issue details and edit, status, and delete actions.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.ui.detail

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.Abdulmalik.bugtracker.R
import com.Abdulmalik.bugtracker.data.local.IssueStatus
import com.Abdulmalik.bugtracker.ui.components.PriorityChip
import com.Abdulmalik.bugtracker.ui.detail.DeleteEvent.Deleted
import com.Abdulmalik.bugtracker.ui.detail.DeleteEvent.Failed
import com.Abdulmalik.bugtracker.ui.components.StatusChip
import com.Abdulmalik.bugtracker.ui.components.SyncBadge
import com.Abdulmalik.bugtracker.ui.list.formatIssueDate

/** Detail screen for one issue; navigates back if the issue disappears. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueDetailScreen(
    factory: ViewModelProvider.Factory,
    issueId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onDeleted: () -> Unit,
    onIssueMissing: () -> Unit,
    onMessage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: IssueDetailViewModel = viewModel(factory = factory)
    val issue by viewModel.issue.collectAsStateWithLifecycle()
    var hasLoaded by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var navigatedAway by remember { mutableStateOf(false) }

    LaunchedEffect(issueId) {
        viewModel.load(issueId)
    }
    LaunchedEffect(issue) {
        if (issue != null) {
            hasLoaded = true
        } else if (hasLoaded && !navigatedAway) {
            navigatedAway = true
            onIssueMissing()
        }
    }
    LaunchedEffect(Unit) {
        viewModel.deleteEvents.collect { event ->
            when (event) {
                Deleted -> {
                    navigatedAway = true
                    onMessage(R.string.issue_deleted)
                    onDeleted()
                }

                Failed -> onMessage(R.string.delete_failed_message)
            }
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.issue_details)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = null,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { onEdit(issueId) }) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = stringResource(R.string.edit),
                        )
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(R.string.delete),
                        )
                    }
                },
            )
        },
    ) { padding ->
        val current = issue
        if (current == null) return@Scaffold

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text(
                        text = current.title,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PriorityChip(priority = current.priority)
                        StatusChip(status = current.status)
                        SyncBadge(
                            syncState = current.syncState,
                            syncAttempts = current.syncAttempts,
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.created_at,
                            formatIssueDate(current.createdAt),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(
                            R.string.updated_at,
                            formatIssueDate(current.updatedAt),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    current.lastSyncError?.let { error ->
                        Text(
                            text = stringResource(R.string.last_sync_error, error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Text(
                        text = current.description,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            Text(
                text = stringResource(R.string.change_status),
                style = MaterialTheme.typography.titleSmall,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                IssueStatus.entries.forEach { status ->
                    FilterChip(
                        selected = current.status == status,
                        onClick = { viewModel.changeStatus(status) },
                        label = { Text(text = stringResource(status.label())) },
                    )
                }
            }
        }

        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteDialog = false
                            viewModel.delete()
                        },
                    ) {
                        Text(text = stringResource(R.string.confirm_delete))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = false }) {
                        Text(text = stringResource(R.string.cancel))
                    }
                },
                title = { Text(text = stringResource(R.string.delete_title)) },
                text = { Text(text = stringResource(R.string.delete_message)) },
            )
        }
    }
}

private fun IssueStatus.label() = when (this) {
    IssueStatus.OPEN -> R.string.status_open
    IssueStatus.IN_PROGRESS -> R.string.status_in_progress
    IssueStatus.RESOLVED -> R.string.status_resolved
    IssueStatus.CLOSED -> R.string.status_closed
}

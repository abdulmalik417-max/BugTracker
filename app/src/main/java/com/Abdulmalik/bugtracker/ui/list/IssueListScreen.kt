/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: IssueListScreen.kt
 * Purpose: Displays searchable, filterable issue cards with pull-to-refresh synchronization.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.ui.list

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.Abdulmalik.bugtracker.R
import com.Abdulmalik.bugtracker.data.local.IssueEntity
import com.Abdulmalik.bugtracker.ui.components.EmptyState
import com.Abdulmalik.bugtracker.ui.components.PriorityChip
import com.Abdulmalik.bugtracker.ui.components.StatusChip
import com.Abdulmalik.bugtracker.ui.components.SyncBadge
import com.Abdulmalik.bugtracker.ui.components.SyncStatusBar
import com.Abdulmalik.bugtracker.ui.components.syncMessageFor
import com.Abdulmalik.bugtracker.sync.SyncScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val REFRESH_THRESHOLD = 120f

/** Formats an epoch timestamp using the readable list and detail date format. */
internal fun formatIssueDate(epochMillis: Long): String =
    SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.ENGLISH).format(Date(epochMillis))

/** Main screen that lists issues and supports search, filtering, and refresh. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueListScreen(
    factory: ViewModelProvider.Factory,
    onOpenIssue: (Long) -> Unit,
    onCreateIssue: () -> Unit,
    onAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: IssueListViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pullOffset by remember { mutableFloatStateOf(0f) }
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.syncReports.collect { report ->
            snackbarHostState.showSnackbar(context.getString(syncMessageFor(report)))
        }
    }

    val retryFailed: () -> Unit = {
        scope.launch(Dispatchers.IO) { SyncScheduler.retryNow(context) }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onAbout) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = stringResource(R.string.about),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateIssue) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.new_issue),
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var tracking = false
                        while (true) {
                            val pointer = awaitPointerEvent().changes
                                .firstOrNull { it.id == down.id } ?: break
                            if (!pointer.pressed) break
                            val distance = pointer.position.y - down.position.y
                            if (distance > 0f) {
                                tracking = true
                                pullOffset = distance.coerceAtMost(REFRESH_THRESHOLD * 1.5f)
                                pointer.consume()
                            }
                        }
                        if (tracking && pullOffset >= REFRESH_THRESHOLD) viewModel.refresh()
                        pullOffset = 0f
                    }
                },
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                SyncStatusBar()

                AnimatedVisibility(visible = pullOffset > 0f) {
                    LinearProgressIndicator(
                        progress = (pullOffset / REFRESH_THRESHOLD).coerceIn(0f, 1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    )
                }

                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::onSearchQueryChange,
                    singleLine = true,
                    placeholder = { Text(text = stringResource(R.string.search_placeholder)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                        )
                    },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.onSearchQueryChange("") },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.clear_search),
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(items = StatusFilter.entries, key = { it.name }) { filter ->
                        FilterChip(
                            selected = state.filter == filter,
                            onClick = { viewModel.onFilterSelected(filter) },
                            label = { Text(text = stringResource(filter.label())) },
                        )
                    }
                }

                if (state.issues.isEmpty()) {
                    if (state.searchQuery.isNotBlank()) {
                        SearchEmptyState(
                            onClearSearch = { viewModel.onSearchQueryChange("") },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        EmptyState(
                            onCreateIssue = onCreateIssue,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(items = state.issues, key = { it.id }) { issue ->
                            IssueCard(
                                issue = issue,
                                onClick = { onOpenIssue(issue.id) },
                                onRetryFailed = retryFailed,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Shown when a search returns no matching issues. */
@Composable
private fun SearchEmptyState(
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        modifier = modifier.padding(32.dp),
    ) {
        Icon(
            imageVector = Icons.Default.SearchOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Text(
            text = stringResource(R.string.search_empty_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.search_empty_message),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onClearSearch) {
            Text(text = stringResource(R.string.clear_search))
        }
    }
}

@Composable
private fun IssueCard(
    issue: IssueEntity,
    onClick: () -> Unit,
    onRetryFailed: () -> Unit,
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = issue.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = issue.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PriorityChip(priority = issue.priority)
                StatusChip(status = issue.status)
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.created_at, formatIssueDate(issue.createdAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SyncBadge(
                    syncState = issue.syncState,
                    syncAttempts = issue.syncAttempts,
                    onRetry = onRetryFailed,
                )
            }
        }
    }
}

private fun StatusFilter.label() = when (this) {
    StatusFilter.ALL -> R.string.filter_all
    StatusFilter.OPEN -> R.string.filter_open
    StatusFilter.IN_PROGRESS -> R.string.filter_in_progress
    StatusFilter.RESOLVED -> R.string.filter_resolved
    StatusFilter.CLOSED -> R.string.filter_closed
}

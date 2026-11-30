/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: SyncStatusBar.kt
 * Purpose: Shows real connectivity, pending counts, failed counts, and active WorkManager state.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.Abdulmalik.bugtracker.BugTrackerApp
import com.Abdulmalik.bugtracker.R
import com.Abdulmalik.bugtracker.data.repository.SyncReport
import com.Abdulmalik.bugtracker.sync.SyncScheduler
import com.Abdulmalik.bugtracker.sync.SyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Maps a structured sync outcome to a safe, user-facing message. */
internal fun syncMessageFor(report: SyncReport): Int = when {
    report.hasFailures || !report.pullSucceeded -> R.string.sync_failed_message
    else -> R.string.sync_complete
}

/** Compact status bar placed under the issue list top app bar. */
@Composable
fun SyncStatusBar(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val app = context.applicationContext as BugTrackerApp
    val scope = rememberCoroutineScope()

    val isOnline by app.networkMonitor.isOnline.collectAsStateWithLifecycle(true)
    val pending by app.repository.observePendingCount().collectAsStateWithLifecycle(0)
    val failed by app.repository.observeFailedCount().collectAsStateWithLifecycle(0)
    val workInfos by remember {
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(SyncWorker.UNIQUE_WORK_NAME)
    }.collectAsStateWithLifecycle(emptyList())

    val activeSync = workInfos.any {
        it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING
    }

    Column(modifier = modifier) {
        if (activeSync) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
            )
        }

        when {
            !isOnline -> StatusSurface(
                text = stringResource(R.string.offline_banner),
                warning = true,
            )

            failed > 0 -> StatusSurface(
                text = pluralStringResource(R.plurals.failed_count, failed, failed),
                warning = true,
                onClick = {
                    scope.launch(Dispatchers.IO) { SyncScheduler.retryNow(context) }
                },
            )

            pending > 0 -> StatusSurface(
                text = pluralStringResource(R.plurals.pending_count, pending, pending),
            )

            else -> StatusSurface(text = stringResource(R.string.all_synced))
        }
    }
}

@Composable
private fun StatusSurface(
    text: String,
    warning: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val container = if (warning) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val content = if (warning) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    if (onClick != null) {
        Surface(
            color = container,
            contentColor = content,
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
        ) {
            StatusText(text)
        }
    } else {
        Surface(
            color = container,
            contentColor = content,
            modifier = Modifier.fillMaxWidth(),
        ) {
            StatusText(text)
        }
    }
}

@Composable
private fun StatusText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

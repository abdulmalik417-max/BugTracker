/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: SyncBadge.kt
 * Purpose: Shows whether an issue is synced, pending, or permanently failed.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.Abdulmalik.bugtracker.R
import com.Abdulmalik.bugtracker.data.local.SyncState
import com.Abdulmalik.bugtracker.data.repository.IssueRepository
import com.Abdulmalik.bugtracker.ui.theme.StatusActive
import com.Abdulmalik.bugtracker.ui.theme.StatusPositive

/** Displays a compact synchronization badge derived from real Room metadata. */
@Composable
fun SyncBadge(
    syncState: SyncState,
    syncAttempts: Int,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    val failed = syncState != SyncState.SYNCED &&
        syncAttempts >= IssueRepository.MAX_ATTEMPTS_PER_ISSUE
    val label = when {
        syncState == SyncState.SYNCED -> R.string.sync_synced
        failed -> R.string.sync_failed
        else -> R.string.sync_pending
    }
    val color: Color = when {
        syncState == SyncState.SYNCED -> StatusPositive
        failed -> MaterialTheme.colorScheme.error
        else -> StatusActive
    }
    val icon: ImageVector = when {
        syncState == SyncState.SYNCED -> Icons.Default.CheckCircle
        failed -> Icons.Default.Error
        else -> Icons.Default.Schedule
    }

    Row(modifier = modifier) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = stringResource(label),
            color = color,
            style = MaterialTheme.typography.labelMedium,
        )
        if (failed && onRetry != null) {
            TextButton(
                onClick = onRetry,
                modifier = Modifier.padding(start = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.retry),
                    color = color,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

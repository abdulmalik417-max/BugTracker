/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: StatusChip.kt
 * Purpose: Displays the workflow status of an issue with a distinct accessible color.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.Abdulmalik.bugtracker.R
import com.Abdulmalik.bugtracker.data.local.IssueStatus
import com.Abdulmalik.bugtracker.ui.theme.StatusActive
import com.Abdulmalik.bugtracker.ui.theme.StatusNeutral
import com.Abdulmalik.bugtracker.ui.theme.StatusPositive

/** Renders the supplied issue status using the assigned status color. */
@Composable
fun StatusChip(status: IssueStatus, modifier: Modifier = Modifier) {
    val color = when (status) {
        IssueStatus.OPEN -> StatusNeutral
        IssueStatus.IN_PROGRESS -> StatusActive
        IssueStatus.RESOLVED, IssueStatus.CLOSED -> StatusPositive
    }
    val label = when (status) {
        IssueStatus.OPEN -> R.string.status_open
        IssueStatus.IN_PROGRESS -> R.string.status_in_progress
        IssueStatus.RESOLVED -> R.string.status_resolved
        IssueStatus.CLOSED -> R.string.status_closed
    }

    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(label),
            color = color,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: PriorityChip.kt
 * Purpose: Displays an issue priority with an accessible, color-coded chip.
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
import com.Abdulmalik.bugtracker.data.local.IssuePriority
import com.Abdulmalik.bugtracker.ui.theme.PriorityCritical
import com.Abdulmalik.bugtracker.ui.theme.PriorityHigh
import com.Abdulmalik.bugtracker.ui.theme.PriorityLow
import com.Abdulmalik.bugtracker.ui.theme.PriorityMedium

/** Renders the supplied priority using the assigned priority color. */
@Composable
fun PriorityChip(priority: IssuePriority, modifier: Modifier = Modifier) {
    val color = when (priority) {
        IssuePriority.LOW -> PriorityLow
        IssuePriority.MEDIUM -> PriorityMedium
        IssuePriority.HIGH -> PriorityHigh
        IssuePriority.CRITICAL -> PriorityCritical
    }
    val label = when (priority) {
        IssuePriority.LOW -> R.string.priority_low
        IssuePriority.MEDIUM -> R.string.priority_medium
        IssuePriority.HIGH -> R.string.priority_high
        IssuePriority.CRITICAL -> R.string.priority_critical
    }

    Surface(
        color = color.copy(alpha = 0.16f),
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

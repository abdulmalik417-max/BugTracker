/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: AboutDialog.kt
 * Purpose: Displays application name, actual version, author, and assignment details.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.Abdulmalik.bugtracker.BuildConfig
import com.Abdulmalik.bugtracker.R

/** Modal About dialog opened from the issue list top bar. */
@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.close))
            }
        },
        title = { Text(text = stringResource(R.string.about_title)) },
        text = {
            Column {
                Text(text = stringResource(R.string.app_name))
                Text(
                    text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(text = stringResource(R.string.about_author))
                Text(text = stringResource(R.string.about_assignment))
                Text(text = stringResource(R.string.about_description))
            }
        },
    )
}

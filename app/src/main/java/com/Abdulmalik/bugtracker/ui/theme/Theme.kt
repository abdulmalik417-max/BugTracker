/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: Theme.kt
 * Purpose: Applies hand-defined light and dark Material 3 color schemes with dynamic color disabled.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = Teal800,
    onPrimary = Slate50,
    primaryContainer = Teal100,
    onPrimaryContainer = Teal900,
    secondary = Amber600,
    onSecondary = Slate950,
    secondaryContainer = Amber100,
    onSecondaryContainer = Slate900,
    background = Slate50,
    onBackground = Slate900,
    surface = Slate50,
    onSurface = Slate900,
    surfaceVariant = Slate200,
    onSurfaceVariant = Slate600,
    error = PriorityCritical,
)

private val DarkColors = darkColorScheme(
    primary = Amber400,
    onPrimary = Slate950,
    primaryContainer = Teal900,
    onPrimaryContainer = Teal100,
    secondary = Amber400,
    onSecondary = Slate950,
    secondaryContainer = Slate850,
    onSecondaryContainer = Amber100,
    background = Slate950,
    onBackground = Slate50,
    surface = Slate950,
    onSurface = Slate50,
    surfaceVariant = Slate850,
    onSurfaceVariant = Slate200,
    error = PriorityCritical,
)

/** Applies the Bug Tracker visual identity to the given composable content. */
@Composable
fun BugTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content,
    )
}

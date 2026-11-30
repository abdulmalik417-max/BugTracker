/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: MainActivity.kt
 * Purpose: Hosts edge-to-edge Compose navigation for the Bug Tracker application.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.Modifier
import com.Abdulmalik.bugtracker.ui.navigation.AppNavigation
import com.Abdulmalik.bugtracker.ui.theme.BugTrackerTheme

/** The single activity of the application, hosting all Compose screens. */
class MainActivity : ComponentActivity() {
    /** Initializes edge-to-edge rendering and the Compose navigation graph. */
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as BugTrackerApp
        setContent {
            BugTrackerTheme {
                AppNavigation(
                    factory = app.viewModelFactory,
                    modifier = Modifier,
                )
            }
        }
    }
}

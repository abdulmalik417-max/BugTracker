/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: MainActivity.kt
 * Purpose: Hosts the Jetpack Compose content of the Bug Tracker application.
 * Author: Abdulmalik Mohsen
 */
package com.osama.bugtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Text
import com.osama.bugtracker.ui.theme.BugTrackerTheme

/** The single activity of the application, hosting all Compose screens. */
class MainActivity : ComponentActivity() {
    /** Initializes edge-to-edge rendering and the Compose content. */
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            BugTrackerTheme {
                Text(text = getString(R.string.app_name))
            }
        }
    }
}

/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: AppNavigation.kt
 * Purpose: Defines navigation between the issue list, detail, editor, and About dialog.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.Abdulmalik.bugtracker.ui.components.AboutDialog
import com.Abdulmalik.bugtracker.ui.detail.IssueDetailScreen
import com.Abdulmalik.bugtracker.ui.editor.IssueEditorScreen
import com.Abdulmalik.bugtracker.ui.list.IssueListScreen

private const val LIST_ROUTE = "issues"
private const val DETAIL_ROUTE = "issue/{issueId}"
private const val EDITOR_ROUTE = "issue/{issueId}/edit"
private const val ARG_ISSUE_ID = "issueId"

/** Hosts the single-activity navigation graph. */
@Composable
fun AppNavigation(
    factory: ViewModelProvider.Factory,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    var showAbout by remember { mutableStateOf(false) }

    NavHost(
        navController = navController,
        startDestination = LIST_ROUTE,
        modifier = modifier,
    ) {
        composable(LIST_ROUTE) {
            IssueListScreen(
                factory = factory,
                onOpenIssue = { id -> navController.navigate("issue/$id") },
                onCreateIssue = { navController.navigate("issue/0/edit") },
                onAbout = { showAbout = true },
            )
        }

        composable(
            route = DETAIL_ROUTE,
            arguments = listOf(navArgument(ARG_ISSUE_ID) { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong(ARG_ISSUE_ID) ?: 0L
            IssueDetailScreen(
                factory = factory,
                issueId = id,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate("issue/$id/edit") },
            )
        }

        composable(
            route = EDITOR_ROUTE,
            arguments = listOf(navArgument(ARG_ISSUE_ID) { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong(ARG_ISSUE_ID) ?: 0L
            IssueEditorScreen(
                factory = factory,
                issueId = id,
                onBack = { navController.popBackStack() },
            )
        }
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}

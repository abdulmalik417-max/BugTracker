/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: AppNavigation.kt
 * Purpose: Defines navigation between issue screens and idempotent return-to-list behavior.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showAbout by remember { mutableStateOf(false) }
    var messageRes by remember { mutableStateOf<Int?>(null) }

    val navigateToList: () -> Unit = {
        navController.popBackStack(LIST_ROUTE, false)
    }

    LaunchedEffect(messageRes) {
        messageRes?.let { resId ->
            snackbarHostState.showSnackbar(context.getString(resId))
            messageRes = null
        }
    }

    Box(modifier = modifier) {
        NavHost(
            navController = navController,
            startDestination = LIST_ROUTE,
            modifier = Modifier.matchParentSize(),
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
                    onBack = navigateToList,
                    onEdit = { navController.navigate("issue/$id/edit") },
                    onDeleted = navigateToList,
                    onIssueMissing = navigateToList,
                    onMessage = { messageRes = it },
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

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}

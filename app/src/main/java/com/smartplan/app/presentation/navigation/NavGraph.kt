package com.smartplan.app.presentation.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.smartplan.app.presentation.chat.ChatScreen
import com.smartplan.app.presentation.dev.DevPanelScreen
import com.smartplan.app.presentation.focus.FocusScreen
import com.smartplan.app.presentation.insights.InsightsScreen
import com.smartplan.app.presentation.projects.ProjectsScreen
import com.smartplan.app.presentation.settings.SettingsScreen
import com.smartplan.app.presentation.tasks.TasksScreen
import com.smartplan.app.presentation.today.TodayScreen

@Composable
fun SmartPlanNavGraph() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val bannerViewModel: AppBannerViewModel = hiltViewModel()
    val bannerState by bannerViewModel.state.collectAsState()

    LaunchedEffect(currentDestination?.route) {
        bannerViewModel.refreshVisibility()
    }

    Scaffold(
        bottomBar = {
            val showBottomBar = currentDestination?.route != Screen.Dev.route
            if (showBottomBar) {
                NavigationBar {
                bottomNavItems.forEach { item ->
                    val selected = when (item.screen) {
                        Screen.Chat -> currentDestination?.hierarchy?.any {
                            it.route == Screen.Chat.route || it.route == Screen.ChatNew.route
                        } == true
                        else -> currentDestination?.hierarchy?.any {
                            it.route == item.screen.route
                        } == true
                    }

                    NavigationBarItem(
                        icon = {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label
                            )
                        },
                        label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                        selected = selected,
                        onClick = {
                            navController.navigate(item.screen.route) {
                                // Pop up to the start destination to avoid building a large back stack
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                // Avoid multiple copies of the same destination
                                launchSingleTop = true
                                // Restore state when re-selecting a previously selected item
                                restoreState = true
                            }
                        }
                    )
                }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (bannerState.shouldShowSyncBanner && currentDestination?.route != Screen.Dev.route) {
                SyncPromptBanner(
                    onOpenSettings = {
                        bannerViewModel.dismissSyncBanner()
                        navController.navigate(Screen.Settings.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onDismiss = bannerViewModel::dismissSyncBanner
                )
            }

            NavHost(
                navController = navController,
                startDestination = Screen.Today.route,
                modifier = Modifier.weight(1f)
            ) {
                composable(Screen.Today.route) {
                    TodayScreen(
                        onNavigateToChat = {
                            navController.navigate(Screen.ChatNew.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
                composable(Screen.Tasks.route) {
                    TasksScreen()
                }
                composable(Screen.Projects.route) {
                    ProjectsScreen(
                        onNavigateToTasks = {
                            navController.navigate(Screen.Tasks.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
                composable(Screen.Chat.route) {
                    ChatScreen(launchNewConversationOnEntry = false)
                }
                composable(Screen.ChatNew.route) {
                    ChatScreen(launchNewConversationOnEntry = true)
                }
                composable(Screen.Focus.route) {
                    FocusScreen()
                }
                composable(Screen.Insights.route) {
                    InsightsScreen()
                }
                composable(Screen.Settings.route) {
                    SettingsScreen(
                        onNavigateToDev = {
                            navController.navigate(Screen.Dev.route)
                        }
                    )
                }
                composable(Screen.Dev.route) {
                    DevPanelScreen(
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncPromptBanner(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudSync,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sync your data",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Log in with Supabase to back up tasks and projects, or keep everything stored locally on this device.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Open settings")
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Keep local")
                }
            }
        }
    }
}

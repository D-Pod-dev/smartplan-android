package com.smartplan.app.presentation.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartplan.app.domain.model.Task
import com.smartplan.app.presentation.components.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    onNavigateToChat: () -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var isSearchExpanded by remember { mutableStateOf(false) }

    // Dialogs
    state.taskToComplete?.let { task ->
        val maxAmount = task.objective.amountDouble
        ObjectiveCompletionDialog(
            task = task,
            maxAmount = maxAmount,
            onCompleteFullly = { viewModel.onCompleteWithAmount(task, null) },
            onCompletePartially = { viewModel.onCompleteWithAmount(task, it) },
            onDismiss = viewModel::onDismissCompleteDialog
        )
    }

    state.taskToDelete?.let { task ->
        DeleteConfirmDialog(
            itemName = task.title,
            onConfirm = viewModel::onConfirmDelete,
            onDismiss = viewModel::onDismissDelete
        )
    }

    state.taskToEdit?.let { task ->
        TaskFormSheet(
            initial = TaskFormState.fromTask(task, lockedByProject = task.isProjectTask),
            availableTags = state.allTags,
            onSave = { formState ->
                viewModel.onSaveEdit(
                    formState.toTask(existingId = task.id, projectId = task.projectId, createdAt = task.createdAt)
                )
            },
            onDismiss = viewModel::onDismissEdit,
            isEdit = true
        )
    }

    if (state.showCreateForm) {
        TaskFormSheet(
            initial = TaskFormState(inToday = true),
            availableTags = state.allTags,
            onSave = viewModel::onCreateTask,
            onDismiss = viewModel::onDismissCreateForm
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column {
                            Text("Today", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = formatTodayHeader(state.today),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onNavigateToChat) {
                            Icon(
                                imageVector = Icons.Outlined.SmartToy,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Plan my day", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { isSearchExpanded = !isSearchExpanded }) {
                        Icon(
                            imageVector = if (isSearchExpanded) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = if (isSearchExpanded) "Close search" else "Search today's tasks"
                        )
                    }

                    // Backlog toggle
                    BadgedBox(
                        badge = {
                            if (state.backlogCount > 0) {
                                Badge { Text(state.backlogCount.toString()) }
                            }
                        }
                    ) {
                        IconButton(onClick = viewModel::onToggleBacklog) {
                            Icon(
                                imageVector = Icons.Outlined.Inbox,
                                contentDescription = "Toggle backlog",
                                tint = if (state.showBacklog) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::onShowCreateForm) {
                Icon(Icons.Default.Add, "Add task")
            }
        }
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                if (isSearchExpanded) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        placeholder = { Text("Search today's tasks") },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotBlank()) {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true
                    )
                } else {
                    SortFilterBar(
                        sortFilter = state.sortFilter,
                        onSortFilterChange = viewModel::onSortFilterChange,
                        modifier = Modifier.height(56.dp)
                    )
                }
            }

            // Backlog section
            if (state.showBacklog) {
                item {
                    Text(
                        "Backlog (${state.backlogCount})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                if (state.backlogTasks.isEmpty()) {
                    item {
                        EmptyState(
                            message = "No backlog items",
                            subtitle = "You're all caught up!"
                        )
                    }
                } else {
                    items(state.backlogTasks, key = { "backlog_${it.id}" }) { task ->
                        TaskCard(
                            task = task,
                            onToggleComplete = viewModel::onToggleComplete,
                            onEdit = viewModel::onEditTask,
                            onDelete = viewModel::onRequestDelete
                        )
                    }
                }

                item { HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp)) }

                item {
                    Text(
                        "Today",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }

            // Today tasks
            if (state.todayTasks.isEmpty()) {
                item {
                    EmptyState(
                        message = "Nothing scheduled for today",
                        subtitle = "Tap + to create a task or check the backlog"
                    )
                }
            } else {
                items(state.todayTasks, key = { it.id }) { task ->
                    TaskCard(
                        task = task,
                        onToggleComplete = viewModel::onToggleComplete,
                        onEdit = viewModel::onEditTask,
                        onDelete = viewModel::onRequestDelete
                    )
                }
            }

            // Bottom spacer for FAB
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

private fun formatTodayHeader(today: String): String {
    return try {
        val date = LocalDate.parse(today)
        val dayOfWeek = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
        val month = date.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
        "$dayOfWeek, $month ${date.dayOfMonth}"
    } catch (e: Exception) {
        today
    }
}

package com.smartplan.app.presentation.tasks

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartplan.app.presentation.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    viewModel: TasksViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var isSearchExpanded by remember { mutableStateOf(false) }

    // Dialogs
    state.taskToComplete?.let { task ->
        ObjectiveCompletionDialog(
            task = task,
            maxAmount = task.objective.amountDouble,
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
            availableTags = state.allTags,
            onSave = viewModel::onCreateTask,
            onDismiss = viewModel::onDismissCreateForm
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tasks") },
                actions = {
                    IconButton(onClick = { isSearchExpanded = !isSearchExpanded }) {
                        Icon(
                            imageVector = if (isSearchExpanded) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = if (isSearchExpanded) "Close search" else "Search tasks"
                        )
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${state.tasks.size} task${if (state.tasks.size != 1) "s" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                if (isSearchExpanded) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        placeholder = { Text("Search tasks") },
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

            if (state.tasks.isEmpty()) {
                item {
                    EmptyState(
                        message = "No tasks yet",
                        subtitle = "Tap + to create your first task"
                    )
                }
            } else {
                items(state.tasks, key = { it.id }) { task ->
                    TaskCard(
                        task = task,
                        onToggleComplete = viewModel::onToggleComplete,
                        onEdit = viewModel::onEditTask,
                        onDelete = viewModel::onRequestDelete
                    )
                }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

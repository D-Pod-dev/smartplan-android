package com.smartplan.app.presentation.projects

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartplan.app.domain.model.*
import com.smartplan.app.presentation.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsScreen(
    onNavigateToTasks: () -> Unit = {},
    viewModel: ProjectsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var isSearchExpanded by remember { mutableStateOf(false) }

    // Navigate to Tasks when "Go to task" is tapped
    LaunchedEffect(state.navigateToTaskId) {
        if (state.navigateToTaskId != null) {
            onNavigateToTasks()
            viewModel.onNavigatedToTask()
        }
    }

    // Dialogs
    state.projectToDelete?.let { project ->
        AlertDialog(
            onDismissRequest = viewModel::onDismissDelete,
            title = { Text("Delete Project") },
            text = { Text("Delete \"${project.title}\"? All associated tasks will also be deleted.") },
            confirmButton = {
                Button(
                    onClick = viewModel::onConfirmDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::onDismissDelete) { Text("Cancel") }
            }
        )
    }

    state.projectToEdit?.let { project ->
        ProjectFormSheet(
            initial = ProjectFormState.fromProject(project),
            availableTags = state.allTags,
            onSave = viewModel::onSaveEdit,
            onDismiss = viewModel::onDismissEdit,
            isEdit = true
        )
    }

    if (state.showCreateForm) {
        ProjectFormSheet(
            availableTags = state.allTags,
            onSave = viewModel::onCreateProject,
            onDismiss = viewModel::onDismissCreateForm
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Projects") },
                actions = {
                    IconButton(onClick = { isSearchExpanded = !isSearchExpanded }) {
                        Icon(
                            imageVector = if (isSearchExpanded) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = if (isSearchExpanded) "Close search" else "Search projects"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::onShowCreateForm) {
                Icon(Icons.Default.Add, "Add project")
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isSearchExpanded) {
                item {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search projects") },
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
                }
            }

            if (state.projects.isEmpty()) {
                item {
                    EmptyState(
                        message = "No projects yet",
                        subtitle = "Tap + to create a project and track your long-term goals"
                    )
                }
            } else {
                items(state.projects, key = { it.project.id }) { item ->
                    ProjectCard(
                        item = item,
                        onEdit = { viewModel.onEditProject(item.project) },
                        onDelete = { viewModel.onRequestDelete(item.project) },
                        onGoToTask = {
                            item.autoTaskId?.let { viewModel.onGoToTask(it) }
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@Composable
fun ProjectCard(
    item: ProjectWithDailyLoad,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onGoToTask: () -> Unit,
    modifier: Modifier = Modifier
) {
    val project = item.project
    val totalAmount = project.objective.amountDouble ?: 0.0
    val progress = project.progress
    val progressFraction = if (totalAmount > 0) (progress / totalAmount).toFloat().coerceIn(0f, 1f) else 0f
    var expanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = project.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        PriorityBadge(project.priority)
                    }

                    if (project.hasObjective) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${project.objective.amount} ${project.objective.unit}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (project.objective.notes.isNotBlank()) {
                            Text(
                                text = project.objective.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Expand toggle
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Progress bar
            if (totalAmount > 0) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Progress: ${formatProgress(progress)} / ${project.objective.amount} ${project.objective.unit}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${(progressFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            // Meta row
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (project.hasDueDate) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Outlined.CalendarToday,
                            null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            project.dueDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (item.daysLeft > 0) {
                    Text(
                        "${item.daysLeft} day${if (item.daysLeft != 1L) "s" else ""} left",
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            item.daysLeft <= 3 -> MaterialTheme.colorScheme.error
                            item.daysLeft <= 7 -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                if (item.dailyAmount > 0) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            "${item.dailyAmount} ${project.objective.unit}/day",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Tags
            if (project.tags.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    project.tags.filter { it != "Project" }.take(3).forEach { TagChip(it) }
                }
            }

            // Expanded: action buttons
            if (expanded) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (item.autoTaskId != null) {
                        OutlinedButton(
                            onClick = onGoToTask,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Outlined.Task, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Go to task", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Outlined.Delete, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

private fun formatProgress(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else "%.1f".format(value)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectFormSheet(
    initial: ProjectFormState = ProjectFormState(),
    availableTags: List<String> = emptyList(),
    onSave: (ProjectFormState) -> Unit,
    onDismiss: () -> Unit,
    isEdit: Boolean = false
) {
    var state by remember { mutableStateOf(initial) }
    var tagInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.fillMaxHeight(0.95f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isEdit) "Edit Project" else "New Project",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            OutlinedTextField(
                value = state.title,
                onValueChange = { state = state.copy(title = it) },
                label = { Text("Title *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = state.dueDate,
                onValueChange = { state = state.copy(dueDate = it) },
                label = { Text("Due Date") },
                placeholder = { Text("YYYY-MM-DD") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            PrioritySelector(
                selected = state.priority,
                onSelect = { state = state.copy(priority = it) }
            )

            // Objective section
            Text("Objective", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.objectiveAmount,
                    onValueChange = { state = state.copy(objectiveAmount = it) },
                    label = { Text("Amount") },
                    placeholder = { Text("10") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = state.objectiveUnit,
                    onValueChange = { state = state.copy(objectiveUnit = it) },
                    label = { Text("Unit") },
                    placeholder = { Text("chapters") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
            OutlinedTextField(
                value = state.objectiveNotes,
                onValueChange = { state = state.copy(objectiveNotes = it) },
                label = { Text("Notes") },
                placeholder = { Text("Additional context") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2
            )

            // Progress
            OutlinedTextField(
                value = state.progress,
                onValueChange = { state = state.copy(progress = it.filter { c -> c.isDigit() || c == '.' }) },
                label = { Text("Progress (already completed)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )

            // Tags
            TagsInput(
                tags = state.tags,
                availableTags = availableTags,
                tagInput = tagInput,
                onTagInputChange = { tagInput = it },
                onAddTag = { tag ->
                    val t = tag.trim()
                    if (t.isNotBlank() && t.lowercase() != "project" && !state.tags.contains(t)) {
                        state = state.copy(tags = state.tags + t)
                    }
                    tagInput = ""
                },
                onRemoveTag = { tag ->
                    if (tag.lowercase() != "project") {
                        state = state.copy(tags = state.tags - tag)
                    }
                }
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = { onSave(state) },
                    modifier = Modifier.weight(1f),
                    enabled = state.title.isNotBlank()
                ) { Text(if (isEdit) "Save Changes" else "Create Project") }
            }
        }
    }
}

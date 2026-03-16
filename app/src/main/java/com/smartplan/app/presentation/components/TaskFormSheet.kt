package com.smartplan.app.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.smartplan.app.domain.model.*

data class TaskFormState(
    val title: String = "",
    val dueDate: String = "",
    val dueTime: String = "",
    val priority: Priority = Priority.NONE,
    val tags: List<String> = emptyList(),
    val timeAllocated: String = "",
    val objectiveAmount: String = "",
    val objectiveUnit: String = "",
    val objectiveNotes: String = "",
    val recurrenceType: RecurrenceType = RecurrenceType.NONE,
    val recurrenceInterval: String = "1",
    val recurrenceUnit: RecurrenceUnit = RecurrenceUnit.DAY,
    val recurrenceDaysOfWeek: List<DayOfWeek> = emptyList(),
    val inToday: Boolean = false,
    // Locked fields (for project-linked tasks)
    val titleLocked: Boolean = false,
    val dueDateLocked: Boolean = false,
    val priorityLocked: Boolean = false,
    val objectiveLocked: Boolean = false
) {
    fun toTask(existingId: Long = 0L, projectId: Long? = null, createdAt: Long = System.currentTimeMillis()): Task = Task(
        id = existingId,
        title = title.ifBlank { "Untitled task" },
        due = TaskDue(date = dueDate, time = dueTime),
        priority = priority,
        tags = tags,
        timeAllocated = timeAllocated.toIntOrNull(),
        objective = Objective(
            amount = objectiveAmount,
            unit = objectiveUnit,
            notes = objectiveNotes
        ),
        projectId = projectId,
        recurrence = Recurrence(
            type = recurrenceType,
            interval = recurrenceInterval.toIntOrNull(),
            unit = if (recurrenceType == RecurrenceType.CUSTOM) recurrenceUnit else null,
            daysOfWeek = recurrenceDaysOfWeek
        ),
        inToday = inToday,
        createdAt = createdAt
    )

    companion object {
        fun fromTask(task: Task, lockedByProject: Boolean = false): TaskFormState = TaskFormState(
            title = task.title,
            dueDate = task.due.date,
            dueTime = task.due.time,
            priority = task.priority,
            tags = task.tags,
            timeAllocated = task.timeAllocated?.toString() ?: "",
            objectiveAmount = task.objective.amount,
            objectiveUnit = task.objective.unit,
            objectiveNotes = task.objective.notes,
            recurrenceType = task.recurrence.type,
            recurrenceInterval = task.recurrence.interval?.toString() ?: "1",
            recurrenceUnit = task.recurrence.unit ?: RecurrenceUnit.DAY,
            recurrenceDaysOfWeek = task.recurrence.daysOfWeek,
            inToday = task.inToday,
            titleLocked = lockedByProject,
            dueDateLocked = lockedByProject,
            priorityLocked = lockedByProject,
            objectiveLocked = lockedByProject
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskFormSheet(
    initial: TaskFormState = TaskFormState(),
    availableTags: List<String> = emptyList(),
    onSave: (TaskFormState) -> Unit,
    onDismiss: () -> Unit,
    isEdit: Boolean = false
) {
    var state by remember { mutableStateOf(initial) }
    var showAdvanced by remember { mutableStateOf(
        initial.recurrenceType != RecurrenceType.NONE ||
        initial.objectiveAmount.isNotBlank() ||
        initial.timeAllocated.isNotBlank()
    )}
    var tagInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.fillMaxHeight(0.95f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Text(
                text = if (isEdit) "Edit Task" else "New Task",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            // Title
            OutlinedTextField(
                value = state.title,
                onValueChange = { if (!state.titleLocked) state = state.copy(title = it) },
                label = { Text("Title *") },
                enabled = !state.titleLocked,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            // Due date + time row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = state.dueDate,
                    onValueChange = { if (!state.dueDateLocked) state = state.copy(dueDate = it) },
                    label = { Text("Due Date") },
                    placeholder = { Text("YYYY-MM-DD") },
                    enabled = !state.dueDateLocked,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = state.dueTime,
                    onValueChange = { state = state.copy(dueTime = it) },
                    label = { Text("Due Time") },
                    placeholder = { Text("HH:MM") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }

            // Priority selector
            PrioritySelector(
                selected = state.priority,
                onSelect = { if (!state.priorityLocked) state = state.copy(priority = it) },
                enabled = !state.priorityLocked
            )

            // Today toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Add to Today",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = state.inToday,
                    onCheckedChange = { state = state.copy(inToday = it) },
                    colors = SwitchDefaults.colors(
                        uncheckedThumbColor = MaterialTheme.colorScheme.surface,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }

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

            // Advanced toggle
            TextButton(
                onClick = { showAdvanced = !showAdvanced },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (showAdvanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(if (showAdvanced) "Hide advanced" else "Show advanced (time, objective, recurrence)")
            }

            AnimatedVisibility(visible = showAdvanced) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Time allocated
                    OutlinedTextField(
                        value = state.timeAllocated,
                        onValueChange = { state = state.copy(timeAllocated = it.filter { c -> c.isDigit() }) },
                        label = { Text("Time Allocated (minutes)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    // Objective section
                    if (!state.objectiveLocked) {
                        Text("Objective", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = state.objectiveAmount,
                                onValueChange = { state = state.copy(objectiveAmount = it) },
                                label = { Text("Amount") },
                                placeholder = { Text("3") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                            OutlinedTextField(
                                value = state.objectiveUnit,
                                onValueChange = { state = state.copy(objectiveUnit = it) },
                                label = { Text("Unit") },
                                placeholder = { Text("pages") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                        OutlinedTextField(
                            value = state.objectiveNotes,
                            onValueChange = { state = state.copy(objectiveNotes = it) },
                            label = { Text("Notes") },
                            placeholder = { Text("e.g. finish body paragraphs") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 2
                        )
                    }

                    // Recurrence
                    Text("Recurrence", style = MaterialTheme.typography.titleSmall)
                    RecurrenceSelector(
                        recurrenceType = state.recurrenceType,
                        interval = state.recurrenceInterval,
                        unit = state.recurrenceUnit,
                        daysOfWeek = state.recurrenceDaysOfWeek,
                        onTypeChange = { state = state.copy(recurrenceType = it) },
                        onIntervalChange = { state = state.copy(recurrenceInterval = it) },
                        onUnitChange = { state = state.copy(recurrenceUnit = it) },
                        onDaysOfWeekChange = { state = state.copy(recurrenceDaysOfWeek = it) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) { Text("Cancel") }
                Button(
                    onClick = { onSave(state) },
                    modifier = Modifier.weight(1f),
                    enabled = state.title.isNotBlank()
                ) { Text(if (isEdit) "Save Changes" else "Create Task") }
            }
        }
    }
}

@Composable
fun PrioritySelector(
    selected: Priority,
    onSelect: (Priority) -> Unit,
    enabled: Boolean = true
) {
    Column {
        Text("Priority", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Priority.entries.forEach { p ->
                val isSelected = selected == p
                FilterChip(
                    selected = isSelected,
                    onClick = { if (enabled) onSelect(p) },
                    label = { Text(p.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    enabled = enabled
                )
            }
        }
    }
}

@Composable
fun TagsInput(
    tags: List<String>,
    availableTags: List<String>,
    tagInput: String,
    onTagInputChange: (String) -> Unit,
    onAddTag: (String) -> Unit,
    onRemoveTag: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val normalizedInput = tagInput.trim()
    val normalizedSelectedTags = remember(tags) {
        tags.map { it.trim().lowercase() }.toSet()
    }
    val filteredTags = remember(availableTags, tagInput, normalizedSelectedTags) {
        availableTags
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .filter { it.lowercase() != "project" }
            .distinctBy { it.lowercase() }
            .filter { it.lowercase() !in normalizedSelectedTags }
            .filter { normalizedInput.isBlank() || it.contains(normalizedInput, ignoreCase = true) }
            .take(8)
            .toList()
    }
    val hasExistingMatch = remember(availableTags, normalizedInput) {
        availableTags.any { it.trim().equals(normalizedInput, ignoreCase = true) }
    }
    val canCreateTag = normalizedInput.isNotBlank() &&
        normalizedInput.lowercase() != "project" &&
        normalizedInput.lowercase() !in normalizedSelectedTags &&
        !hasExistingMatch
    val showNoTagsYet = availableTags.none { it.isNotBlank() && it.trim().lowercase() != "project" }
    val showNoMatches = !showNoTagsYet && filteredTags.isEmpty() && !canCreateTag
    val showDropdown = expanded && (canCreateTag || filteredTags.isNotEmpty() || showNoTagsYet || showNoMatches)

    Column {
        Box {
            OutlinedTextField(
                value = tagInput,
                onValueChange = {
                    onTagInputChange(it)
                    expanded = true
                },
                label = { Text("Add tag") },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) expanded = true
                    },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (canCreateTag) {
                            onAddTag(normalizedInput)
                        }
                        expanded = false
                    }
                ),
                trailingIcon = {
                    IconButton(onClick = { expanded = !expanded }) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                            contentDescription = if (expanded) "Hide tag options" else "Show tag options"
                        )
                    }
                }
            )

            DropdownMenu(
                expanded = showDropdown,
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = false)
            ) {
                if (canCreateTag) {
                    DropdownMenuItem(
                        text = { Text("Create tag \"$normalizedInput\"") },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                        onClick = {
                            onAddTag(normalizedInput)
                            expanded = false
                        }
                    )
                }

                filteredTags.forEach { tag ->
                    DropdownMenuItem(
                        text = { Text(tag) },
                        onClick = {
                            onAddTag(tag)
                            expanded = false
                        }
                    )
                }

                if (showNoTagsYet) {
                    DropdownMenuItem(
                        text = { Text("No tags yet") },
                        onClick = {},
                        enabled = false
                    )
                } else if (showNoMatches) {
                    DropdownMenuItem(
                        text = { Text("No matching tags") },
                        onClick = {},
                        enabled = false
                    )
                }
            }
        }

        // Selected tags
        if (tags.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tags.forEach { tag ->
                    InputChip(
                        selected = false,
                        onClick = {},
                        label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                        trailingIcon = if (tag.lowercase() != "project") {
                            {
                                IconButton(
                                    onClick = { onRemoveTag(tag) },
                                    modifier = Modifier.size(16.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove $tag",
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        } else null
                    )
                }
            }
        }
    }
}

@Composable
fun RecurrenceSelector(
    recurrenceType: RecurrenceType,
    interval: String,
    unit: RecurrenceUnit,
    daysOfWeek: List<DayOfWeek>,
    onTypeChange: (RecurrenceType) -> Unit,
    onIntervalChange: (String) -> Unit,
    onUnitChange: (RecurrenceUnit) -> Unit,
    onDaysOfWeekChange: (List<DayOfWeek>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Type selection
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RecurrenceType.entries.forEach { type ->
                FilterChip(
                    selected = recurrenceType == type,
                    onClick = { onTypeChange(type) },
                    label = {
                        Text(
                            type.name.lowercase().replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }
        }

        // Weekly days selector
        AnimatedVisibility(visible = recurrenceType == RecurrenceType.WEEKLY ||
                (recurrenceType == RecurrenceType.CUSTOM && unit == RecurrenceUnit.WEEK)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = { onDaysOfWeekChange(DayOfWeek.WEEKDAYS) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) { Text("Weekdays", style = MaterialTheme.typography.labelSmall) }
                    TextButton(
                        onClick = { onDaysOfWeekChange(DayOfWeek.WEEKENDS) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) { Text("Weekends", style = MaterialTheme.typography.labelSmall) }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DayOfWeek.entries.forEach { day ->
                        val isSelected = day in daysOfWeek
                        Surface(
                            onClick = {
                                onDaysOfWeekChange(
                                    if (day in daysOfWeek) daysOfWeek - day else daysOfWeek + day
                                )
                            },
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (isSelected) null
                                     else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                Text(
                                    text = day.shortName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSecondary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Custom interval
        AnimatedVisibility(visible = recurrenceType == RecurrenceType.CUSTOM) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Every", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = interval,
                    onValueChange = { onIntervalChange(it.filter { c -> c.isDigit() }.take(3)) },
                    modifier = Modifier.width(72.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    RecurrenceUnit.entries.forEach { u ->
                        FilterChip(
                            selected = unit == u,
                            onClick = { onUnitChange(u) },
                            label = {
                                Text(
                                    when (u) {
                                        RecurrenceUnit.DAY -> "day(s)"
                                        RecurrenceUnit.WEEK -> "week(s)"
                                        RecurrenceUnit.MONTH -> "month(s)"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

package com.smartplan.app.presentation.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smartplan.app.domain.model.*
import com.smartplan.app.presentation.theme.*

@Composable
fun TaskCard(
    task: Task,
    onToggleComplete: (Task) -> Unit,
    onEdit: (Task) -> Unit,
    onDelete: (Task) -> Unit,
    modifier: Modifier = Modifier,
    showProjectTag: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (task.completed) 0.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Checkbox
                Checkbox(
                    checked = task.completed,
                    onCheckedChange = { onToggleComplete(task) },
                    modifier = Modifier
                        .size(24.dp)
                        .padding(top = 2.dp),
                    colors = CheckboxDefaults.colors(
                        checkedColor = when (task.priority) {
                            Priority.HIGH -> PriorityHigh
                            Priority.MEDIUM -> PriorityMedium
                            Priority.LOW -> PriorityLow
                            Priority.NONE -> MaterialTheme.colorScheme.primary
                        }
                    )
                )

                Spacer(Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    // Title row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                            color = if (task.completed)
                                MaterialTheme.colorScheme.onSurfaceVariant
                            else
                                MaterialTheme.colorScheme.onSurface,
                            maxLines = if (expanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        PriorityBadge(task.priority)
                    }

                    Spacer(Modifier.height(4.dp))

                    // Meta row: due date, time allocated, recurrence indicator
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (task.hasDueDate) {
                            TaskMetaChip(
                                icon = Icons.Outlined.CalendarToday,
                                label = formatDueDate(task.due)
                            )
                        }
                        if (task.timeAllocated != null) {
                            TaskMetaChip(
                                icon = Icons.Outlined.Schedule,
                                label = formatMinutes(task.timeAllocated)
                            )
                        }
                        if (task.isHabit) {
                            TaskMetaChip(
                                icon = Icons.Outlined.Repeat,
                                label = task.recurrence.type.name.lowercase()
                                    .replaceFirstChar { it.uppercase() }
                            )
                        }
                        if (task.hasObjective) {
                            TaskMetaChip(
                                icon = Icons.Outlined.TrackChanges,
                                label = "${task.objective.amount} ${task.objective.unit}"
                            )
                        }
                    }

                    // Tags
                    if (task.tags.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val displayTags = if (showProjectTag) task.tags
                            else task.tags.filter { it != "Project" }
                            displayTags.take(4).forEach { tag ->
                                TagChip(tag)
                            }
                            if (displayTags.size > 4) {
                                TagChip("+${displayTags.size - 4}")
                            }
                        }
                    }
                }
            }

            // Expanded actions
            AnimatedVisibility(visible = expanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { onEdit(task) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Edit", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(
                        onClick = { onDelete(task) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskMetaChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(12.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatDueDate(due: TaskDue): String {
    val date = due.date.takeIf { it.isNotBlank() } ?: return ""
    val time = due.time.takeIf { it.isNotBlank() }
    return if (time != null) "$date $time" else date
}

private fun formatMinutes(minutes: Int): String {
    return if (minutes < 60) "${minutes}m"
    else {
        val h = minutes / 60
        val m = minutes % 60
        if (m == 0) "${h}h" else "${h}h ${m}m"
    }
}

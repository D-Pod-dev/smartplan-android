package com.smartplan.app.presentation.focus

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartplan.app.domain.model.FocusSettings
import com.smartplan.app.domain.model.Task
import com.smartplan.app.service.TimerPhase
import com.smartplan.app.service.TimerState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusScreen(
    viewModel: FocusViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showSettingsSheet by remember { mutableStateOf(false) }

    val sessionActive = state.timerState.state != TimerState.IDLE

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Focus") },
                actions = {
                    IconButton(onClick = { showSettingsSheet = true }) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Focus settings")
                    }
                }
            )
        }
    ) { padding ->
        if (sessionActive) {
            ActiveSessionContent(
                state = state,
                onPauseResume = viewModel::pauseOrResume,
                onSkip = viewModel::skipPhase,
                onStop = viewModel::stopSession,
                modifier = Modifier.padding(padding)
            )
        } else {
            QueueSetupContent(
                state = state,
                onAddToQueue = viewModel::addToQueue,
                onRemoveFromQueue = viewModel::removeFromQueue,
                onClearQueue = viewModel::clearQueue,
                onStart = viewModel::startSession,
                modifier = Modifier.padding(padding)
            )
        }
    }

    if (showSettingsSheet) {
        FocusSettingsSheet(
            settings = state.focusSettings,
            onSave = { settings ->
                viewModel.saveSettings(settings)
                showSettingsSheet = false
            },
            onDismiss = { showSettingsSheet = false }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Active session
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ActiveSessionContent(
    state: FocusScreenState,
    onPauseResume: () -> Unit,
    onSkip: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timer = state.timerState
    val phaseColor = if (timer.phase == TimerPhase.WORK)
        MaterialTheme.colorScheme.primary
    else
        MaterialTheme.colorScheme.tertiary

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(32.dp))

        // Phase label
        Text(
            text = if (timer.phase == TimerPhase.WORK) "Focus Time" else "Break Time",
            style = MaterialTheme.typography.titleMedium,
            color = phaseColor
        )

        Spacer(Modifier.height(8.dp))

        // Task title
        if (timer.currentTaskTitle.isNotBlank()) {
            Text(
                text = timer.currentTaskTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(Modifier.height(40.dp))

        // Circular progress + timer
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { timer.progress },
                modifier = Modifier.size(220.dp),
                strokeWidth = 10.dp,
                color = phaseColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val mins = timer.secondsRemaining / 60
                val secs = timer.secondsRemaining % 60
                Text(
                    text = "%02d:%02d".format(mins, secs),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (timer.state == TimerState.PAUSED) {
                    Text(
                        text = "Paused",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(40.dp))

        // Session counter
        Text(
            text = "Session ${timer.sessionCount + 1}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(32.dp))

        // Controls
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Stop button
            OutlinedIconButton(
                onClick = onStop,
                modifier = Modifier.size(52.dp)
            ) {
                Icon(Icons.Filled.Stop, contentDescription = "Stop session")
            }

            // Play/Pause (big)
            FilledIconButton(
                onClick = onPauseResume,
                modifier = Modifier.size(72.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = phaseColor)
            ) {
                Icon(
                    imageVector = if (timer.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (timer.isRunning) "Pause" else "Resume",
                    modifier = Modifier.size(36.dp)
                )
            }

            // Skip button
            OutlinedIconButton(
                onClick = onSkip,
                modifier = Modifier.size(52.dp)
            ) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Skip phase")
            }
        }

        // Queue remaining
        if (timer.queueTaskIds.isNotEmpty()) {
            Spacer(Modifier.height(32.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Up next (${timer.queueTaskIds.size} more)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Queue setup
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun QueueSetupContent(
    state: FocusScreenState,
    onAddToQueue: (Task) -> Unit,
    onRemoveFromQueue: (Task) -> Unit,
    onClearQueue: () -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = state.focusSettings
    val queuedIds = state.queuedTasks.map { it.id }.toSet()
    val available = state.todayTasks.filter { !queuedIds.contains(it.id) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Settings summary
        item {
            SessionConfigCard(settings = settings)
            Spacer(Modifier.height(8.dp))
        }

        // Queue
        if (state.queuedTasks.isNotEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Queue (${state.queuedTasks.size})", style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = onClearQueue) { Text("Clear") }
                }
            }
            itemsIndexed(state.queuedTasks) { _, task ->
                QueueTaskRow(
                    task = task,
                    inQueue = true,
                    onToggle = { onRemoveFromQueue(task) }
                )
            }
            item { Spacer(Modifier.height(4.dp)) }
        }

        // Start button
        item {
            Button(
                onClick = onStart,
                enabled = state.queuedTasks.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Start Focus Session")
            }
            Spacer(Modifier.height(12.dp))
        }

        // Available today tasks
        if (available.isNotEmpty()) {
            item {
                Text(
                    "Today's Tasks",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            itemsIndexed(available) { _, task ->
                QueueTaskRow(
                    task = task,
                    inQueue = false,
                    onToggle = { onAddToQueue(task) }
                )
            }
        } else if (state.queuedTasks.isEmpty() && !state.isLoading) {
            item {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "No tasks for today",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Add tasks to your Today list first",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionConfigCard(settings: FocusSettings) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ConfigChip(
                icon = Icons.Outlined.Timer,
                label = "${settings.workDurationMinutes}m work"
            )
            if (settings.enableBreaks) {
                ConfigChip(
                    icon = Icons.Outlined.Coffee,
                    label = "${settings.breakDurationMinutes}m break"
                )
            } else {
                ConfigChip(icon = Icons.Outlined.Cancel, label = "No breaks")
            }
        }
    }
}

@Composable
private fun ConfigChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun QueueTaskRow(task: Task, inQueue: Boolean, onToggle: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (inQueue)
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            else
                MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (task.timeAllocated != null) {
                    Text(
                        "${task.timeAllocated} min",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (inQueue) Icons.Filled.Remove else Icons.Filled.Add,
                    contentDescription = if (inQueue) "Remove from queue" else "Add to queue",
                    tint = if (inQueue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Settings bottom sheet
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FocusSettingsSheet(
    settings: FocusSettings,
    onSave: (FocusSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var workDuration by remember { mutableIntStateOf(settings.workDurationMinutes) }
    var breakDuration by remember { mutableIntStateOf(settings.breakDurationMinutes) }
    var enableBreaks by remember { mutableStateOf(settings.enableBreaks) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
            Text("Focus Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(24.dp))

            // Work duration
            Text("Work duration: ${workDuration}m", style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = workDuration.toFloat(),
                onValueChange = { workDuration = it.toInt() },
                valueRange = 5f..90f,
                steps = 16
            )
            Spacer(Modifier.height(16.dp))

            // Enable breaks toggle
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Enable breaks", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = enableBreaks,
                    onCheckedChange = { enableBreaks = it },
                    colors = SwitchDefaults.colors(
                        uncheckedThumbColor = MaterialTheme.colorScheme.surface,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }

            if (enableBreaks) {
                Spacer(Modifier.height(16.dp))
                Text("Break duration: ${breakDuration}m", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = breakDuration.toFloat(),
                    onValueChange = { breakDuration = it.toInt() },
                    valueRange = 1f..30f,
                    steps = 28
                )
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    onSave(FocusSettings(workDuration, breakDuration, enableBreaks))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

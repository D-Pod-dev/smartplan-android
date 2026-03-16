package com.smartplan.app.presentation.focus

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartplan.app.data.local.datastore.SmartPlanDataStore
import com.smartplan.app.domain.model.FocusSettings
import com.smartplan.app.domain.model.Task
import com.smartplan.app.domain.repository.TaskRepository
import com.smartplan.app.service.FocusTimerService
import com.smartplan.app.service.FocusTimerUiState
import com.smartplan.app.service.TimerState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FocusScreenState(
    val timerState: FocusTimerUiState = FocusTimerUiState(),
    val focusSettings: FocusSettings = FocusSettings(),
    val todayTasks: List<Task> = emptyList(),       // Candidate tasks for focus queue
    val queuedTasks: List<Task> = emptyList(),      // Currently queued tasks (not yet started)
    val isLoading: Boolean = true,
    val today: String = ""
)

@HiltViewModel
class FocusViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val taskRepository: TaskRepository,
    private val dataStore: SmartPlanDataStore
) : ViewModel() {

    private val _state = MutableStateFlow(FocusScreenState())
    val state: StateFlow<FocusScreenState> = _state.asStateFlow()

    // Queued task IDs built in the UI before starting the session
    private val _queueIds = MutableStateFlow<List<Long>>(emptyList())

    init {
        // Mirror global timer state into our screen state
        viewModelScope.launch {
            FocusTimerService.timerState.collect { timerUiState ->
                _state.update { it.copy(timerState = timerUiState) }
            }
        }

        // Load focus settings
        viewModelScope.launch {
            dataStore.focusSettings.collect { settings ->
                _state.update { it.copy(focusSettings = settings) }
            }
        }

        // Load today's tasks for the queue picker
        viewModelScope.launch {
            combine(
                taskRepository.getAllTasks(),
                _queueIds
            ) { tasks, queueIds ->
                val incomplete = tasks.filter { !it.completed && it.inToday }
                val queued = queueIds.mapNotNull { id -> incomplete.find { it.id == id } }
                Pair(incomplete, queued)
            }.collect { (candidates, queued) ->
                _state.update {
                    it.copy(todayTasks = candidates, queuedTasks = queued, isLoading = false)
                }
            }
        }
    }

    // ───────────────────────────── Queue management ─────────────────────────────

    fun addToQueue(task: Task) {
        if (!_queueIds.value.contains(task.id)) {
            _queueIds.update { it + task.id }
        }
    }

    fun removeFromQueue(task: Task) {
        _queueIds.update { it - task.id }
    }

    fun moveQueueItem(from: Int, to: Int) {
        val list = _queueIds.value.toMutableList()
        if (from in list.indices && to in list.indices) {
            val item = list.removeAt(from)
            list.add(to, item)
            _queueIds.value = list
        }
    }

    fun clearQueue() {
        _queueIds.value = emptyList()
    }

    // ───────────────────────────── Session control ─────────────────────────────

    fun startSession() {
        val queueIds = _queueIds.value
        if (queueIds.isEmpty()) return

        val firstId = queueIds.first()
        val remaining = queueIds.drop(1)
        val firstTask = _state.value.todayTasks.find { it.id == firstId }
        val settings = _state.value.focusSettings

        val intent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_START
            putExtra(FocusTimerService.EXTRA_TASK_ID, firstId)
            putExtra(FocusTimerService.EXTRA_TASK_TITLE, firstTask?.title ?: "")
            putExtra(FocusTimerService.EXTRA_QUEUE_IDS, remaining.toLongArray())
            putExtra(FocusTimerService.EXTRA_WORK_DURATION, settings.workDurationMinutes)
            putExtra(FocusTimerService.EXTRA_BREAK_DURATION, settings.breakDurationMinutes)
            putExtra(FocusTimerService.EXTRA_ENABLE_BREAKS, settings.enableBreaks)
        }
        context.startForegroundService(intent)
    }

    fun pauseOrResume() {
        val current = _state.value.timerState
        val action = if (current.isRunning) FocusTimerService.ACTION_PAUSE
                     else FocusTimerService.ACTION_RESUME
        sendAction(action)
    }

    fun skipPhase() {
        sendAction(FocusTimerService.ACTION_SKIP)
    }

    fun stopSession() {
        sendAction(FocusTimerService.ACTION_STOP)
        clearQueue()
    }

    private fun sendAction(action: String) {
        val intent = Intent(context, FocusTimerService::class.java).apply {
            this.action = action
        }
        context.startService(intent)
    }

    // ───────────────────────────── Settings ─────────────────────────────

    fun saveSettings(settings: FocusSettings) {
        viewModelScope.launch {
            dataStore.saveFocusSettings(settings)
        }
    }
}

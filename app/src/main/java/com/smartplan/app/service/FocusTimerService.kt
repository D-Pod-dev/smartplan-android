package com.smartplan.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Binder
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.smartplan.app.MainActivity
import com.smartplan.app.R
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class TimerPhase { WORK, BREAK }

enum class TimerState { IDLE, RUNNING, PAUSED, FINISHED }

data class FocusTimerUiState(
    val phase: TimerPhase = TimerPhase.WORK,
    val state: TimerState = TimerState.IDLE,
    val secondsRemaining: Int = 0,
    val totalSeconds: Int = 0,
    val currentTaskId: Long? = null,
    val currentTaskTitle: String = "",
    val queueTaskIds: List<Long> = emptyList(),
    val sessionCount: Int = 0,          // Number of work sessions completed
    val workDurationMinutes: Int = 25,
    val breakDurationMinutes: Int = 5,
    val enableBreaks: Boolean = true
) {
    val progress: Float get() = if (totalSeconds > 0) 1f - secondsRemaining.toFloat() / totalSeconds else 0f
    val isRunning: Boolean get() = state == TimerState.RUNNING
    val isPaused: Boolean get() = state == TimerState.PAUSED
    val isIdle: Boolean get() = state == TimerState.IDLE
}

class FocusTimerService : Service() {

    companion object {
        const val CHANNEL_ID = "focus_timer_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.smartplan.app.focus.START"
        const val ACTION_PAUSE = "com.smartplan.app.focus.PAUSE"
        const val ACTION_RESUME = "com.smartplan.app.focus.RESUME"
        const val ACTION_SKIP = "com.smartplan.app.focus.SKIP"
        const val ACTION_STOP = "com.smartplan.app.focus.STOP"

        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_TASK_TITLE = "task_title"
        const val EXTRA_QUEUE_IDS = "queue_ids"
        const val EXTRA_WORK_DURATION = "work_duration"
        const val EXTRA_BREAK_DURATION = "break_duration"
        const val EXTRA_ENABLE_BREAKS = "enable_breaks"

        // Shared observable state — survives config changes
        private val _timerState = MutableStateFlow(FocusTimerUiState())
        val timerState: StateFlow<FocusTimerUiState> = _timerState.asStateFlow()
    }

    inner class LocalBinder : Binder() {
        fun getService(): FocusTimerService = this@FocusTimerService
    }

    private val binder = LocalBinder()
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var timerJob: Job? = null

    // ───────────────────────────── Lifecycle ─────────────────────────────

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L).takeIf { it >= 0 }
                val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE) ?: ""
                val queueIds = intent.getLongArrayExtra(EXTRA_QUEUE_IDS)?.toList() ?: emptyList()
                val workMin = intent.getIntExtra(EXTRA_WORK_DURATION, 25)
                val breakMin = intent.getIntExtra(EXTRA_BREAK_DURATION, 5)
                val enableBreaks = intent.getBooleanExtra(EXTRA_ENABLE_BREAKS, true)
                startSession(taskId, taskTitle, queueIds, workMin, breakMin, enableBreaks)
            }
            ACTION_PAUSE -> pauseTimer()
            ACTION_RESUME -> resumeTimer()
            ACTION_SKIP -> skipPhase()
            ACTION_STOP -> stopSession()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    // ───────────────────────────── Timer Logic ─────────────────────────────

    private fun startSession(
        taskId: Long?,
        taskTitle: String,
        queueIds: List<Long>,
        workMin: Int,
        breakMin: Int,
        enableBreaks: Boolean
    ) {
        val workSecs = workMin * 60
        _timerState.update {
            FocusTimerUiState(
                phase = TimerPhase.WORK,
                state = TimerState.RUNNING,
                secondsRemaining = workSecs,
                totalSeconds = workSecs,
                currentTaskId = taskId,
                currentTaskTitle = taskTitle,
                queueTaskIds = queueIds,
                workDurationMinutes = workMin,
                breakDurationMinutes = breakMin,
                enableBreaks = enableBreaks
            )
        }
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        launchTick()
    }

    private fun pauseTimer() {
        timerJob?.cancel()
        _timerState.update { it.copy(state = TimerState.PAUSED) }
        updateNotification()
    }

    private fun resumeTimer() {
        _timerState.update { it.copy(state = TimerState.RUNNING) }
        updateNotification()
        launchTick()
    }

    private fun skipPhase() {
        timerJob?.cancel()
        advanceToNextPhase()
    }

    fun stopSession() {
        timerJob?.cancel()
        _timerState.update { FocusTimerUiState() }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun launchTick() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (_timerState.value.secondsRemaining > 0 && _timerState.value.isRunning) {
                delay(1_000L)
                val current = _timerState.value
                if (!current.isRunning) break
                val newSeconds = current.secondsRemaining - 1
                if (newSeconds <= 0) {
                    _timerState.update { it.copy(secondsRemaining = 0, state = TimerState.FINISHED) }
                    withContext(Dispatchers.Main) { updateNotification() }
                    advanceToNextPhase()
                    break
                } else {
                    _timerState.update { it.copy(secondsRemaining = newSeconds) }
                    if (newSeconds % 10 == 0) withContext(Dispatchers.Main) { updateNotification() }
                }
            }
        }
    }

    private fun advanceToNextPhase() {
        val current = _timerState.value
        when (current.phase) {
            TimerPhase.WORK -> {
                val newCount = current.sessionCount + 1
                if (current.enableBreaks) {
                    val breakSecs = current.breakDurationMinutes * 60
                    _timerState.update {
                        it.copy(
                            phase = TimerPhase.BREAK,
                            state = TimerState.RUNNING,
                            secondsRemaining = breakSecs,
                            totalSeconds = breakSecs,
                            sessionCount = newCount
                        )
                    }
                    updateNotification()
                    launchTick()
                } else {
                    // No breaks — go directly to next task or stop
                    advanceToNextTask(newCount)
                }
            }
            TimerPhase.BREAK -> {
                // Break ended — advance to next task in queue or stop
                advanceToNextTask(current.sessionCount)
            }
        }
    }

    private fun advanceToNextTask(sessionCount: Int) {
        val current = _timerState.value
        val queue = current.queueTaskIds
        if (queue.isEmpty()) {
            // No more tasks — stop
            _timerState.update { it.copy(state = TimerState.IDLE, sessionCount = sessionCount) }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        val nextId = queue.first()
        val remaining = queue.drop(1)
        val workSecs = current.workDurationMinutes * 60
        _timerState.update {
            it.copy(
                phase = TimerPhase.WORK,
                state = TimerState.RUNNING,
                secondsRemaining = workSecs,
                totalSeconds = workSecs,
                currentTaskId = nextId,
                currentTaskTitle = "",   // Caller should resolve title via ID
                queueTaskIds = remaining,
                sessionCount = sessionCount
            )
        }
        updateNotification()
        launchTick()
    }

    // ───────────────────────────── Notification ─────────────────────────────

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Focus Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "SmartPlan focus session timer"
            setShowBadge(false)
        }
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val state = _timerState.value
        val mins = state.secondsRemaining / 60
        val secs = state.secondsRemaining % 60
        val timeStr = "%02d:%02d".format(mins, secs)
        val phaseLabel = if (state.phase == TimerPhase.WORK) "Focus" else "Break"
        val statusLabel = when (state.state) {
            TimerState.PAUSED -> "Paused"
            TimerState.FINISHED -> "Done"
            else -> timeStr
        }

        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseResumeIntent = if (state.isRunning) {
            pendingAction(ACTION_PAUSE, 1)
        } else {
            pendingAction(ACTION_RESUME, 2)
        }
        val pauseResumeLabel = if (state.isRunning) "Pause" else "Resume"

        val stopIntent = pendingAction(ACTION_STOP, 3)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$phaseLabel — ${state.currentTaskTitle.ifBlank { "SmartPlan" }}")
            .setContentText(statusLabel)
            .setContentIntent(openIntent)
            .addAction(0, pauseResumeLabel, pauseResumeIntent)
            .addAction(0, "Stop", stopIntent)
            .setOngoing(state.isRunning || state.isPaused)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    private fun updateNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun pendingAction(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            this, requestCode,
            Intent(this, FocusTimerService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}

package com.smartplan.app.notification

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.smartplan.app.MainActivity
import com.smartplan.app.R
import com.smartplan.app.domain.model.Task
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class NotificationScheduler(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "smartplan_reminders"
        const val CHANNEL_NAME = "Task Reminders"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_TASK_TITLE = "task_title"

        fun createNotificationChannel(context: Context) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reminders for tasks with due times"
                enableVibration(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /**
     * Schedule an exact alarm for a task that has both a due date and due time.
     * Does nothing if the task has no due time, or if the due datetime is in the past.
     */
    fun scheduleTaskReminder(task: Task) {
        if (!task.hasDueDate || !task.hasDueTime) return

        val triggerMillis = parseTriggerMillis(task.due.date, task.due.time) ?: return
        if (triggerMillis <= System.currentTimeMillis()) return

        val intent = buildReceiverIntent(task.id, task.title)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            task.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent
            )
        } catch (_: SecurityException) {
            // SCHEDULE_EXACT_ALARM not granted — silently skip
        }
    }

    /**
     * Cancel a previously scheduled reminder for the given task id.
     */
    fun cancelTaskReminder(taskId: Long) {
        val intent = buildReceiverIntent(taskId, "")
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    /**
     * Re-schedule reminders for a list of tasks (e.g. on boot completed).
     */
    fun rescheduleAll(tasks: List<Task>) {
        tasks.filter { !it.completed }.forEach { scheduleTaskReminder(it) }
    }

    private fun buildReceiverIntent(taskId: Long, taskTitle: String): Intent =
        Intent(context, TaskReminderReceiver::class.java).apply {
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_TASK_TITLE, taskTitle)
        }

    private fun parseTriggerMillis(date: String, time: String): Long? {
        return runCatching {
            val localDate = LocalDate.parse(date)
            val parts = time.split(":")
            val localTime = LocalTime.of(parts[0].toInt(), parts[1].toInt())
            LocalDateTime.of(localDate, localTime)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// BroadcastReceiver — fires the notification when the alarm goes off
// ─────────────────────────────────────────────────────────────────────────────

class TaskReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(NotificationScheduler.EXTRA_TASK_ID, -1L)
        val taskTitle = intent.getStringExtra(NotificationScheduler.EXTRA_TASK_TITLE) ?: "Task due"

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val tapPending = PendingIntent.getActivity(
            context, taskId.toInt(), tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NotificationScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Task due now")
            .setContentText(taskTitle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(tapPending)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(taskId.toInt(), notification)
    }
}

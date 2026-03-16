package com.smartplan.app.domain.usecase.task

import com.smartplan.app.domain.model.*
import com.smartplan.app.domain.repository.TaskRepository
import com.smartplan.app.domain.usecase.DateProvider
import javax.inject.Inject

class CreateTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val dateProvider: DateProvider
) {
    suspend operator fun invoke(task: Task): Long {
        val today = dateProvider.today()
        val normalized = normalizeNewTask(task, today)
        return taskRepository.insertTask(normalized)
    }

    private fun normalizeNewTask(task: Task, today: String): Task {
        val dueDate = task.due.date

        // Auto-add to today if due date is today, yesterday (overdue), or tomorrow
        val autoInToday = if (dueDate.isNotBlank()) {
            dueDate <= today || dueDate == getDateOffset(today, 1)
        } else false

        // If habit first occurrence would be in the past, clamp to today
        val correctedDue = if (task.isHabit && dueDate.isNotBlank() && dueDate < today) {
            task.due.copy(date = today)
        } else {
            task.due
        }

        return task.copy(
            title = task.title.ifBlank { "Untitled task" },
            due = correctedDue,
            inToday = task.inToday || autoInToday,
            id = 0L  // Let Room auto-generate
        )
    }

    private fun getDateOffset(date: String, days: Int): String {
        return try {
            java.time.LocalDate.parse(date)
                .plusDays(days.toLong())
                .format(DateProvider.DATE_FORMAT)
        } catch (e: Exception) { "" }
    }
}

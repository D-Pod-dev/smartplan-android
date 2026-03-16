package com.smartplan.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class TaskDue(
    val date: String = "",   // YYYY-MM-DD or ""
    val time: String = ""    // HH:MM or ""
)

@Serializable
data class Objective(
    val amount: String = "",   // numeric string, e.g. "3"
    val unit: String = "",     // e.g. "paragraphs", "pages", "minutes"
    val notes: String = ""     // e.g. "finish body paragraphs"
) {
    val amountDouble: Double? get() = amount.toDoubleOrNull()
    val isEmpty: Boolean get() = amount.isBlank() && unit.isBlank()
}

@Serializable
data class Recurrence(
    val type: RecurrenceType = RecurrenceType.NONE,
    val interval: Int? = null,            // Custom interval
    val unit: RecurrenceUnit? = null,     // Custom unit
    val daysOfWeek: List<DayOfWeek> = emptyList()  // Weekly / Custom-week
)

@Serializable
data class Task(
    val id: Long = 0L,
    val title: String = "",
    val due: TaskDue = TaskDue(),
    val priority: Priority = Priority.NONE,
    val tags: List<String> = emptyList(),
    val completed: Boolean = false,
    val completedDate: String? = null,   // YYYY-MM-DD
    val timeAllocated: Int? = null,      // minutes
    val objective: Objective = Objective(),
    val projectId: Long? = null,
    val recurrence: Recurrence = Recurrence(),
    val inToday: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val isHabit: Boolean get() = recurrence.type != RecurrenceType.NONE
    val isProjectTask: Boolean get() = projectId != null
    val hasObjective: Boolean get() = !objective.isEmpty
    val hasDueDate: Boolean get() = due.date.isNotBlank()
    val hasDueTime: Boolean get() = due.time.isNotBlank()
}

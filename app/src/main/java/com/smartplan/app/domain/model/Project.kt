package com.smartplan.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Project(
    val id: Long = 0L,
    val title: String = "",
    val dueDate: String = "",   // YYYY-MM-DD or ""
    val priority: Priority = Priority.NONE,
    val tags: List<String> = emptyList(),
    val objective: Objective = Objective(),
    val progress: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis()
) {
    val hasDueDate: Boolean get() = dueDate.isNotBlank()
    val hasObjective: Boolean get() = !objective.isEmpty
    val remainingWork: Double
        get() = maxOf(0.0, (objective.amountDouble ?: 0.0) - progress)
}

package com.smartplan.app.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String = "",
    // Due
    val dueDate: String = "",     // YYYY-MM-DD or ""
    val dueTime: String = "",     // HH:MM or ""
    // Priority
    val priority: String = "NONE",   // HIGH, MEDIUM, LOW, NONE
    // Tags stored as JSON array string
    val tagsJson: String = "[]",
    // Completion
    val completed: Boolean = false,
    val completedDate: String? = null,   // YYYY-MM-DD
    // Time allocation in minutes
    val timeAllocated: Int? = null,
    // Objective
    val objectiveAmount: String = "",
    val objectiveUnit: String = "",
    val objectiveNotes: String = "",
    // Project link
    val projectId: Long? = null,
    // Recurrence
    val recurrenceType: String = "NONE",  // NONE, DAILY, WEEKLY, MONTHLY, CUSTOM
    val recurrenceInterval: Int? = null,
    val recurrenceUnit: String? = null,   // DAY, WEEK, MONTH
    val recurrenceDaysOfWeekJson: String = "[]",  // JSON array of DayOfWeek names
    // Today flag
    val inToday: Boolean = false,
    // Metadata
    val createdAt: Long = System.currentTimeMillis()
)

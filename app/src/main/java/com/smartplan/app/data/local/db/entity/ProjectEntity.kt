package com.smartplan.app.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String = "",
    val dueDate: String = "",     // YYYY-MM-DD or ""
    val priority: String = "NONE",
    val tagsJson: String = "[]",
    // Objective
    val objectiveAmount: String = "",
    val objectiveUnit: String = "",
    val objectiveNotes: String = "",
    // Progress
    val progress: Double = 0.0,
    // Metadata
    val createdAt: Long = System.currentTimeMillis()
)

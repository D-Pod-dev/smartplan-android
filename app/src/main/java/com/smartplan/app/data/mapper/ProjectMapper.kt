package com.smartplan.app.data.mapper

import com.smartplan.app.data.local.db.entity.ProjectEntity
import com.smartplan.app.domain.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val projectJson = Json { ignoreUnknownKeys = true }

fun ProjectEntity.toDomain(): Project = Project(
    id = id,
    title = title,
    dueDate = dueDate,
    priority = Priority.fromString(priority),
    tags = runCatching { projectJson.decodeFromString<List<String>>(tagsJson) }.getOrDefault(emptyList()),
    objective = Objective(
        amount = objectiveAmount,
        unit = objectiveUnit,
        notes = objectiveNotes
    ),
    progress = progress,
    createdAt = createdAt
)

fun Project.toEntity(): ProjectEntity = ProjectEntity(
    id = id,
    title = title,
    dueDate = dueDate,
    priority = priority.name,
    tagsJson = projectJson.encodeToString(tags),
    objectiveAmount = objective.amount,
    objectiveUnit = objective.unit,
    objectiveNotes = objective.notes,
    progress = progress,
    createdAt = createdAt
)

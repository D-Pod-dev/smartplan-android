package com.smartplan.app.data.mapper

import com.smartplan.app.data.local.db.entity.TaskEntity
import com.smartplan.app.domain.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }

fun TaskEntity.toDomain(): Task = Task(
    id = id,
    title = title,
    due = TaskDue(date = dueDate, time = dueTime),
    priority = Priority.fromString(priority),
    tags = runCatching { json.decodeFromString<List<String>>(tagsJson) }.getOrDefault(emptyList()),
    completed = completed,
    completedDate = completedDate,
    timeAllocated = timeAllocated,
    objective = Objective(
        amount = objectiveAmount,
        unit = objectiveUnit,
        notes = objectiveNotes
    ),
    projectId = projectId,
    recurrence = Recurrence(
        type = runCatching { RecurrenceType.valueOf(recurrenceType) }.getOrDefault(RecurrenceType.NONE),
        interval = recurrenceInterval,
        unit = recurrenceUnit?.let { runCatching { RecurrenceUnit.valueOf(it) }.getOrNull() },
        daysOfWeek = runCatching {
            json.decodeFromString<List<String>>(recurrenceDaysOfWeekJson)
                .mapNotNull { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }
        }.getOrDefault(emptyList())
    ),
    inToday = inToday,
    createdAt = createdAt
)

fun Task.toEntity(): TaskEntity = TaskEntity(
    id = id,
    title = title,
    dueDate = due.date,
    dueTime = due.time,
    priority = priority.name,
    tagsJson = json.encodeToString(tags),
    completed = completed,
    completedDate = completedDate,
    timeAllocated = timeAllocated,
    objectiveAmount = objective.amount,
    objectiveUnit = objective.unit,
    objectiveNotes = objective.notes,
    projectId = projectId,
    recurrenceType = recurrence.type.name,
    recurrenceInterval = recurrence.interval,
    recurrenceUnit = recurrence.unit?.name,
    recurrenceDaysOfWeekJson = json.encodeToString(recurrence.daysOfWeek.map { it.name }),
    inToday = inToday,
    createdAt = createdAt
)

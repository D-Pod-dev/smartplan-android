package com.smartplan.app.domain.usecase.project

import com.smartplan.app.domain.model.*
import com.smartplan.app.domain.repository.ProjectRepository
import com.smartplan.app.domain.repository.TaskRepository
import com.smartplan.app.domain.usecase.DateProvider
import javax.inject.Inject
import kotlin.math.ceil

/**
 * Creates a new project and immediately generates (or updates) the auto daily task.
 */
class CreateProjectUseCase @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val generateDailyTask: GenerateProjectDailyTaskUseCase
) {
    suspend operator fun invoke(project: Project): Long {
        val normalized = project.copy(
            title = project.title.ifBlank { "Untitled Project" },
            progress = project.progress.coerceAtLeast(0.0),
            id = 0L
        )
        val id = projectRepository.insertProject(normalized)
        generateDailyTask(normalized.copy(id = id))
        return id
    }
}

/**
 * Updates a project and regenerates the auto daily task.
 */
class UpdateProjectUseCase @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val generateDailyTask: GenerateProjectDailyTaskUseCase
) {
    suspend operator fun invoke(project: Project) {
        projectRepository.updateProject(project)
        generateDailyTask(project)
    }
}

/**
 * Deletes a project and all tasks associated with it.
 */
class DeleteProjectUseCase @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val taskRepository: TaskRepository
) {
    suspend operator fun invoke(projectId: Long) {
        taskRepository.deleteTasksByProjectId(projectId)
        projectRepository.deleteProject(projectId)
    }
}

/**
 * Generates (or updates) the auto daily work task for a project.
 *
 * Rules from spec:
 * - Title: "Work on '[Project Title]'"
 * - If unit is "minutes" or "mins": set timeAllocated to daily amount, no objective on task
 * - Otherwise: set objective.amount to daily amount, objective.unit to project's unit
 * - Inherits project's priority and tags + system "Project" tag
 * - If auto-task already exists for this project, update it rather than creating a duplicate
 */
class GenerateProjectDailyTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val dateProvider: DateProvider
) {
    companion object {
        const val PROJECT_TAG = "Project"
    }

    suspend operator fun invoke(project: Project) {
        if (!project.hasDueDate || !project.hasObjective) return

        val today = dateProvider.todayLocalDate()
        val dueDate = try {
            java.time.LocalDate.parse(project.dueDate)
        } catch (e: Exception) { return }

        val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(today, dueDate)
        if (daysLeft <= 0) return

        val remaining = project.remainingWork
        if (remaining <= 0) return

        val dailyAmount = ceil(remaining / daysLeft).toInt()

        val todayStr = dateProvider.today()
        val isMinutes = project.objective.unit.lowercase() in listOf("minutes", "mins", "minute", "min")

        val tags = (project.tags + PROJECT_TAG).distinct()

        val existingTask = taskRepository.getAutoTaskForProject(project.id)

        val baseTask = existingTask ?: Task(
            title = "Work on '${project.title}'",
            due = TaskDue(date = todayStr),
            priority = project.priority,
            tags = tags,
            projectId = project.id,
            recurrence = Recurrence(type = RecurrenceType.DAILY),
            inToday = true
        )

        val updatedTask = baseTask.copy(
            title = "Work on '${project.title}'",
            priority = project.priority,
            tags = tags,
            due = baseTask.due.copy(date = if (existingTask != null) baseTask.due.date else todayStr),
            inToday = true,
            timeAllocated = if (isMinutes) dailyAmount else baseTask.timeAllocated,
            objective = if (isMinutes) Objective()
            else Objective(
                amount = dailyAmount.toString(),
                unit = project.objective.unit,
                notes = project.objective.notes
            )
        )

        if (existingTask != null) {
            taskRepository.updateTask(updatedTask)
        } else {
            taskRepository.insertTask(updatedTask)
        }
    }
}

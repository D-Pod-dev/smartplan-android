package com.smartplan.app.domain.usecase.task

import com.smartplan.app.domain.model.*
import com.smartplan.app.domain.repository.ProjectRepository
import com.smartplan.app.domain.repository.TaskRepository
import com.smartplan.app.domain.usecase.DateProvider
import com.smartplan.app.domain.usecase.habit.CalculateNextOccurrenceUseCase
import javax.inject.Inject

data class CompleteTaskResult(
    val updatedTask: Task,
    val nextOccurrenceTask: Task? = null   // For habits — the spawned next task
)

class CompleteTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val projectRepository: ProjectRepository,
    private val calculateNextOccurrence: CalculateNextOccurrenceUseCase,
    private val dateProvider: DateProvider
) {
    /**
     * @param amountCompleted For tasks with objectives — the amount completed.
     *   Null means "fully complete". For tasks without objectives, this is ignored.
     */
    suspend operator fun invoke(
        task: Task,
        amountCompleted: Double? = null
    ): CompleteTaskResult {
        val today = dateProvider.today()
        val isFullComplete = amountCompleted == null || !task.hasObjective

        val completedTask = task.copy(
            completed = isFullComplete,
            completedDate = if (isFullComplete) today else task.completedDate
        )
        taskRepository.updateTask(completedTask)

        // Update linked project progress
        if (task.isProjectTask) {
            val project = projectRepository.getProjectById(task.projectId!!)
            if (project != null) {
                val amount = when {
                    amountCompleted != null -> amountCompleted
                    task.hasObjective -> task.objective.amountDouble ?: 0.0
                    task.timeAllocated != null -> task.timeAllocated.toDouble()
                    else -> 1.0
                }
                val newProgress = maxOf(0.0, project.progress + amount)
                projectRepository.updateProgress(project.id, newProgress)
            }
        }

        // Spawn next occurrence for habit tasks
        var nextTask: Task? = null
        if (task.isHabit && isFullComplete) {
            val nextDate = calculateNextOccurrence(task)
            if (nextDate != null) {
                val next = task.copy(
                    id = 0L,
                    completed = false,
                    completedDate = null,
                    due = task.due.copy(date = nextDate),
                    inToday = nextDate == today
                )
                val newId = taskRepository.insertTask(next)
                nextTask = next.copy(id = newId)
            }
        }

        return CompleteTaskResult(
            updatedTask = completedTask,
            nextOccurrenceTask = nextTask
        )
    }
}

class UncompleteTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val projectRepository: ProjectRepository
) {
    suspend operator fun invoke(task: Task) {
        val uncompletedTask = task.copy(
            completed = false,
            completedDate = null
        )
        taskRepository.updateTask(uncompletedTask)

        // Revert project progress
        if (task.isProjectTask && task.completed) {
            val project = projectRepository.getProjectById(task.projectId!!)
            if (project != null) {
                val amount = when {
                    task.hasObjective -> task.objective.amountDouble ?: 0.0
                    task.timeAllocated != null -> task.timeAllocated.toDouble()
                    else -> 1.0
                }
                val newProgress = maxOf(0.0, project.progress - amount)
                projectRepository.updateProgress(project.id, newProgress)
            }
        }
    }
}

package com.smartplan.app.domain.usecase.ai

import com.smartplan.app.domain.model.*
import com.smartplan.app.domain.repository.AiAction
import com.smartplan.app.domain.repository.TaskRepository
import com.smartplan.app.domain.usecase.DateProvider
import com.smartplan.app.domain.usecase.task.CompleteTaskUseCase
import com.smartplan.app.domain.usecase.task.CreateTaskUseCase
import com.smartplan.app.domain.usecase.task.UpdateTaskUseCase
import com.smartplan.app.domain.usecase.task.DeleteTaskUseCase
import javax.inject.Inject

/**
 * Executes a list of AI-issued action commands against the local repositories.
 * Returns a summary string of what was done (shown as a system message in chat).
 */
class ExecuteAiActionsUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val createTask: CreateTaskUseCase,
    private val updateTask: UpdateTaskUseCase,
    private val deleteTask: DeleteTaskUseCase,
    private val completeTask: CompleteTaskUseCase,
    private val dateProvider: DateProvider
) {
    /**
     * Executes actions and returns a list of human-readable results.
     * Also supports an optional undo stack — callers can collect the undoable items.
     */
    suspend operator fun invoke(
        actions: List<AiAction>
    ): List<ActionResult> {
        val results = mutableListOf<ActionResult>()
        val today = dateProvider.today()

        for (action in actions) {
            val result = when (action) {
                is AiAction.CreateTask -> executeCreate(action, today)
                is AiAction.UpdateTask -> executeUpdate(action)
                is AiAction.DeleteTask -> executeDelete(action)
                is AiAction.CompleteTask -> executeComplete(action)
                is AiAction.AddToToday -> executeAddToToday(action)
            }
            results.add(result)
        }
        return results
    }

    private suspend fun executeCreate(action: AiAction.CreateTask, today: String): ActionResult {
        return try {
            val task = Task(
                title = action.title,
                due = TaskDue(
                    date = action.dueDate ?: "",
                    time = action.dueTime ?: ""
                ),
                priority = Priority.fromString(action.priority),
                timeAllocated = action.timeAllocated,
                tags = action.tags,
                inToday = action.addToToday || action.dueDate == today
            )
            val id = createTask(task)
            ActionResult(
                success = true,
                description = "Created task \"${action.title}\"",
                undoAction = UndoAction.DeleteCreatedTask(id)
            )
        } catch (e: Exception) {
            ActionResult(success = false, description = "Failed to create task: ${e.message}")
        }
    }

    private suspend fun executeUpdate(action: AiAction.UpdateTask): ActionResult {
        return try {
            val existing = taskRepository.getTaskById(action.id)
                ?: return ActionResult(success = false, description = "Task ${action.id} not found")
            val snapshot = existing   // For undo
            val updated = existing.copy(
                title = action.title ?: existing.title,
                due = existing.due.copy(date = action.dueDate ?: existing.due.date),
                priority = Priority.fromString(action.priority).takeIf { action.priority != null }
                    ?: existing.priority
            )
            updateTask(updated)
            ActionResult(
                success = true,
                description = "Updated task \"${updated.title}\"",
                undoAction = UndoAction.RestoreTask(snapshot)
            )
        } catch (e: Exception) {
            ActionResult(success = false, description = "Failed to update task: ${e.message}")
        }
    }

    private suspend fun executeDelete(action: AiAction.DeleteTask): ActionResult {
        return try {
            val existing = taskRepository.getTaskById(action.id)
                ?: return ActionResult(success = false, description = "Task ${action.id} not found")
            deleteTask(existing.id)
            ActionResult(
                success = true,
                description = "Deleted task \"${existing.title}\"",
                undoAction = UndoAction.RestoreTask(existing)
            )
        } catch (e: Exception) {
            ActionResult(success = false, description = "Failed to delete task: ${e.message}")
        }
    }

    private suspend fun executeComplete(action: AiAction.CompleteTask): ActionResult {
        return try {
            val existing = taskRepository.getTaskById(action.id)
                ?: return ActionResult(success = false, description = "Task ${action.id} not found")
            completeTask(existing)
            ActionResult(
                success = true,
                description = "Completed task \"${existing.title}\"",
                undoAction = UndoAction.RestoreTask(existing)
            )
        } catch (e: Exception) {
            ActionResult(success = false, description = "Failed to complete task: ${e.message}")
        }
    }

    private suspend fun executeAddToToday(action: AiAction.AddToToday): ActionResult {
        return try {
            val existing = taskRepository.getTaskById(action.id)
                ?: return ActionResult(success = false, description = "Task ${action.id} not found")
            updateTask(existing.copy(inToday = true))
            ActionResult(
                success = true,
                description = "Added \"${existing.title}\" to Today",
                undoAction = UndoAction.RestoreTask(existing)
            )
        } catch (e: Exception) {
            ActionResult(success = false, description = "Failed to add task to today: ${e.message}")
        }
    }
}

data class ActionResult(
    val success: Boolean,
    val description: String,
    val undoAction: UndoAction? = null
)

sealed class UndoAction {
    data class DeleteCreatedTask(val taskId: Long) : UndoAction()
    data class RestoreTask(val task: Task) : UndoAction()
}

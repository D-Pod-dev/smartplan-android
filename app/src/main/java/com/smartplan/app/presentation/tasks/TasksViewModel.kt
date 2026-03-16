package com.smartplan.app.presentation.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartplan.app.domain.model.*
import com.smartplan.app.domain.repository.TaskRepository
import com.smartplan.app.domain.usecase.DateProvider
import com.smartplan.app.domain.usecase.task.*
import com.smartplan.app.presentation.components.TaskFormState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TasksUiState(
    val tasks: List<Task> = emptyList(),
    val sortFilter: SortFilter = SortFilter(),
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val taskToComplete: Task? = null,
    val taskToDelete: Task? = null,
    val taskToEdit: Task? = null,
    val showCreateForm: Boolean = false,
    val allTags: List<String> = emptyList()
)

@HiltViewModel
class TasksViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val createTask: CreateTaskUseCase,
    private val updateTask: UpdateTaskUseCase,
    private val deleteTask: DeleteTaskUseCase,
    private val completeTask: CompleteTaskUseCase,
    private val uncompleteTask: UncompleteTaskUseCase,
    private val sortTasks: SortTasksUseCase,
    private val dateProvider: DateProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(TasksUiState())
    val uiState: StateFlow<TasksUiState> = _uiState.asStateFlow()

    private var allTasks: List<Task> = emptyList()

    init {
        viewModelScope.launch {
            taskRepository.getAllTasks().collect { tasks ->
                allTasks = tasks
                val tags = tasks.flatMap { it.tags }.distinct().sorted()
                _uiState.update { state ->
                    state.copy(
                        tasks = applyFilters(tasks, state.sortFilter, state.searchQuery),
                        allTags = tags,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun onSortFilterChange(sortFilter: SortFilter) {
        _uiState.update { state ->
            state.copy(
                sortFilter = sortFilter,
                tasks = applyFilters(allTasks, sortFilter, state.searchQuery)
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { state ->
            state.copy(
                searchQuery = query,
                tasks = applyFilters(allTasks, state.sortFilter, query)
            )
        }
    }

    fun onToggleComplete(task: Task) {
        if (!task.completed && task.hasObjective) {
            _uiState.update { it.copy(taskToComplete = task) }
        } else if (task.completed) {
            viewModelScope.launch { uncompleteTask(task) }
        } else {
            viewModelScope.launch { completeTask(task) }
        }
    }

    fun onCompleteWithAmount(task: Task, amount: Double?) {
        viewModelScope.launch {
            completeTask(task, amount)
            _uiState.update { it.copy(taskToComplete = null) }
        }
    }

    fun onDismissCompleteDialog() = _uiState.update { it.copy(taskToComplete = null) }

    fun onEditTask(task: Task) = _uiState.update { it.copy(taskToEdit = task) }

    fun onSaveEdit(task: Task) {
        viewModelScope.launch {
            updateTask(task)
            _uiState.update { it.copy(taskToEdit = null) }
        }
    }

    fun onDismissEdit() = _uiState.update { it.copy(taskToEdit = null) }

    fun onRequestDelete(task: Task) = _uiState.update { it.copy(taskToDelete = task) }

    fun onConfirmDelete() {
        val task = _uiState.value.taskToDelete ?: return
        viewModelScope.launch {
            deleteTask(task.id)
            _uiState.update { it.copy(taskToDelete = null) }
        }
    }

    fun onDismissDelete() = _uiState.update { it.copy(taskToDelete = null) }

    fun onShowCreateForm() = _uiState.update { it.copy(showCreateForm = true) }

    fun onDismissCreateForm() = _uiState.update { it.copy(showCreateForm = false) }

    fun onCreateTask(formState: TaskFormState) {
        viewModelScope.launch {
            createTask(formState.toTask())
            _uiState.update { it.copy(showCreateForm = false) }
        }
    }

    private fun applyFilters(tasks: List<Task>, sortFilter: SortFilter, query: String): List<Task> {
        val sorted = sortTasks(tasks, sortFilter)
        val normalized = query.trim()
        if (normalized.isBlank()) return sorted

        return sorted.filter { task ->
            task.title.contains(normalized, ignoreCase = true) ||
                task.objective.notes.contains(normalized, ignoreCase = true) ||
                task.tags.any { it.contains(normalized, ignoreCase = true) }
        }
    }
}

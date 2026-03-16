package com.smartplan.app.presentation.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartplan.app.domain.model.*
import com.smartplan.app.domain.repository.TaskRepository
import com.smartplan.app.domain.usecase.DateProvider
import com.smartplan.app.domain.usecase.task.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TodayUiState(
    val todayTasks: List<Task> = emptyList(),
    val backlogTasks: List<Task> = emptyList(),
    val backlogCount: Int = 0,
    val showBacklog: Boolean = false,
    val sortFilter: SortFilter = SortFilter(filterOption = FilterOption.INCOMPLETE),
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val today: String = "",
    // Dialog states
    val taskToComplete: Task? = null,    // Triggers objective completion dialog
    val taskToDelete: Task? = null,      // Triggers delete confirmation dialog
    val taskToEdit: Task? = null,        // Opens edit form
    val showCreateForm: Boolean = false,
    val allTags: List<String> = emptyList()
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val createTask: CreateTaskUseCase,
    private val updateTask: UpdateTaskUseCase,
    private val deleteTask: DeleteTaskUseCase,
    private val completeTask: CompleteTaskUseCase,
    private val uncompleteTask: UncompleteTaskUseCase,
    private val sortTasks: SortTasksUseCase,
    private val dateProvider: DateProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(TodayUiState())
    val uiState: StateFlow<TodayUiState> = _uiState.asStateFlow()

    private var rawTodayTasks: List<Task> = emptyList()
    private var rawBacklogTasks: List<Task> = emptyList()

    init {
        viewModelScope.launch {
            dateProvider.todayFlow.collect { today ->
                _uiState.update { it.copy(today = today) }
                observeTasks(today)
            }
        }
    }

    private fun observeTasks(today: String) {
        viewModelScope.launch {
            combine(
                taskRepository.getTodayTasks(today),
                taskRepository.getBacklogTasks(today),
                taskRepository.getAllTasks()
            ) { todayList, backlogList, allTasks ->
                Triple(todayList, backlogList, allTasks.flatMap { it.tags }.distinct().sorted())
            }.collect { (todayList, backlogList, tags) ->
                rawTodayTasks = todayList
                rawBacklogTasks = backlogList
                _uiState.update { state ->
                    val filteredToday = applyTaskSearch(sortTasks(todayList, state.sortFilter), state.searchQuery)
                    val sortedBacklog = sortTasks(
                        backlogList,
                        state.sortFilter.copy(filterOption = FilterOption.INCOMPLETE)
                    )
                    val filteredBacklog = applyTaskSearch(sortedBacklog, state.searchQuery)
                    state.copy(
                        todayTasks = filteredToday,
                        backlogTasks = filteredBacklog,
                        backlogCount = filteredBacklog.size,
                        allTags = tags,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun onSortFilterChange(sortFilter: SortFilter) {
        _uiState.update { state ->
            val filteredToday = applyTaskSearch(sortTasks(rawTodayTasks, sortFilter), state.searchQuery)
            val sortedBacklog = sortTasks(
                rawBacklogTasks,
                sortFilter.copy(filterOption = FilterOption.INCOMPLETE)
            )
            val filteredBacklog = applyTaskSearch(sortedBacklog, state.searchQuery)
            state.copy(
                sortFilter = sortFilter,
                todayTasks = filteredToday,
                backlogTasks = filteredBacklog,
                backlogCount = filteredBacklog.size
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { state ->
            val filteredToday = applyTaskSearch(sortTasks(rawTodayTasks, state.sortFilter), query)
            val sortedBacklog = sortTasks(
                rawBacklogTasks,
                state.sortFilter.copy(filterOption = FilterOption.INCOMPLETE)
            )
            val filteredBacklog = applyTaskSearch(sortedBacklog, query)
            state.copy(
                searchQuery = query,
                todayTasks = filteredToday,
                backlogTasks = filteredBacklog,
                backlogCount = filteredBacklog.size
            )
        }
    }

    fun onToggleBacklog() {
        _uiState.update { it.copy(showBacklog = !it.showBacklog) }
    }

    fun onToggleComplete(task: Task) {
        if (!task.completed && task.hasObjective) {
            // Show objective completion dialog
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

    fun onDismissCompleteDialog() {
        _uiState.update { it.copy(taskToComplete = null) }
    }

    fun onEditTask(task: Task) {
        _uiState.update { it.copy(taskToEdit = task) }
    }

    fun onSaveEdit(task: Task) {
        viewModelScope.launch {
            updateTask(task)
            _uiState.update { it.copy(taskToEdit = null) }
        }
    }

    fun onDismissEdit() {
        _uiState.update { it.copy(taskToEdit = null) }
    }

    fun onRequestDelete(task: Task) {
        _uiState.update { it.copy(taskToDelete = task) }
    }

    fun onConfirmDelete() {
        val task = _uiState.value.taskToDelete ?: return
        viewModelScope.launch {
            deleteTask(task.id)
            _uiState.update { it.copy(taskToDelete = null) }
        }
    }

    fun onDismissDelete() {
        _uiState.update { it.copy(taskToDelete = null) }
    }

    fun onShowCreateForm() {
        _uiState.update { it.copy(showCreateForm = true) }
    }

    fun onDismissCreateForm() {
        _uiState.update { it.copy(showCreateForm = false) }
    }

    fun onCreateTask(formState: com.smartplan.app.presentation.components.TaskFormState) {
        viewModelScope.launch {
            createTask(formState.toTask())
            _uiState.update { it.copy(showCreateForm = false) }
        }
    }

    private fun applyTaskSearch(tasks: List<Task>, query: String): List<Task> {
        val normalized = query.trim()
        if (normalized.isBlank()) return tasks

        return tasks.filter { task ->
            task.title.contains(normalized, ignoreCase = true) ||
                task.objective.notes.contains(normalized, ignoreCase = true) ||
                task.tags.any { it.contains(normalized, ignoreCase = true) }
        }
    }
}

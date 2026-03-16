package com.smartplan.app.presentation.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartplan.app.domain.model.*
import com.smartplan.app.domain.repository.ProjectRepository
import com.smartplan.app.domain.repository.TaskRepository
import com.smartplan.app.domain.usecase.DateProvider
import com.smartplan.app.domain.usecase.project.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlin.math.ceil

data class ProjectWithDailyLoad(
    val project: Project,
    val daysLeft: Long,
    val dailyAmount: Int,
    val autoTaskId: Long?
)

data class ProjectsUiState(
    val projects: List<ProjectWithDailyLoad> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val projectToEdit: Project? = null,
    val projectToDelete: Project? = null,
    val showCreateForm: Boolean = false,
    val allTags: List<String> = emptyList(),
    val navigateToTaskId: Long? = null
)

@HiltViewModel
class ProjectsViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val taskRepository: TaskRepository,
    private val createProject: CreateProjectUseCase,
    private val updateProject: UpdateProjectUseCase,
    private val deleteProject: DeleteProjectUseCase,
    private val dateProvider: DateProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProjectsUiState())
    val uiState: StateFlow<ProjectsUiState> = _uiState.asStateFlow()

    private var allProjectsWithLoad: List<ProjectWithDailyLoad> = emptyList()

    init {
        viewModelScope.launch {
            combine(
                projectRepository.getAllProjects(),
                taskRepository.getAllTasks()
            ) { projects, allTasks ->
                val today = dateProvider.todayLocalDate()
                val tags = allTasks.flatMap { it.tags }.distinct().sorted()
                val projectsWithLoad = projects.map { project ->
                    val daysLeft = if (project.hasDueDate) {
                        try {
                            ChronoUnit.DAYS.between(today, LocalDate.parse(project.dueDate))
                                .coerceAtLeast(0L)
                        } catch (e: Exception) { 0L }
                    } else 0L

                    val dailyAmount = if (daysLeft > 0 && project.hasObjective) {
                        ceil(project.remainingWork / daysLeft).toInt()
                    } else 0

                    val autoTask = allTasks.find { it.projectId == project.id && it.isHabit }

                    ProjectWithDailyLoad(
                        project = project,
                        daysLeft = daysLeft,
                        dailyAmount = dailyAmount,
                        autoTaskId = autoTask?.id
                    )
                }
                Pair(projectsWithLoad, tags)
            }.collect { (projectsWithLoad, tags) ->
                allProjectsWithLoad = projectsWithLoad
                _uiState.update { state ->
                    state.copy(
                        projects = applyProjectSearch(projectsWithLoad, state.searchQuery),
                        allTags = tags,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { state ->
            state.copy(
                searchQuery = query,
                projects = applyProjectSearch(allProjectsWithLoad, query)
            )
        }
    }

    fun onShowCreateForm() = _uiState.update { it.copy(showCreateForm = true) }
    fun onDismissCreateForm() = _uiState.update { it.copy(showCreateForm = false) }

    fun onCreateProject(formState: ProjectFormState) {
        viewModelScope.launch {
            val project = formState.toProject()
            createProject(project)
            _uiState.update { it.copy(showCreateForm = false) }
        }
    }

    fun onEditProject(project: Project) = _uiState.update { it.copy(projectToEdit = project) }
    fun onDismissEdit() = _uiState.update { it.copy(projectToEdit = null) }

    fun onSaveEdit(formState: ProjectFormState) {
        val original = _uiState.value.projectToEdit ?: return
        viewModelScope.launch {
            val updated = formState.toProject(existingId = original.id, createdAt = original.createdAt)
            updateProject(updated)
            _uiState.update { it.copy(projectToEdit = null) }
        }
    }

    fun onRequestDelete(project: Project) = _uiState.update { it.copy(projectToDelete = project) }
    fun onDismissDelete() = _uiState.update { it.copy(projectToDelete = null) }

    fun onConfirmDelete() {
        val project = _uiState.value.projectToDelete ?: return
        viewModelScope.launch {
            deleteProject(project.id)
            _uiState.update { it.copy(projectToDelete = null) }
        }
    }

    fun onGoToTask(taskId: Long) {
        _uiState.update { it.copy(navigateToTaskId = taskId) }
    }

    fun onNavigatedToTask() {
        _uiState.update { it.copy(navigateToTaskId = null) }
    }

    private fun applyProjectSearch(
        projects: List<ProjectWithDailyLoad>,
        query: String
    ): List<ProjectWithDailyLoad> {
        val normalized = query.trim()
        if (normalized.isBlank()) return projects

        return projects.filter { item ->
            val project = item.project
            project.title.contains(normalized, ignoreCase = true) ||
                project.objective.notes.contains(normalized, ignoreCase = true) ||
                project.tags.any { it.contains(normalized, ignoreCase = true) }
        }
    }
}

data class ProjectFormState(
    val title: String = "",
    val dueDate: String = "",
    val priority: Priority = Priority.NONE,
    val tags: List<String> = emptyList(),
    val objectiveAmount: String = "",
    val objectiveUnit: String = "",
    val objectiveNotes: String = "",
    val progress: String = "0"
) {
    fun toProject(existingId: Long = 0L, createdAt: Long = System.currentTimeMillis()): Project = Project(
        id = existingId,
        title = title.ifBlank { "Untitled Project" },
        dueDate = dueDate,
        priority = priority,
        tags = tags,
        objective = Objective(
            amount = objectiveAmount,
            unit = objectiveUnit,
            notes = objectiveNotes
        ),
        progress = progress.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
        createdAt = createdAt
    )

    companion object {
        fun fromProject(project: Project): ProjectFormState = ProjectFormState(
            title = project.title,
            dueDate = project.dueDate,
            priority = project.priority,
            tags = project.tags,
            objectiveAmount = project.objective.amount,
            objectiveUnit = project.objective.unit,
            objectiveNotes = project.objective.notes,
            progress = project.progress.let {
                if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString()
            }
        )
    }
}

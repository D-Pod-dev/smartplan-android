package com.smartplan.app.data.repository

import com.smartplan.app.data.local.db.dao.TaskDao
import com.smartplan.app.data.mapper.toDomain
import com.smartplan.app.data.mapper.toEntity
import com.smartplan.app.domain.model.Task
import com.smartplan.app.domain.repository.SyncRepository
import com.smartplan.app.domain.repository.TaskRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TaskRepositoryImpl @Inject constructor(
    private val taskDao: TaskDao,
    private val syncRepository: SyncRepository,
    private val supabase: SupabaseClient
) : TaskRepository {

    private suspend fun syncIfAuthenticated() {
        if (supabase.auth.currentUserOrNull() == null) return
        runCatching { syncRepository.syncAll() }
    }

    override fun getAllTasks(): Flow<List<Task>> =
        taskDao.getAllTasks().map { list -> list.map { it.toDomain() } }

    override fun getTodayTasks(today: String): Flow<List<Task>> =
        taskDao.getTodayTasks(today).map { list -> list.map { it.toDomain() } }

    override fun getBacklogTasks(today: String): Flow<List<Task>> =
        taskDao.getBacklogTasks(today).map { list -> list.map { it.toDomain() } }

    override fun getTasksByProject(projectId: Long): Flow<List<Task>> =
        taskDao.getTasksByProject(projectId).map { list -> list.map { it.toDomain() } }

    override suspend fun getTaskById(id: Long): Task? =
        taskDao.getTaskById(id)?.toDomain()

    override suspend fun getAutoTaskForProject(projectId: Long): Task? =
        taskDao.getAutoTaskForProject(projectId)?.toDomain()

    override suspend fun insertTask(task: Task): Long {
        val id = taskDao.insertTask(task.toEntity())
        syncIfAuthenticated()
        return id
    }

    override suspend fun updateTask(task: Task) {
        taskDao.updateTask(task.toEntity())
        syncIfAuthenticated()
    }

    override suspend fun deleteTask(id: Long) {
        taskDao.deleteTaskById(id)
        syncIfAuthenticated()
    }

    override suspend fun deleteTasksByProjectId(projectId: Long) {
        taskDao.deleteTasksByProjectId(projectId)
        syncIfAuthenticated()
    }

    override suspend fun getCompletedCountForDate(date: String): Int =
        taskDao.getCompletedCountForDate(date)

    override suspend fun getCompletedDates(): List<String> =
        taskDao.getCompletedDates()

    override suspend fun getTasksCompletedOnDate(date: String): List<Task> =
        taskDao.getTasksCompletedOnDate(date).map { it.toDomain() }

    override suspend fun getTasksCompletedInRange(startDate: String, endDate: String): List<Task> =
        taskDao.getTasksCompletedInRange(startDate, endDate).map { it.toDomain() }
}

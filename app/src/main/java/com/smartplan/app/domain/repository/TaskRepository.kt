package com.smartplan.app.domain.repository

import com.smartplan.app.domain.model.Task
import kotlinx.coroutines.flow.Flow

interface TaskRepository {
    fun getAllTasks(): Flow<List<Task>>
    fun getTodayTasks(today: String): Flow<List<Task>>
    fun getBacklogTasks(today: String): Flow<List<Task>>
    fun getTasksByProject(projectId: Long): Flow<List<Task>>
    suspend fun getTaskById(id: Long): Task?
    suspend fun getAutoTaskForProject(projectId: Long): Task?
    suspend fun insertTask(task: Task): Long
    suspend fun updateTask(task: Task)
    suspend fun deleteTask(id: Long)
    suspend fun deleteTasksByProjectId(projectId: Long)
    suspend fun getCompletedCountForDate(date: String): Int
    suspend fun getCompletedDates(): List<String>
    suspend fun getTasksCompletedOnDate(date: String): List<Task>
    suspend fun getTasksCompletedInRange(startDate: String, endDate: String): List<Task>
}

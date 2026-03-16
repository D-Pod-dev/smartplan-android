package com.smartplan.app.data.local.db.dao

import androidx.room.*
import com.smartplan.app.data.local.db.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks ORDER BY createdAt ASC")
    fun getAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY createdAt ASC")
    suspend fun getAllTasksOnce(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE projectId = :projectId")
    fun getTasksByProject(projectId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE projectId = :projectId AND recurrenceType != 'NONE'")
    suspend fun getAutoTaskForProject(projectId: Long): TaskEntity?

    @Query("""
        SELECT * FROM tasks 
        WHERE inToday = 1 
           OR dueDate = :today
           OR (dueDate != '' AND dueDate <= :today AND completed = 0)
        ORDER BY createdAt ASC
    """)
    fun getTodayTasks(today: String): Flow<List<TaskEntity>>

    @Query("""
        SELECT * FROM tasks
        WHERE completed = 0
          AND (dueDate = '' OR dueDate < :today)
          AND inToday = 0
        ORDER BY dueDate ASC
    """)
    fun getBacklogTasks(today: String): Flow<List<TaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>)

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    @Query("DELETE FROM tasks WHERE projectId = :projectId")
    suspend fun deleteTasksByProjectId(projectId: Long)

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()

    @Query("SELECT COUNT(*) FROM tasks WHERE completed = 1 AND completedDate = :date")
    suspend fun getCompletedCountForDate(date: String): Int

    @Query("""
        SELECT completedDate FROM tasks 
        WHERE completed = 1 AND completedDate IS NOT NULL 
        GROUP BY completedDate 
        ORDER BY completedDate DESC
    """)
    suspend fun getCompletedDates(): List<String>

    @Query("SELECT * FROM tasks WHERE completed = 1 AND completedDate = :date")
    suspend fun getTasksCompletedOnDate(date: String): List<TaskEntity>

    @Query("""
        SELECT * FROM tasks
        WHERE completed = 1 AND completedDate >= :startDate AND completedDate <= :endDate
    """)
    suspend fun getTasksCompletedInRange(startDate: String, endDate: String): List<TaskEntity>
}

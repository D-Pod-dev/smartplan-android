package com.smartplan.app.data.repository

import com.smartplan.app.data.local.db.dao.ConversationDao
import com.smartplan.app.data.local.db.dao.ProjectDao
import com.smartplan.app.data.local.db.dao.TaskDao
import com.smartplan.app.data.mapper.toDomain
import com.smartplan.app.data.mapper.toEntity
import com.smartplan.app.domain.model.*
import com.smartplan.app.domain.repository.SyncRepository
import com.smartplan.app.domain.repository.SyncResult
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

// ─────────────────────────────────────────────────────────────────────────────
// Supabase DTOs
// ─────────────────────────────────────────────────────────────────────────────

@Serializable
private data class RemoteTask(
    @SerialName("user_id") val userId: String = "",
    val id: Long = 0L,
    val title: String = "",
    @SerialName("due_date") val dueDate: String = "",
    @SerialName("due_time") val dueTime: String = "",
    val priority: String = "NONE",
    val tags: String = "[]",            // JSON array string
    val completed: Boolean = false,
    @SerialName("completed_date") val completedDate: String? = null,
    @SerialName("time_allocated") val timeAllocated: Int? = null,
    @SerialName("objective_amount") val objectiveAmount: String = "",
    @SerialName("objective_unit") val objectiveUnit: String = "",
    @SerialName("objective_notes") val objectiveNotes: String = "",
    @SerialName("project_id") val projectId: Long? = null,
    @SerialName("recurrence_type") val recurrenceType: String = "NONE",
    @SerialName("recurrence_interval") val recurrenceInterval: Int? = null,
    @SerialName("recurrence_unit") val recurrenceUnit: String? = null,
    @SerialName("recurrence_days_of_week") val recurrenceDaysOfWeek: String = "[]",
    @SerialName("in_today") val inToday: Boolean = false,
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
)

@Serializable
private data class RemoteProject(
    @SerialName("user_id") val userId: String = "",
    val id: Long = 0L,
    val title: String = "",
    @SerialName("due_date") val dueDate: String = "",
    val priority: String = "NONE",
    val tags: String = "[]",
    @SerialName("objective_amount") val objectiveAmount: String = "",
    @SerialName("objective_unit") val objectiveUnit: String = "",
    @SerialName("objective_notes") val objectiveNotes: String = "",
    val progress: Double = 0.0,
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
)

@Serializable
private data class RemoteConversation(
    @SerialName("user_id") val userId: String = "",
    val id: String = "",
    val title: String = "New Conversation",
    val messages: String = "[]",
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
)

// ─────────────────────────────────────────────────────────────────────────────
// Mappers: Domain ↔ Remote
// ─────────────────────────────────────────────────────────────────────────────

private val syncJson = Json { ignoreUnknownKeys = true; isLenient = true }

private fun Task.toRemote(userId: String) = RemoteTask(
    userId = userId,
    id = id,
    title = title,
    dueDate = due.date,
    dueTime = due.time,
    priority = priority.name,
    tags = syncJson.encodeToString(tags),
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
    recurrenceDaysOfWeek = syncJson.encodeToString(recurrence.daysOfWeek.map { it.name }),
    inToday = inToday,
    createdAt = createdAt
)

private fun RemoteTask.toDomain() = Task(
    id = id,
    title = title,
    due = TaskDue(dueDate, dueTime),
    priority = Priority.fromString(priority),
    tags = runCatching { syncJson.decodeFromString<List<String>>(tags) }.getOrDefault(emptyList()),
    completed = completed,
    completedDate = completedDate,
    timeAllocated = timeAllocated,
    objective = Objective(objectiveAmount, objectiveUnit, objectiveNotes),
    projectId = projectId,
    recurrence = Recurrence(
        type = runCatching { RecurrenceType.valueOf(recurrenceType) }.getOrDefault(RecurrenceType.NONE),
        interval = recurrenceInterval,
        unit = recurrenceUnit?.let { runCatching { RecurrenceUnit.valueOf(it) }.getOrNull() },
        daysOfWeek = runCatching {
            syncJson.decodeFromString<List<String>>(recurrenceDaysOfWeek)
                .mapNotNull { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }
        }.getOrDefault(emptyList())
    ),
    inToday = inToday,
    createdAt = createdAt
)

private fun Project.toRemote(userId: String) = RemoteProject(
    userId = userId,
    id = id,
    title = title,
    dueDate = dueDate,
    priority = priority.name,
    tags = syncJson.encodeToString(tags),
    objectiveAmount = objective.amount,
    objectiveUnit = objective.unit,
    objectiveNotes = objective.notes,
    progress = progress,
    createdAt = createdAt
)

private fun RemoteProject.toDomain() = Project(
    id = id,
    title = title,
    dueDate = dueDate,
    priority = Priority.fromString(priority),
    tags = runCatching { syncJson.decodeFromString<List<String>>(tags) }.getOrDefault(emptyList()),
    objective = Objective(objectiveAmount, objectiveUnit, objectiveNotes),
    progress = progress,
    createdAt = createdAt
)

private fun Conversation.toRemote(userId: String) = RemoteConversation(
    userId = userId,
    id = id,
    title = title,
    messages = syncJson.encodeToString(messages),
    createdAt = createdAt
)

private fun RemoteConversation.toDomain() = Conversation(
    id = id,
    title = title,
    messages = runCatching {
        syncJson.decodeFromString<List<Message>>(messages)
    }.getOrDefault(emptyList()),
    createdAt = createdAt
)

// ─────────────────────────────────────────────────────────────────────────────
// Implementation
// ─────────────────────────────────────────────────────────────────────────────

@Singleton
class SyncRepositoryImpl @Inject constructor(
    private val supabase: SupabaseClient,
    private val taskDao: TaskDao,
    private val projectDao: ProjectDao,
    private val conversationDao: ConversationDao
) : SyncRepository {

    private fun requireUserId(): String? = supabase.auth.currentUserOrNull()?.id

    override suspend fun pushAll(): SyncResult {
        return try {
            val userId = requireUserId()
                ?: return SyncResult(success = false, errorMessage = "No authenticated user. Sign in to sync.")

            val localTasks = taskDao.getAllTasksOnce().map { it.toDomain() }
            val localProjects = projectDao.getAllProjectsOnce().map { it.toDomain() }
            val localConversations = conversationDao.getAllConversationsOnce().map { it.toDomain() }

            if (localTasks.isNotEmpty()) {
                supabase.postgrest["tasks"].upsert(localTasks.map { it.toRemote(userId) })
            }
            if (localProjects.isNotEmpty()) {
                supabase.postgrest["projects"].upsert(localProjects.map { it.toRemote(userId) })
            }
            if (localConversations.isNotEmpty()) {
                supabase.postgrest["conversations"].upsert(localConversations.map { it.toRemote(userId) })
            }

            SyncResult(
                success = true,
                pushedTasks = localTasks.size,
                pushedProjects = localProjects.size,
                pushedConversations = localConversations.size
            )
        } catch (e: Exception) {
            SyncResult(success = false, errorMessage = e.message)
        }
    }

    override suspend fun pullAll(): SyncResult {
        return try {
            val userId = requireUserId()
                ?: return SyncResult(success = false, errorMessage = "No authenticated user. Sign in to sync.")

            val remoteTasks = supabase.postgrest["tasks"]
                .select()
                .decodeList<RemoteTask>()
                .filter { it.userId == userId }

            val remoteProjects = supabase.postgrest["projects"]
                .select()
                .decodeList<RemoteProject>()
                .filter { it.userId == userId }

            val remoteConversations = supabase.postgrest["conversations"]
                .select()
                .decodeList<RemoteConversation>()
                .filter { it.userId == userId }

            // Upsert remote records into local DB
            remoteTasks.forEach { remote ->
                taskDao.insertTask(remote.toDomain().toEntity())
            }
            remoteProjects.forEach { remote ->
                projectDao.insertProject(remote.toDomain().toEntity())
            }
            remoteConversations.forEach { remote ->
                conversationDao.insertConversation(remote.toDomain().toEntity())
            }

            SyncResult(
                success = true,
                pulledTasks = remoteTasks.size,
                pulledProjects = remoteProjects.size,
                pulledConversations = remoteConversations.size
            )
        } catch (e: Exception) {
            SyncResult(success = false, errorMessage = e.message)
        }
    }

    override suspend fun syncAll(): SyncResult {
        val push = pushAll()
        if (!push.success) return push
        val pull = pullAll()
        return SyncResult(
            success = pull.success,
            pushedTasks = push.pushedTasks,
            pulledTasks = pull.pulledTasks,
            pushedProjects = push.pushedProjects,
            pulledProjects = pull.pulledProjects,
            pushedConversations = push.pushedConversations,
            pulledConversations = pull.pulledConversations,
            errorMessage = pull.errorMessage
        )
    }
}

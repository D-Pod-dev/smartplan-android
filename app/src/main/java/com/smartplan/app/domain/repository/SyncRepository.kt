package com.smartplan.app.domain.repository

import com.smartplan.app.domain.model.Project
import com.smartplan.app.domain.model.Task

/**
 * Handles bidirectional sync between local Room database and Supabase Postgres.
 * The strategy is "local-first": local changes are always applied immediately,
 * then pushed to Supabase in the background. On pull, remote records overwrite
 * local ones if they have a newer `updatedAt`.
 */
interface SyncRepository {
    /** Push all local tasks, projects, and conversations to Supabase (upsert). */
    suspend fun pushAll(): SyncResult

    /** Pull all tasks, projects, and conversations from Supabase and merge into local DB. */
    suspend fun pullAll(): SyncResult

    /** Full bidirectional sync: push then pull. */
    suspend fun syncAll(): SyncResult
}

data class SyncResult(
    val success: Boolean,
    val pushedTasks: Int = 0,
    val pulledTasks: Int = 0,
    val pushedProjects: Int = 0,
    val pulledProjects: Int = 0,
    val pushedConversations: Int = 0,
    val pulledConversations: Int = 0,
    val errorMessage: String? = null
)

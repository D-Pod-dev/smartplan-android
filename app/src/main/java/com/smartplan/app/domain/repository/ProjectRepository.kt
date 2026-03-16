package com.smartplan.app.domain.repository

import com.smartplan.app.domain.model.Project
import kotlinx.coroutines.flow.Flow

interface ProjectRepository {
    fun getAllProjects(): Flow<List<Project>>
    suspend fun getProjectById(id: Long): Project?
    suspend fun insertProject(project: Project): Long
    suspend fun updateProject(project: Project)
    suspend fun updateProgress(id: Long, progress: Double)
    suspend fun deleteProject(id: Long)
}

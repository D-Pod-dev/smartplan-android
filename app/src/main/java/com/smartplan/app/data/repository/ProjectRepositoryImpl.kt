package com.smartplan.app.data.repository

import com.smartplan.app.data.local.db.dao.ProjectDao
import com.smartplan.app.data.mapper.toDomain
import com.smartplan.app.data.mapper.toEntity
import com.smartplan.app.domain.model.Project
import com.smartplan.app.domain.repository.ProjectRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProjectRepositoryImpl @Inject constructor(
    private val projectDao: ProjectDao
) : ProjectRepository {

    override fun getAllProjects(): Flow<List<Project>> =
        projectDao.getAllProjects().map { list -> list.map { it.toDomain() } }

    override suspend fun getProjectById(id: Long): Project? =
        projectDao.getProjectById(id)?.toDomain()

    override suspend fun insertProject(project: Project): Long =
        projectDao.insertProject(project.toEntity())

    override suspend fun updateProject(project: Project) =
        projectDao.updateProject(project.toEntity())

    override suspend fun updateProgress(id: Long, progress: Double) =
        projectDao.updateProgress(id, progress)

    override suspend fun deleteProject(id: Long) =
        projectDao.deleteProjectById(id)
}

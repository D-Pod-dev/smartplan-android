package com.smartplan.app.di

import com.smartplan.app.data.repository.AiRepositoryImpl
import com.smartplan.app.data.repository.ConversationRepositoryImpl
import com.smartplan.app.data.repository.ProjectRepositoryImpl
import com.smartplan.app.data.repository.SyncRepositoryImpl
import com.smartplan.app.data.repository.TaskRepositoryImpl
import com.smartplan.app.domain.repository.AiRepository
import com.smartplan.app.domain.repository.ConversationRepository
import com.smartplan.app.domain.repository.ProjectRepository
import com.smartplan.app.domain.repository.SyncRepository
import com.smartplan.app.domain.repository.TaskRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindTaskRepository(impl: TaskRepositoryImpl): TaskRepository

    @Binds
    @Singleton
    abstract fun bindProjectRepository(impl: ProjectRepositoryImpl): ProjectRepository

    @Binds
    @Singleton
    abstract fun bindConversationRepository(impl: ConversationRepositoryImpl): ConversationRepository

    @Binds
    @Singleton
    abstract fun bindAiRepository(impl: AiRepositoryImpl): AiRepository

    @Binds
    @Singleton
    abstract fun bindSyncRepository(impl: SyncRepositoryImpl): SyncRepository
}

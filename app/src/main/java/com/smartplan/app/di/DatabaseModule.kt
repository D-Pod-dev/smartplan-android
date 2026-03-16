package com.smartplan.app.di

import android.content.Context
import androidx.room.Room
import com.smartplan.app.data.local.db.SmartPlanDatabase
import com.smartplan.app.data.local.db.dao.ConversationDao
import com.smartplan.app.data.local.db.dao.ProjectDao
import com.smartplan.app.data.local.db.dao.TaskDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SmartPlanDatabase =
        Room.databaseBuilder(context, SmartPlanDatabase::class.java, "smartplan.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideTaskDao(db: SmartPlanDatabase): TaskDao = db.taskDao()

    @Provides
    fun provideProjectDao(db: SmartPlanDatabase): ProjectDao = db.projectDao()

    @Provides
    fun provideConversationDao(db: SmartPlanDatabase): ConversationDao = db.conversationDao()
}

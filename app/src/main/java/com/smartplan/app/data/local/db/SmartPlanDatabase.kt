package com.smartplan.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.smartplan.app.data.local.db.converter.Converters
import com.smartplan.app.data.local.db.dao.ConversationDao
import com.smartplan.app.data.local.db.dao.ProjectDao
import com.smartplan.app.data.local.db.dao.TaskDao
import com.smartplan.app.data.local.db.entity.ConversationEntity
import com.smartplan.app.data.local.db.entity.ProjectEntity
import com.smartplan.app.data.local.db.entity.TaskEntity

@Database(
    entities = [
        TaskEntity::class,
        ProjectEntity::class,
        ConversationEntity::class,
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class SmartPlanDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun projectDao(): ProjectDao
    abstract fun conversationDao(): ConversationDao
}

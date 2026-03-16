package com.smartplan.app.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey
    val id: String = "",
    val title: String = "New Conversation",
    val messagesJson: String = "[]",   // JSON array of Message objects
    val createdAt: Long = System.currentTimeMillis()
)

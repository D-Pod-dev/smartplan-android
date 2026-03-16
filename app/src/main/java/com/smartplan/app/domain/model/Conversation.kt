package com.smartplan.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Message(
    val role: String,   // "user" | "assistant"
    val content: String
)

@Serializable
data class Conversation(
    val id: String = "",
    val title: String = "New Conversation",
    val messages: List<Message> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

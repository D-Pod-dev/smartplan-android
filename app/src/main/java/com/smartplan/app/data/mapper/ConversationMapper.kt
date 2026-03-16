package com.smartplan.app.data.mapper

import com.smartplan.app.data.local.db.entity.ConversationEntity
import com.smartplan.app.domain.model.Conversation
import com.smartplan.app.domain.model.Message
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val convJson = Json { ignoreUnknownKeys = true }

fun ConversationEntity.toDomain(): Conversation = Conversation(
    id = id,
    title = title,
    messages = runCatching {
        convJson.decodeFromString<List<Message>>(messagesJson)
    }.getOrDefault(emptyList()),
    createdAt = createdAt
)

fun Conversation.toEntity(): ConversationEntity = ConversationEntity(
    id = id,
    title = title,
    messagesJson = convJson.encodeToString(messages),
    createdAt = createdAt
)

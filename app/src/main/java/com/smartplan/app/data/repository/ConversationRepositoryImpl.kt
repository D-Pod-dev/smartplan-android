package com.smartplan.app.data.repository

import com.smartplan.app.data.local.db.dao.ConversationDao
import com.smartplan.app.data.mapper.toDomain
import com.smartplan.app.data.mapper.toEntity
import com.smartplan.app.domain.model.Conversation
import com.smartplan.app.domain.repository.ConversationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConversationRepositoryImpl @Inject constructor(
    private val conversationDao: ConversationDao
) : ConversationRepository {

    override fun getAllConversations(): Flow<List<Conversation>> =
        conversationDao.getAllConversations().map { list -> list.map { it.toDomain() } }

    override suspend fun getConversationById(id: String): Conversation? =
        conversationDao.getConversationById(id)?.toDomain()

    override suspend fun insertConversation(conversation: Conversation) =
        conversationDao.insertConversation(conversation.toEntity())

    override suspend fun updateConversation(conversation: Conversation) =
        conversationDao.updateConversation(conversation.toEntity())

    override suspend fun deleteConversation(id: String) =
        conversationDao.deleteConversationById(id)
}

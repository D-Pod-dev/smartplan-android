package com.smartplan.app.domain.repository

import com.smartplan.app.domain.model.Conversation
import com.smartplan.app.domain.model.Message

interface AiRepository {
    /**
     * Send a message to the AI assistant via Supabase Edge Function.
     * Returns the assistant's reply message plus any action commands parsed from it.
     */
    suspend fun sendMessage(
        conversation: Conversation,
        userMessage: String,
        context: AiContext
    ): AiResponse
}

/**
 * Contextual information about the user's current state sent to the AI.
 */
data class AiContext(
    val today: String,                  // YYYY-MM-DD
    val todayTaskCount: Int,
    val completedTodayCount: Int,
    val activeProjectCount: Int
)

/**
 * Response from the AI Edge Function.
 */
data class AiResponse(
    val message: Message,               // The assistant reply to display
    val rawContent: String,             // Full raw text (may contain action JSON)
    val actions: List<AiAction> = emptyList()
)

/**
 * Structured action commands the AI can issue.
 */
sealed class AiAction {
    data class CreateTask(
        val title: String,
        val dueDate: String? = null,
        val dueTime: String? = null,
        val priority: String? = null,
        val timeAllocated: Int? = null,
        val tags: List<String> = emptyList(),
        val addToToday: Boolean = false
    ) : AiAction()

    data class UpdateTask(
        val id: Long,
        val title: String? = null,
        val dueDate: String? = null,
        val priority: String? = null
    ) : AiAction()

    data class DeleteTask(val id: Long) : AiAction()
    data class CompleteTask(val id: Long) : AiAction()
    data class AddToToday(val id: Long) : AiAction()
}

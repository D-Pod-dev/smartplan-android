package com.smartplan.app.presentation.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartplan.app.data.local.datastore.SmartPlanDataStore
import com.smartplan.app.domain.model.Conversation
import com.smartplan.app.domain.model.Message
import com.smartplan.app.domain.repository.AiContext
import com.smartplan.app.domain.repository.AiRepository
import com.smartplan.app.domain.repository.ConversationRepository
import com.smartplan.app.domain.repository.TaskRepository
import com.smartplan.app.domain.usecase.DateProvider
import com.smartplan.app.domain.usecase.ai.ExecuteAiActionsUseCase
import com.smartplan.app.domain.usecase.ai.UndoAction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class ChatUiState(
    val conversation: Conversation = Conversation(),
    val conversations: List<Conversation> = emptyList(),
    val conversationSearchQuery: String = "",
    val isLoading: Boolean = false,
    val inputText: String = "",
    val errorMessage: String? = null,
    val lastUndoAction: UndoAction? = null,     // Shown in snackbar
    val showConversationMenu: Boolean = false,
    val renameConversationId: String? = null,
    val renameConversationTitle: String = "",
    val deleteConversationId: String? = null
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val aiRepository: AiRepository,
    private val conversationRepository: ConversationRepository,
    private val taskRepository: TaskRepository,
    private val executeAiActions: ExecuteAiActionsUseCase,
    private val dataStore: SmartPlanDataStore,
    private val dateProvider: DateProvider
) : ViewModel() {

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            conversationRepository.getAllConversations().collect { conversations ->
                _state.update { it.copy(conversations = conversations) }
            }
        }

        viewModelScope.launch {
            dataStore.currentConversationId
                .distinctUntilChanged()
                .collect { id ->
                    val selected = id?.let { conversationRepository.getConversationById(it) }
                    if (selected != null) {
                        _state.update { it.copy(conversation = selected) }
                    } else {
                        val fallback = conversationRepository.getAllConversations().first().lastOrNull()
                        if (fallback != null) {
                            dataStore.setCurrentConversationId(fallback.id)
                            _state.update { it.copy(conversation = fallback) }
                        } else {
                            val newConv = createAndSelectNewConversation()
                            _state.update { it.copy(conversation = newConv) }
                        }
                    }
                }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Input
    // ─────────────────────────────────────────────────────────────────────────

    fun onInputChange(text: String) {
        _state.update { it.copy(inputText = text) }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Send message
    // ─────────────────────────────────────────────────────────────────────────

    fun sendMessage() {
        val text = _state.value.inputText.trim()
        if (text.isBlank() || _state.value.isLoading) return

        val userMessage = Message("user", text)
        val updatedConv = _state.value.conversation.copy(
            messages = _state.value.conversation.messages + userMessage
        )

        _state.update {
            it.copy(
                conversation = updatedConv,
                inputText = "",
                isLoading = true,
                errorMessage = null,
                lastUndoAction = null
            )
        }

        viewModelScope.launch {
            // Build context
            val today = dateProvider.today()
            val todayTasks = taskRepository.getTodayTasks(today).first()
            val completedCount = taskRepository.getCompletedCountForDate(today)
            val context = AiContext(
                today = today,
                todayTaskCount = todayTasks.size,
                completedTodayCount = completedCount,
                activeProjectCount = 0   // Could wire in project count if needed
            )

            val response = aiRepository.sendMessage(updatedConv, text, context)

            // Execute any actions the AI requested
            val actionResults = if (response.actions.isNotEmpty()) {
                executeAiActions(response.actions)
            } else emptyList()

            // If actions were executed, append a summary system message
            val finalMessages = buildList {
                addAll(updatedConv.messages)
                add(response.message)
                if (actionResults.isNotEmpty()) {
                    val summary = actionResults.joinToString("\n") { r ->
                        val prefix = if (r.success) "✓" else "✗"
                        "$prefix ${r.description}"
                    }
                    add(Message("system", summary))
                }
            }

            val finalConv = updatedConv.copy(
                messages = finalMessages,
                title = deriveTitleFromMessages(finalMessages)
            )

            conversationRepository.updateConversation(finalConv)

            _state.update {
                it.copy(
                    conversation = finalConv,
                    isLoading = false,
                    lastUndoAction = actionResults.lastOrNull { r -> r.undoAction != null }?.undoAction
                )
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Undo
    // ─────────────────────────────────────────────────────────────────────────

    fun undo() {
        val undoAction = _state.value.lastUndoAction ?: return
        _state.update { it.copy(lastUndoAction = null) }

        viewModelScope.launch {
            when (undoAction) {
                is UndoAction.DeleteCreatedTask -> {
                    taskRepository.deleteTask(undoAction.taskId)
                }
                is UndoAction.RestoreTask -> {
                    taskRepository.updateTask(undoAction.task)
                }
            }
        }
    }

    fun dismissUndo() {
        _state.update { it.copy(lastUndoAction = null) }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // New conversation
    // ─────────────────────────────────────────────────────────────────────────

    fun onRequestNewConversation() {
        viewModelScope.launch {
            val newConv = createAndSelectNewConversation()
            _state.update {
                it.copy(
                    conversation = newConv,
                    lastUndoAction = null,
                    errorMessage = null
                )
            }
        }
    }

    fun onOpenConversationMenu() {
        _state.update { it.copy(showConversationMenu = true, conversationSearchQuery = "") }
    }

    fun onDismissConversationMenu() {
        _state.update { it.copy(showConversationMenu = false, conversationSearchQuery = "") }
    }

    fun onConversationSearchQueryChange(query: String) {
        _state.update { it.copy(conversationSearchQuery = query) }
    }

    fun onSelectConversation(id: String) {
        viewModelScope.launch {
            val selected = conversationRepository.getConversationById(id) ?: return@launch
            dataStore.setCurrentConversationId(selected.id)
            _state.update {
                it.copy(
                    conversation = selected,
                    showConversationMenu = false,
                    renameConversationId = null,
                    deleteConversationId = null
                )
            }
        }
    }

    fun onRequestRenameConversation(id: String) {
        val conversation = _state.value.conversations.firstOrNull { it.id == id } ?: return
        _state.update {
            it.copy(
                renameConversationId = id,
                renameConversationTitle = conversation.title
            )
        }
    }

    fun onRenameConversationTitleChange(value: String) {
        _state.update { it.copy(renameConversationTitle = value) }
    }

    fun onDismissRenameConversation() {
        _state.update {
            it.copy(
                renameConversationId = null,
                renameConversationTitle = ""
            )
        }
    }

    fun onConfirmRenameConversation() {
        val id = _state.value.renameConversationId ?: return
        val newTitle = _state.value.renameConversationTitle.trim()
        if (newTitle.isBlank()) return

        viewModelScope.launch {
            val conversation = conversationRepository.getConversationById(id) ?: return@launch
            val updated = conversation.copy(title = newTitle)
            conversationRepository.updateConversation(updated)

            _state.update {
                it.copy(
                    conversation = if (it.conversation.id == updated.id) updated else it.conversation,
                    renameConversationId = null,
                    renameConversationTitle = ""
                )
            }
        }
    }

    fun onRequestDeleteConversation(id: String) {
        _state.update { it.copy(deleteConversationId = id) }
    }

    fun onDismissDeleteConversation() {
        _state.update { it.copy(deleteConversationId = null) }
    }

    fun onConfirmDeleteConversation() {
        val id = _state.value.deleteConversationId ?: return

        viewModelScope.launch {
            conversationRepository.deleteConversation(id)

            val remaining = conversationRepository.getAllConversations().first()
            val replacement = when {
                remaining.isEmpty() -> createAndSelectNewConversation()
                _state.value.conversation.id == id -> remaining.last()
                else -> null
            }

            if (replacement != null) {
                dataStore.setCurrentConversationId(replacement.id)
            }

            _state.update {
                it.copy(
                    conversation = replacement ?: it.conversation,
                    deleteConversationId = null
                )
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private fun deriveTitleFromMessages(messages: List<Message>): String {
        val firstUser = messages.firstOrNull { it.role == "user" }?.content ?: return "New Conversation"
        return if (firstUser.length > 40) firstUser.take(40) + "…" else firstUser
    }

    private suspend fun createAndSelectNewConversation(): Conversation {
        val newConv = Conversation(
            id = UUID.randomUUID().toString(),
            title = "New Conversation"
        )
        conversationRepository.insertConversation(newConv)
        dataStore.setCurrentConversationId(newConv.id)
        return newConv
    }
}

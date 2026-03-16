package com.smartplan.app.presentation.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mikepenz.markdown.m3.Markdown
import com.smartplan.app.domain.model.Message
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    launchNewConversationOnEntry: Boolean = false,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val visibleConversations = remember(state.conversations, state.conversationSearchQuery) {
        val normalizedQuery = state.conversationSearchQuery.trim()
        val baseList = state.conversations.filterNot {
            it.title == "New Conversation" && it.messages.isEmpty()
        }
        if (normalizedQuery.isBlank()) {
            baseList
        } else {
            baseList.filter { it.title.contains(normalizedQuery, ignoreCase = true) }
        }
    }

    LaunchedEffect(launchNewConversationOnEntry) {
        if (launchNewConversationOnEntry) {
            viewModel.onRequestNewConversation()
        }
    }

    // Scroll to bottom when new messages arrive
    val messages = state.conversation.messages
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    // Undo snackbar
    val undoAction = state.lastUndoAction
    LaunchedEffect(undoAction) {
        if (undoAction != null) {
            val result = snackbarHostState.showSnackbar(
                message = "Action applied",
                actionLabel = "Undo",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undo()
            } else {
                viewModel.dismissUndo()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("AI Assistant", style = MaterialTheme.typography.titleMedium)
                        if (state.conversation.title != "New Conversation") {
                            Text(
                                state.conversation.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::onOpenConversationMenu) {
                        Icon(Icons.Filled.History, contentDescription = "Conversations")
                    }
                    IconButton(onClick = viewModel::onRequestNewConversation) {
                        Icon(Icons.Filled.Add, contentDescription = "New conversation")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            ChatInputBar(
                text = state.inputText,
                onTextChange = viewModel::onInputChange,
                onSend = viewModel::sendMessage,
                isLoading = state.isLoading
            )
        }
    ) { padding ->
        if (messages.isEmpty()) {
            EmptyChat(modifier = Modifier.padding(padding))
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(messages, key = { index, _ -> index }) { _, message ->
                    MessageBubble(message = message)
                }
                if (state.isLoading) {
                    item {
                        TypingIndicator()
                    }
                }
            }
        }
    }

    if (state.showConversationMenu) {
        AlertDialog(
            onDismissRequest = viewModel::onDismissConversationMenu,
            title = { Text("Conversations") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.conversationSearchQuery,
                        onValueChange = viewModel::onConversationSearchQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search conversations") },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (state.conversationSearchQuery.isNotBlank()) {
                                IconButton(onClick = { viewModel.onConversationSearchQueryChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true
                    )

                    if (visibleConversations.isEmpty()) {
                        Text("No conversations found.")
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val list = visibleConversations.sortedByDescending { it.createdAt }
                            itemsIndexed(list, key = { _, item -> item.id }) { _, conversation ->
                                val isCurrent = conversation.id == state.conversation.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            else Color.Transparent
                                        )
                                        .border(
                                            width = if (isCurrent) 1.dp else 0.dp,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = { viewModel.onSelectConversation(conversation.id) },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                    ) {
                                        Text(
                                            text = conversation.title,
                                            maxLines = 1,
                                            modifier = Modifier.fillMaxWidth(),
                                            textAlign = TextAlign.Start
                                        )
                                    }
                                    CompactRowIconButton(
                                        icon = Icons.Filled.Edit,
                                        contentDescription = "Rename",
                                        onClick = { viewModel.onRequestRenameConversation(conversation.id) }
                                    )
                                    CompactRowIconButton(
                                        icon = Icons.Filled.Delete,
                                        contentDescription = "Delete",
                                        onClick = { viewModel.onRequestDeleteConversation(conversation.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::onDismissConversationMenu) { Text("Done") }
            }
        )
    }

    if (state.renameConversationId != null) {
        AlertDialog(
            onDismissRequest = viewModel::onDismissRenameConversation,
            title = { Text("Rename Conversation") },
            text = {
                OutlinedTextField(
                    value = state.renameConversationTitle,
                    onValueChange = viewModel::onRenameConversationTitleChange,
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::onConfirmRenameConversation,
                    enabled = state.renameConversationTitle.trim().isNotBlank()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::onDismissRenameConversation) { Text("Cancel") }
            }
        )
    }

    if (state.deleteConversationId != null) {
        AlertDialog(
            onDismissRequest = viewModel::onDismissDeleteConversation,
            title = { Text("Delete Conversation") },
            text = { Text("Delete this conversation? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = viewModel::onConfirmDeleteConversation) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::onDismissDeleteConversation) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CompactRowIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(32.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(16.dp)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Message bubble
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun MessageBubble(message: Message) {
    val isUser = message.role == "user"
    val isSystem = message.role == "system"

    when {
        isSystem -> {
            // System messages (action summaries) — centered, muted
            Box(
                Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
        isUser -> {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 280.dp)
                        .clip(
                            RoundedCornerShape(
                                topStart = 16.dp, topEnd = 4.dp,
                                bottomStart = 16.dp, bottomEnd = 16.dp
                            )
                        )
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(12.dp)
                ) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
        else -> {
            // Assistant message — left aligned with markdown rendering
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 300.dp)
                        .clip(
                            RoundedCornerShape(
                                topStart = 4.dp, topEnd = 16.dp,
                                bottomStart = 16.dp, bottomEnd = 16.dp
                            )
                        )
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(12.dp)
                ) {
                    Markdown(
                        content = message.content,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Typing indicator (three animated dots)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun TypingIndicator() {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .clip(
                    RoundedCornerShape(
                        topStart = 4.dp, topEnd = 16.dp,
                        bottomStart = 16.dp, bottomEnd = 16.dp
                    )
                )
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Input bar
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ChatInputBar(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    isLoading: Boolean
) {
    Surface(
        tonalElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask me anything…") },
                maxLines = 5,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                shape = RoundedCornerShape(24.dp)
            )
            FilledIconButton(
                onClick = onSend,
                enabled = text.isNotBlank() && !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Empty state
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun EmptyChat(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(
                Icons.Filled.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                "AI Assistant",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Ask me to create tasks, plan your day, or help you prioritize your work.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))

            // Suggestion chips
            listOf(
                "Plan my day",
                "What should I focus on?",
                "Create a task for tomorrow"
            ).forEach { suggestion ->
                SuggestionChip(
                    onClick = {},   // Tapping a suggestion just pre-fills input (wired in screen)
                    label = { Text(suggestion) }
                )
            }
        }
    }
}

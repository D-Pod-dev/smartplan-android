package com.smartplan.app.data.repository

import com.smartplan.app.BuildConfig
import com.smartplan.app.domain.model.Conversation
import com.smartplan.app.domain.model.Message
import com.smartplan.app.domain.repository.AiAction
import com.smartplan.app.domain.repository.AiContext
import com.smartplan.app.domain.repository.AiRepository
import com.smartplan.app.domain.repository.AiResponse
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class ChatMessage(
    val role: String,
    val content: String
)

@Serializable
private data class ChatResponse(
    val reply: String,
    val actions: JsonArray? = null
)

@Serializable
private data class GroqRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val temperature: Double = 0.3
)

@Serializable
private data class GroqResponse(
    val choices: List<GroqChoice> = emptyList()
)

@Serializable
private data class GroqChoice(
    val message: GroqMessage? = null
)

@Serializable
private data class GroqMessage(
    val content: String? = null
)

@Serializable
private data class GroqErrorEnvelope(
    val error: GroqErrorBody? = null
)

@Serializable
private data class GroqErrorBody(
    val message: String? = null
)

@Singleton
class AiRepositoryImpl @Inject constructor(
) : AiRepository {

    private val groqHttpClient = HttpClient(Android) {
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 30_000
        }
    }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val groqUrl = "https://api.groq.com/openai/v1/chat/completions"

    private val systemPrompt = """
You are SmartPlan AI, a productivity assistant.

Always respond as valid JSON with this exact shape:
{
  "reply": "string",
  "actions": []
}

Rules:
- Keep reply concise and practical.
- actions must be an array.
- If no action is needed, return actions as [].
- Allowed action types: create_task, update_task, delete_task, complete_task, add_to_today.
- For create_task fields, use keys: title, due_date, due_time, priority, time_allocated, tags, add_to_today.
- Never include markdown fences.
""".trimIndent()

    override suspend fun sendMessage(
        conversation: Conversation,
        userMessage: String,
        context: AiContext
    ): AiResponse {
        val apiKey = BuildConfig.GROQ_API_KEY
        if (apiKey.isBlank()) {
            return AiResponse(
                message = Message(
                    "assistant",
                    "Groq is not configured yet. Add GROQ_API_KEY to local.properties and rebuild the app."
                ),
                rawContent = ""
            )
        }

        if (apiKey.startsWith("VITE_")) {
            return AiResponse(
                message = Message(
                    "assistant",
                    "GROQ_API_KEY looks invalid. Use only the raw key value (starts with gsk_), not a variable name like VITE_GROQ_API_KEY..."
                ),
                rawContent = ""
            )
        }

        val messages = listOf(ChatMessage("system", systemPrompt)) +
            (conversation.messages + Message("user", userMessage))
            .map { ChatMessage(it.role, it.content) }

        val contextMessage = ChatMessage(
            role = "system",
            content = """
Context:
- today: ${context.today}
- today_task_count: ${context.todayTaskCount}
- completed_today_count: ${context.completedTodayCount}
- active_project_count: ${context.activeProjectCount}
""".trimIndent()
        )

        val requestBody = GroqRequest(
            model = BuildConfig.GROQ_MODEL.ifBlank { "llama-3.3-70b-versatile" },
            messages = messages + contextMessage
        )

        return try {
            val response = groqHttpClient.post(groqUrl) {
                header(HttpHeaders.Authorization, "Bearer $apiKey")
                contentType(ContentType.Application.Json)
                setBody(
                    json.encodeToString(
                        GroqRequest.serializer(),
                        requestBody
                    )
                )
            }
            val bodyText = response.bodyAsText()

            if (!response.status.isSuccess()) {
                val apiError = parseGroqApiError(bodyText)
                return AiResponse(
                    message = Message(
                        "assistant",
                        "Groq API error (${response.status.value}): $apiError"
                    ),
                    rawContent = bodyText
                )
            }

            val groqResponse = json.decodeFromString(GroqResponse.serializer(), bodyText)
            val modelContent = groqResponse.choices.firstOrNull()?.message?.content?.trim().orEmpty()

            if (modelContent.isBlank()) {
                return AiResponse(
                    message = Message(
                        "assistant",
                        "Groq returned an empty response. Check GROQ_MODEL and API key permissions."
                    ),
                    rawContent = bodyText
                )
            }

            val parsed = parseAssistantJson(modelContent)
            val actions = parseActions(parsed.actions)

            AiResponse(
                message = Message("assistant", parsed.reply.trim()),
                rawContent = modelContent,
                actions = actions
            )
        } catch (e: Exception) {
            // Return a graceful error message so the chat doesn't crash
            AiResponse(
                message = Message(
                    "assistant",
                    "Sorry, I couldn't connect right now. Please check your internet connection and try again.\n\n_Error: ${e.message}_"
                ),
                rawContent = ""
            )
        }
    }

    private fun parseGroqApiError(bodyText: String): String {
        return runCatching {
            json.decodeFromString(GroqErrorEnvelope.serializer(), bodyText).error?.message
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: bodyText.take(500)
    }

    private fun parseAssistantJson(content: String): ChatResponse {
        if (content.isBlank()) return ChatResponse(reply = "I couldn't generate a response.")

        return runCatching {
            json.decodeFromString(ChatResponse.serializer(), content)
        }.getOrElse {
            val extractedJson = """\{[\s\S]*\}""".toRegex().find(content)?.value
            if (extractedJson != null) {
                runCatching {
                    json.decodeFromString(ChatResponse.serializer(), extractedJson)
                }.getOrElse { ChatResponse(reply = content) }
            } else {
                ChatResponse(reply = content)
            }
        }
    }

    private fun parseActions(actionsArray: JsonArray?): List<AiAction> {
        if (actionsArray == null) return emptyList()
        val result = mutableListOf<AiAction>()
        for (element in actionsArray) {
            val obj = element.jsonObject
            val type = obj["type"]?.jsonPrimitive?.content ?: continue
            when (type) {
                "create_task" -> result.add(
                    AiAction.CreateTask(
                        title = obj["title"]?.jsonPrimitive?.content ?: continue,
                        dueDate = obj["due_date"]?.jsonPrimitive?.contentOrNull,
                        dueTime = obj["due_time"]?.jsonPrimitive?.contentOrNull,
                        priority = obj["priority"]?.jsonPrimitive?.contentOrNull,
                        timeAllocated = obj["time_allocated"]?.jsonPrimitive?.intOrNull,
                        tags = obj["tags"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList(),
                        addToToday = obj["add_to_today"]?.jsonPrimitive?.booleanOrNull ?: false
                    )
                )
                "update_task" -> result.add(
                    AiAction.UpdateTask(
                        id = obj["id"]?.jsonPrimitive?.long ?: continue,
                        title = obj["title"]?.jsonPrimitive?.contentOrNull,
                        dueDate = obj["due_date"]?.jsonPrimitive?.contentOrNull,
                        priority = obj["priority"]?.jsonPrimitive?.contentOrNull
                    )
                )
                "delete_task" -> result.add(
                    AiAction.DeleteTask(id = obj["id"]?.jsonPrimitive?.long ?: continue)
                )
                "complete_task" -> result.add(
                    AiAction.CompleteTask(id = obj["id"]?.jsonPrimitive?.long ?: continue)
                )
                "add_to_today" -> result.add(
                    AiAction.AddToToday(id = obj["id"]?.jsonPrimitive?.long ?: continue)
                )
            }
        }
        return result
    }
}

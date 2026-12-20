package com.example.data.remote

import com.example.data.local.MemoryEntity
import com.example.data.local.MessageEntity
import com.example.data.model.AppLanguage
import com.example.data.model.ConnectionMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class ProcessedStreamState(
    val visibleText: String,
    val suggestedMemory: String? = null,
    val completed: Boolean = false,
    val error: OpenRouterError? = null
)

/**
 * High-level backend orchestration service for ZHUREK AI.
 *
 * Responsibilities:
 * - Constructs multilingual system instructions (Kazakh, Russian, English)
 * - Injects user-approved AI Memory items as grounded conversation context
 * - Tunes coding output formatting for syntax-highlighted Kotlin, Python, JS, HTML, CSS blocks
 * - Extracts optional user-approved memory suggestions cleanly from streamed output
 */
class OpenRouterBackendService(
    private val apiClient: OpenRouterApiClient
) {
    private val memoryTagRegex = Regex("""\[\[MEMORY:\s*(.+?)\s*\]\]""", RegexOption.DOT_MATCHES_ALL)

    fun connectionMode(): ConnectionMode = apiClient.connectionMode()

    fun isConfigured(): Boolean = apiClient.isConfigured()

    fun streamReply(
        modelId: String,
        history: List<MessageEntity>,
        language: AppLanguage,
        memories: List<MemoryEntity>,
        memoryEnabled: Boolean,
        autoSuggestMemory: Boolean,
        codingBoost: Boolean = false,
        voiceMode: Boolean = false
    ): Flow<ProcessedStreamState> {
        val systemPrompt = buildSystemPrompt(
            language = language,
            memories = memories,
            memoryEnabled = memoryEnabled,
            autoSuggestMemory = autoSuggestMemory,
            codingBoost = codingBoost,
            voiceMode = voiceMode
        )

        val payload = buildList {
            add(ChatPayloadMessage(role = "system", content = systemPrompt))
            history
                .filter { !it.isError && it.content.isNotBlank() && (it.role == "user" || it.role == "assistant") }
                .takeLast(20)
                .forEach { msg ->
                    add(ChatPayloadMessage(role = msg.role, content = msg.content))
                }
        }

        val buffer = StringBuilder()

        return apiClient.streamChatCompletion(
            modelId = modelId,
            messages = payload,
            temperature = if (codingBoost) 0.35 else 0.7
        ).map { event ->
            when (event) {
                is StreamEvent.Delta -> {
                    buffer.append(event.text)
                    val parsed = extractVisibleAndMemory(buffer.toString())
                    ProcessedStreamState(
                        visibleText = parsed.first,
                        suggestedMemory = parsed.second
                    )
                }
                is StreamEvent.Completed -> {
                    val parsed = extractVisibleAndMemory(buffer.toString())
                    ProcessedStreamState(
                        visibleText = parsed.first,
                        suggestedMemory = parsed.second,
                        completed = true
                    )
                }
                is StreamEvent.Failure -> {
                    val parsed = extractVisibleAndMemory(buffer.toString())
                    ProcessedStreamState(
                        visibleText = parsed.first,
                        suggestedMemory = parsed.second,
                        error = event.error
                    )
                }
            }
        }
    }

    suspend fun generateImage(prompt: String, styleTag: String, modelId: String): Result<GeneratedImageResult> {
        val styledPrompt = if (styleTag.isBlank() || styleTag.equals("Auto", ignoreCase = true)) {
            prompt.trim()
        } else {
            "${prompt.trim()}, $styleTag style, high detail, balanced composition"
        }
        return apiClient.generateImage(prompt = styledPrompt, modelId = modelId)
    }

    fun buildTitleFromMessage(firstUserMessage: String): String {
        val clean = firstUserMessage.trim().replace(Regex("\\s+"), " ")
        return if (clean.length <= 36) clean else clean.take(35).trimEnd() + "…"
    }

    private fun buildSystemPrompt(
        language: AppLanguage,
        memories: List<MemoryEntity>,
        memoryEnabled: Boolean,
        autoSuggestMemory: Boolean,
        codingBoost: Boolean,
        voiceMode: Boolean
    ): String = buildString {
        appendLine("You are ZHUREK AI, a refined, empathetic, and technically brilliant multilingual AI assistant.")
        appendLine(language.systemPromptDirective)
        appendLine("Be warm, clear, structured, and concise. Avoid unnecessary filler.")

        if (codingBoost) {
            appendLine("The user is focused on software engineering. Provide clean, production-ready code inside triple-backtick fenced blocks specifying the exact language (python, javascript, html, css, or kotlin).")
        } else {
            appendLine("When providing code in Python, JavaScript, HTML, CSS, or Kotlin, always format it inside fenced markdown code blocks with the language tag.")
        }

        if (voiceMode) {
            appendLine("This is a live spoken voice conversation. Keep answers natural, conversational, and concise (2 to 4 sentences) with no heavy markdown tables or raw URLs.")
        }

        if (memoryEnabled && memories.isNotEmpty()) {
            appendLine()
            appendLine("User-approved persistent memory context (use naturally when relevant):")
            memories.take(25).forEach { mem ->
                appendLine("- [${mem.category}] ${mem.content}")
            }
        }

        if (memoryEnabled && autoSuggestMemory) {
            appendLine()
            appendLine("If the user shares a durable personal fact, name, goal, preferred language, or coding preference worth remembering for future chats, append ONE tag at the very end of your response in this exact format: [[MEMORY: short factual sentence in the user's language]]. Do not mention the tag in your prose.")
        }
    }

    private fun extractVisibleAndMemory(raw: String): Pair<String, String?> {
        val match = memoryTagRegex.find(raw)
        val suggestion = match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }

        // Strip completed tag AND suppress partial opening "[[MEMORY:" while streaming
        var visible = raw.replace(memoryTagRegex, "").trimEnd()
        val partialStart = visible.indexOf("[[MEMORY:")
        if (partialStart >= 0) {
            visible = visible.substring(0, partialStart).trimEnd()
        } else if (visible.endsWith("[[") || visible.endsWith("[[M") || visible.endsWith("[[ME") || visible.endsWith("[[MEM")) {
            visible = visible.substringBeforeLast("[[").trimEnd()
        }
        return visible to suggestion
    }
}

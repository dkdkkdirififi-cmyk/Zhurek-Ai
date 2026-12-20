package com.example.data.model

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val shortLabel: String,
    val bcp47: String,
    val systemPromptDirective: String
) {
    KAZAKH(
        code = "kk",
        nativeLabel = "Қазақша",
        shortLabel = "ҚАЗ",
        bcp47 = "kk-KZ",
        systemPromptDirective = "Respond fluently, naturally, and accurately in Kazakh (қазақ тілі) unless the user explicitly asks for another language."
    ),
    RUSSIAN(
        code = "ru",
        nativeLabel = "Русский",
        shortLabel = "РУС",
        bcp47 = "ru-RU",
        systemPromptDirective = "Respond fluently, naturally, and accurately in Russian (русский язык) unless the user explicitly asks for another language."
    ),
    ENGLISH(
        code = "en",
        nativeLabel = "English",
        shortLabel = "ENG",
        bcp47 = "en-US",
        systemPromptDirective = "Respond fluently, naturally, and accurately in English unless the user explicitly asks for another language."
    );

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

data class ModelOption(
    val id: String,
    val displayName: String,
    val provider: String,
    val badge: String,
    val supportsVision: Boolean = false,
    val supportsCoding: Boolean = true
)

object ZhurekModels {
    val chatModels: List<ModelOption> = listOf(
        ModelOption(
            id = "openai/gpt-4o-mini",
            displayName = "GPT-4o Mini",
            provider = "OpenAI",
            badge = "Fast",
            supportsVision = true
        ),
        ModelOption(
            id = "google/gemini-2.5-flash",
            displayName = "Gemini 2.5 Flash",
            provider = "Google",
            badge = "Multilingual",
            supportsVision = true
        ),
        ModelOption(
            id = "anthropic/claude-3.5-sonnet",
            displayName = "Claude 3.5 Sonnet",
            provider = "Anthropic",
            badge = "Coding"
        ),
        ModelOption(
            id = "deepseek/deepseek-chat-v3-0324",
            displayName = "DeepSeek V3",
            provider = "DeepSeek",
            badge = "Reasoning"
        ),
        ModelOption(
            id = "meta-llama/llama-3.3-70b-instruct",
            displayName = "Llama 3.3 70B",
            provider = "Meta",
            badge = "Open"
        )
    )

    const val DEFAULT_CHAT_MODEL = "openai/gpt-4o-mini"
    const val DEFAULT_IMAGE_MODEL = "google/gemini-2.5-flash-image-preview"
    const val OPENROUTER_BASE_URL = "https://openrouter.ai/api/v1"

    val imageModels: List<ModelOption> = listOf(
        ModelOption(
            id = "google/gemini-2.5-flash-image-preview",
            displayName = "Gemini Image Flash",
            provider = "Google",
            badge = "Recommended",
            supportsVision = true,
            supportsCoding = false
        ),
        ModelOption(
            id = "openai/gpt-5-image-mini",
            displayName = "GPT Image Mini",
            provider = "OpenAI",
            badge = "Creative",
            supportsVision = true,
            supportsCoding = false
        )
    )
}

enum class ConnectionMode {
    BACKEND_PROXY,
    DIRECT_SECRET,
    UNCONFIGURED
}

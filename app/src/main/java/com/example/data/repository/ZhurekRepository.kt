package com.example.data.repository

import android.content.Context
import com.example.data.local.ConversationEntity
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.MessageEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.UserPreferences
import com.example.data.local.ZhurekDatabase
import com.example.data.model.AppLanguage
import com.example.data.model.ConnectionMode
import com.example.data.remote.OpenRouterBackendService
import com.example.data.remote.ProcessedStreamState
import com.example.util.ImageSaver
import kotlinx.coroutines.flow.Flow

class ZhurekRepository(
    private val context: Context,
    private val database: ZhurekDatabase,
    private val preferencesManager: PreferencesManager,
    private val backendService: OpenRouterBackendService
) {
    private val conversationDao = database.conversationDao()
    private val messageDao = database.messageDao()
    private val memoryDao = database.memoryDao()
    private val imageDao = database.generatedImageDao()

    val conversations: Flow<List<ConversationEntity>> = conversationDao.observeAll()
    val memories: Flow<List<MemoryEntity>> = memoryDao.observeAll()
    val generatedImages: Flow<List<GeneratedImageEntity>> = imageDao.observeAll()
    val preferences: Flow<UserPreferences> = preferencesManager.preferencesFlow

    fun connectionMode(): ConnectionMode = backendService.connectionMode()

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> =
        messageDao.observeForConversation(conversationId)

    suspend fun createConversation(
        title: String,
        language: AppLanguage,
        modelId: String
    ): Long {
        return conversationDao.insert(
            ConversationEntity(
                title = title.ifBlank { "New chat" },
                languageCode = language.code,
                modelId = modelId
            )
        )
    }

    suspend fun renameConversation(id: Long, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isNotEmpty()) {
            conversationDao.rename(id, clean)
        }
    }

    suspend fun deleteConversation(id: Long) {
        conversationDao.deleteById(id)
    }

    suspend fun insertMessage(
        conversationId: Long,
        role: String,
        content: String,
        modelId: String? = null,
        isError: Boolean = false
    ): Long {
        conversationDao.touch(conversationId)
        return messageDao.insert(
            MessageEntity(
                conversationId = conversationId,
                role = role,
                content = content,
                modelId = modelId,
                isError = isError
            )
        )
    }

    suspend fun updateMessageContent(
        messageId: Long,
        content: String,
        suggestedMemory: String?,
        isError: Boolean
    ) {
        messageDao.updateContent(messageId, content, suggestedMemory, isError)
    }

    suspend fun listMessages(conversationId: Long): List<MessageEntity> =
        messageDao.listForConversation(conversationId)

    suspend fun listMemories(): List<MemoryEntity> = memoryDao.listAll()

    suspend fun addMemory(
        content: String,
        category: String = "Preference",
        source: String = "Manual"
    ): Long {
        val now = System.currentTimeMillis()
        return memoryDao.insert(
            MemoryEntity(
                content = content.trim(),
                category = category,
                source = source,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateMemory(memory: MemoryEntity, newContent: String, newCategory: String) {
        memoryDao.update(
            memory.copy(
                content = newContent.trim(),
                category = newCategory,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteMemory(id: Long) = memoryDao.deleteById(id)

    suspend fun clearAllMemories() = memoryDao.deleteAll()

    suspend fun approveSuggestedMemory(messageId: Long, memoryText: String) {
        messageDao.markMemoryApproved(messageId)
        addMemory(content = memoryText, category = "Preference", source = "Chat")
    }

    suspend fun dismissSuggestedMemory(messageId: Long) {
        messageDao.markMemoryDismissed(messageId)
    }

    fun streamAssistantReply(
        modelId: String,
        history: List<MessageEntity>,
        language: AppLanguage,
        memories: List<MemoryEntity>,
        memoryEnabled: Boolean,
        autoSuggestMemory: Boolean,
        codingBoost: Boolean,
        voiceMode: Boolean
    ): Flow<ProcessedStreamState> = backendService.streamReply(
        modelId = modelId,
        history = history,
        language = language,
        memories = memories,
        memoryEnabled = memoryEnabled,
        autoSuggestMemory = autoSuggestMemory,
        codingBoost = codingBoost,
        voiceMode = voiceMode
    )

    fun buildChatTitle(firstMessage: String): String =
        backendService.buildTitleFromMessage(firstMessage)

    suspend fun generateAndStoreImage(
        prompt: String,
        styleTag: String,
        modelId: String
    ): Result<GeneratedImageEntity> {
        val result = backendService.generateImage(prompt = prompt, styleTag = styleTag, modelId = modelId)
        return result.mapCatching { payload ->
            val storedPath = ImageSaver.cacheGeneratedImage(context, payload)
            val entity = GeneratedImageEntity(
                prompt = prompt.trim(),
                styleTag = styleTag,
                modelId = modelId,
                localFilePath = storedPath
            )
            val id = imageDao.insert(entity)
            entity.copy(id = id)
        }
    }

    suspend fun saveImageToDeviceGallery(image: GeneratedImageEntity): Result<String> {
        return ImageSaver.saveToGallery(context, image.localFilePath).onSuccess {
            imageDao.markSaved(image.id)
        }
    }

    suspend fun deleteGeneratedImage(image: GeneratedImageEntity) {
        ImageSaver.deleteLocalCache(image.localFilePath)
        imageDao.deleteById(image.id)
    }

    suspend fun setModel(modelId: String) = preferencesManager.setModel(modelId)
    suspend fun setImageModel(modelId: String) = preferencesManager.setImageModel(modelId)
    suspend fun setLanguage(language: AppLanguage) = preferencesManager.setLanguage(language)
    suspend fun setDarkTheme(enabled: Boolean) = preferencesManager.setDarkTheme(enabled)
    suspend fun setMemoryEnabled(enabled: Boolean) = preferencesManager.setMemoryEnabled(enabled)
    suspend fun setAutoSuggestMemory(enabled: Boolean) = preferencesManager.setAutoSuggestMemory(enabled)
    suspend fun setAutoSpeakReplies(enabled: Boolean) = preferencesManager.setAutoSpeakReplies(enabled)
    suspend fun setSpeechRate(rate: Float) = preferencesManager.setSpeechRate(rate)
}

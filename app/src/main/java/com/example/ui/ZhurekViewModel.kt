package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ConversationEntity
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.MessageEntity
import com.example.data.local.UserPreferences
import com.example.data.model.AppLanguage
import com.example.data.model.ConnectionMode
import com.example.data.model.LocalizedCopy
import com.example.data.model.LocalizedStrings
import com.example.data.remote.OpenRouterError
import com.example.data.repository.ZhurekRepository
import com.example.util.VoiceController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VoiceUiState(
    val isThinking: Boolean = false,
    val lastUserUtterance: String = "",
    val lastAssistantReply: String = "",
    val errorText: String? = null
)

class ZhurekViewModel(
    private val repository: ZhurekRepository,
    val voiceController: VoiceController
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val conversations: StateFlow<List<ConversationEntity>> = repository.conversations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryEntity>> = repository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val generatedImages: StateFlow<List<GeneratedImageEntity>> = repository.generatedImages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<List<MessageEntity>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList())
            else repository.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming: StateFlow<Boolean> = _isStreaming.asStateFlow()

    private val _streamingMessageId = MutableStateFlow<Long?>(null)
    val streamingMessageId: StateFlow<Long?> = _streamingMessageId.asStateFlow()

    private val _codingModeEnabled = MutableStateFlow(false)
    val codingModeEnabled: StateFlow<Boolean> = _codingModeEnabled.asStateFlow()

    private val _isGeneratingImage = MutableStateFlow(false)
    val isGeneratingImage: StateFlow<Boolean> = _isGeneratingImage.asStateFlow()

    private val _imageError = MutableStateFlow<String?>(null)
    val imageError: StateFlow<String?> = _imageError.asStateFlow()

    private val _voiceUiState = MutableStateFlow(VoiceUiState())
    val voiceUiState: StateFlow<VoiceUiState> = _voiceUiState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var streamJob: Job? = null
    private var voiceStreamJob: Job? = null

    val connectionMode: ConnectionMode
        get() = repository.connectionMode()

    fun copyForCurrentLanguage(): LocalizedCopy =
        LocalizedStrings.forLanguage(preferences.value.language)

    fun startNewChat() {
        stopStreaming()
        _activeConversationId.value = null
    }

    fun selectConversation(conversationId: Long) {
        if (_activeConversationId.value != conversationId) {
            stopStreaming()
            _activeConversationId.value = conversationId
        }
    }

    fun renameConversation(id: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameConversation(id, newTitle)
        }
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            if (_activeConversationId.value == id) {
                stopStreaming()
                _activeConversationId.value = null
            }
            repository.deleteConversation(id)
        }
    }

    fun toggleCodingMode() {
        _codingModeEnabled.value = !_codingModeEnabled.value
    }

    fun sendMessage(rawText: String, speakReplyAfter: Boolean = false) {
        val text = rawText.trim()
        if (text.isEmpty() || _isStreaming.value) return

        val prefs = preferences.value
        val copy = LocalizedStrings.forLanguage(prefs.language)
        _isStreaming.value = true

        viewModelScope.launch {
            val convId = try {
                _activeConversationId.value ?: run {
                    val created = repository.createConversation(
                        title = repository.buildChatTitle(text),
                        language = prefs.language,
                        modelId = prefs.selectedModelId
                    )
                    _activeConversationId.value = created
                    created
                }
            } catch (e: CancellationException) {
                _isStreaming.value = false
                throw e
            } catch (_: Exception) {
                _isStreaming.value = false
                _snackbarEvents.tryEmit(copy.errorGeneric)
                return@launch
            }

            repository.insertMessage(
                conversationId = convId,
                role = "user",
                content = text
            )

            val assistantPlaceholderId = repository.insertMessage(
                conversationId = convId,
                role = "assistant",
                content = "",
                modelId = prefs.selectedModelId
            )

            _streamingMessageId.value = assistantPlaceholderId

            val historySnapshot = repository.listMessages(convId)
                .filter { it.id != assistantPlaceholderId }
            val currentMemories = repository.listMemories()

            var lastText = ""
            var lastMemorySuggestion: String? = null
            var encounteredError = false

            streamJob?.cancel()
            streamJob = viewModelScope.launch {
                try {
                    repository.streamAssistantReply(
                        modelId = prefs.selectedModelId,
                        history = historySnapshot,
                        language = prefs.language,
                        memories = currentMemories,
                        memoryEnabled = prefs.memoryEnabled,
                        autoSuggestMemory = prefs.autoSuggestMemory,
                        codingBoost = _codingModeEnabled.value,
                        voiceMode = false
                    ).collect { state ->
                        if (state.error != null) {
                            encounteredError = true
                            val errText = localizeError(state.error, copy)
                            val finalContent = if (state.visibleText.isBlank()) errText
                            else "${state.visibleText}\n\n$errText"
                            repository.updateMessageContent(
                                messageId = assistantPlaceholderId,
                                content = finalContent,
                                suggestedMemory = state.suggestedMemory,
                                isError = state.visibleText.isBlank()
                            )
                            _snackbarEvents.tryEmit(errText)
                        } else {
                            lastText = state.visibleText
                            lastMemorySuggestion = state.suggestedMemory
                            repository.updateMessageContent(
                                messageId = assistantPlaceholderId,
                                content = lastText,
                                suggestedMemory = lastMemorySuggestion,
                                isError = false
                            )
                        }
                    }

                    if (!encounteredError && (speakReplyAfter || prefs.autoSpeakReplies) && lastText.isNotBlank()) {
                        voiceController.speak(
                            text = lastText,
                            language = prefs.language,
                            speechRate = prefs.speechRate,
                            messageId = assistantPlaceholderId
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    encounteredError = true
                    repository.updateMessageContent(
                        messageId = assistantPlaceholderId,
                        content = copy.errorGeneric,
                        suggestedMemory = null,
                        isError = true
                    )
                    _snackbarEvents.tryEmit(copy.errorGeneric)
                } finally {
                    _isStreaming.value = false
                    _streamingMessageId.value = null
                }
            }
        }
    }

    fun stopStreaming() {
        streamJob?.cancel()
        streamJob = null
        _isStreaming.value = false
        _streamingMessageId.value = null
    }

    fun startVoiceConversationTurn() {
        val prefs = preferences.value
        val copy = LocalizedStrings.forLanguage(prefs.language)
        _voiceUiState.value = _voiceUiState.value.copy(errorText = null)

        voiceController.startListening(
            language = prefs.language,
            onFinalResult = { transcript ->
                runVoicePrompt(transcript)
            },
            onError = { err ->
                _voiceUiState.value = _voiceUiState.value.copy(
                    isThinking = false,
                    errorText = err.ifBlank { copy.errorGeneric }
                )
            }
        )
    }

    fun stopVoiceInput() {
        voiceController.stopListening()
        voiceController.stopSpeaking()
        voiceStreamJob?.cancel()
        _voiceUiState.value = _voiceUiState.value.copy(isThinking = false)
    }

    fun runVoicePrompt(transcript: String) {
        val clean = transcript.trim()
        if (clean.isEmpty()) return
        val prefs = preferences.value
        val copy = LocalizedStrings.forLanguage(prefs.language)

        voiceStreamJob?.cancel()
        _voiceUiState.value = VoiceUiState(
            isThinking = true,
            lastUserUtterance = clean,
            lastAssistantReply = "",
            errorText = null
        )

        voiceStreamJob = viewModelScope.launch {
            val convId = _activeConversationId.value ?: run {
                val created = repository.createConversation(
                    title = repository.buildChatTitle(clean),
                    language = prefs.language,
                    modelId = prefs.selectedModelId
                )
                _activeConversationId.value = created
                created
            }

            repository.insertMessage(convId, "user", clean)
            val assistantId = repository.insertMessage(convId, "assistant", "", modelId = prefs.selectedModelId)
            val history = repository.listMessages(convId).filter { it.id != assistantId }
            val currentMemories = repository.listMemories()

            var latestReply = ""
            var hadError = false

            repository.streamAssistantReply(
                modelId = prefs.selectedModelId,
                history = history,
                language = prefs.language,
                memories = currentMemories,
                memoryEnabled = prefs.memoryEnabled,
                autoSuggestMemory = prefs.autoSuggestMemory,
                codingBoost = false,
                voiceMode = true
            ).collect { state ->
                if (state.error != null) {
                    hadError = true
                    val errText = localizeError(state.error, copy)
                    _voiceUiState.value = _voiceUiState.value.copy(
                        isThinking = false,
                        errorText = errText
                    )
                    repository.updateMessageContent(assistantId, errText, null, isError = true)
                } else {
                    latestReply = state.visibleText
                    _voiceUiState.value = _voiceUiState.value.copy(
                        isThinking = false,
                        lastAssistantReply = latestReply
                    )
                    repository.updateMessageContent(assistantId, latestReply, state.suggestedMemory, isError = false)
                }
            }

            if (!hadError && latestReply.isNotBlank()) {
                voiceController.speak(
                    text = latestReply,
                    language = prefs.language,
                    speechRate = prefs.speechRate,
                    messageId = assistantId
                )
            }
        }
    }

    fun generateImage(prompt: String, styleTag: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _isGeneratingImage.value) return
        val prefs = preferences.value
        val copy = LocalizedStrings.forLanguage(prefs.language)

        viewModelScope.launch {
            _isGeneratingImage.value = true
            _imageError.value = null
            val result = repository.generateAndStoreImage(
                prompt = clean,
                styleTag = styleTag,
                modelId = prefs.selectedImageModelId
            )
            result.onFailure { err ->
                val message = if (err is OpenRouterError) localizeError(err, copy)
                else err.message ?: copy.errorGeneric
                _imageError.value = message
                _snackbarEvents.tryEmit(message)
            }
            _isGeneratingImage.value = false
        }
    }

    fun saveImageToGallery(image: GeneratedImageEntity) {
        val copy = copyForCurrentLanguage()
        viewModelScope.launch {
            repository.saveImageToDeviceGallery(image)
                .onSuccess { _snackbarEvents.tryEmit(copy.imageSaved) }
                .onFailure { _snackbarEvents.tryEmit(it.message ?: copy.errorGeneric) }
        }
    }

    fun deleteImage(image: GeneratedImageEntity) {
        viewModelScope.launch { repository.deleteGeneratedImage(image) }
    }

    fun approveMemory(messageId: Long, text: String) {
        viewModelScope.launch {
            repository.approveSuggestedMemory(messageId, text)
            _snackbarEvents.tryEmit(copyForCurrentLanguage().saveToMemory)
        }
    }

    fun dismissMemory(messageId: Long) {
        viewModelScope.launch { repository.dismissSuggestedMemory(messageId) }
    }

    fun saveMessageAsMemory(content: String) {
        val snippet = content.trim().replace(Regex("""```[\s\S]*?```"""), "[code]").take(180)
        if (snippet.isBlank()) return
        viewModelScope.launch {
            repository.addMemory(content = snippet, category = "Preference", source = "Chat")
            _snackbarEvents.tryEmit(copyForCurrentLanguage().saveToMemory)
        }
    }

    fun addManualMemory(content: String, category: String) {
        if (content.isBlank()) return
        viewModelScope.launch { repository.addMemory(content, category, "Manual") }
    }

    fun updateMemory(memory: MemoryEntity, newContent: String, newCategory: String) {
        if (newContent.isBlank()) return
        viewModelScope.launch { repository.updateMemory(memory, newContent, newCategory) }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { repository.deleteMemory(id) }
    }

    fun clearAllMemories() {
        viewModelScope.launch { repository.clearAllMemories() }
    }

    fun toggleSpeakMessage(message: MessageEntity) {
        val prefs = preferences.value
        if (voiceController.activeSpeakingMessageId.value == message.id && voiceController.isSpeaking.value) {
            voiceController.stopSpeaking()
        } else {
            voiceController.speak(
                text = message.content,
                language = prefs.language,
                speechRate = prefs.speechRate,
                messageId = message.id
            )
        }
    }

    fun setModel(modelId: String) {
        viewModelScope.launch { repository.setModel(modelId) }
    }

    fun setImageModel(modelId: String) {
        viewModelScope.launch { repository.setImageModel(modelId) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { repository.setLanguage(language) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { repository.setDarkTheme(enabled) }
    }

    fun setMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setMemoryEnabled(enabled) }
    }

    fun setAutoSuggestMemory(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoSuggestMemory(enabled) }
    }

    fun setAutoSpeakReplies(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoSpeakReplies(enabled) }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { repository.setSpeechRate(rate) }
    }

    fun notifyCopied(text: String) {
        _snackbarEvents.tryEmit(text)
    }

    private fun localizeError(error: OpenRouterError, copy: LocalizedCopy): String = when (error) {
        OpenRouterError.MissingCredentials -> copy.errorMissingKey
        OpenRouterError.Unauthorized -> copy.errorUnauthorized
        OpenRouterError.PaymentRequired -> copy.errorPaymentRequired
        OpenRouterError.RateLimited -> copy.errorRateLimit
        OpenRouterError.NetworkUnavailable -> copy.errorNetwork
        is OpenRouterError.HttpFailure -> error.detail.ifBlank { copy.errorGeneric }
    }

    override fun onCleared() {
        streamJob?.cancel()
        voiceStreamJob?.cancel()
        super.onCleared()
    }
}

class ZhurekViewModelFactory(
    private val repository: ZhurekRepository,
    private val voiceController: VoiceController
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ZhurekViewModel::class.java)) {
            return ZhurekViewModel(repository, voiceController) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

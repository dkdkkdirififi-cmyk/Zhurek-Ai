package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LocalizedStrings
import com.example.ui.components.ConversationDrawerContent
import com.example.ui.components.ZhurekHeartBadge
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ImagesScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceScreen
import com.example.ui.theme.RubyPrimary
import com.example.ui.theme.ZhurekTheme
import kotlinx.coroutines.launch

enum class ZhurekTab(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CHAT("chat", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    VOICE("voice", Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq),
    IMAGES("images", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    MEMORY("memory", Icons.Rounded.Psychology, Icons.Outlined.Psychology),
    SETTINGS("settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@Composable
fun ZhurekApp(viewModel: ZhurekViewModel) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val isStreaming by viewModel.isStreaming.collectAsStateWithLifecycle()
    val streamingMessageId by viewModel.streamingMessageId.collectAsStateWithLifecycle()
    val codingModeEnabled by viewModel.codingModeEnabled.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val images by viewModel.generatedImages.collectAsStateWithLifecycle()
    val isGeneratingImage by viewModel.isGeneratingImage.collectAsStateWithLifecycle()
    val imageError by viewModel.imageError.collectAsStateWithLifecycle()
    val voiceUiState by viewModel.voiceUiState.collectAsStateWithLifecycle()

    val isListening by viewModel.voiceController.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.voiceController.isSpeaking.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.voiceController.rmsLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.voiceController.partialTranscript.collectAsStateWithLifecycle()
    val activeSpeakingId by viewModel.voiceController.activeSpeakingMessageId.collectAsStateWithLifecycle()

    val copy = remember(preferences.language) {
        LocalizedStrings.forLanguage(preferences.language)
    }

    var currentTab by rememberSaveable { mutableStateOf(ZhurekTab.CHAT) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = drawerState.isOpen || currentTab != ZhurekTab.CHAT) {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else {
            currentTab = ZhurekTab.CHAT
        }
    }

    ZhurekTheme(darkTheme = preferences.darkTheme) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = currentTab == ZhurekTab.CHAT,
            drawerContent = {
                ConversationDrawerContent(
                    conversations = conversations,
                    activeConversationId = activeConversationId,
                    copy = copy,
                    onNewChat = {
                        viewModel.startNewChat()
                        currentTab = ZhurekTab.CHAT
                        scope.launch { drawerState.close() }
                    },
                    onSelectConversation = { id ->
                        viewModel.selectConversation(id)
                        currentTab = ZhurekTab.CHAT
                        scope.launch { drawerState.close() }
                    },
                    onRenameConversation = viewModel::renameConversation,
                    onDeleteConversation = viewModel::deleteConversation
                )
            }
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                val useRail = maxWidth >= 700.dp

                fun labelFor(tab: ZhurekTab): String = when (tab) {
                    ZhurekTab.CHAT -> copy.navChat
                    ZhurekTab.VOICE -> copy.navVoice
                    ZhurekTab.IMAGES -> copy.navImages
                    ZhurekTab.MEMORY -> copy.navMemory
                    ZhurekTab.SETTINGS -> copy.navSettings
                }

                val fullScreenBrush = if (preferences.darkTheme) {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF1A070E),
                            Color(0xFF0C0407),
                            Color(0xFF070204)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(fullScreenBrush)
                ) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                            SnackbarHost(
                                snackbarHostState,
                                modifier = Modifier.navigationBarsPadding()
                            )
                        },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                                    tonalElevation = 0.dp
                                ) {
                                    ZhurekTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = labelFor(tab)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = labelFor(tab),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = RubyPrimary,
                                                selectedTextColor = RubyPrimary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.testTag("nav_${tab.route}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = innerPadding.calculateBottomPadding())
                        ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                header = {
                                    ZhurekHeartBadge(
                                        size = 36.dp,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                            ) {
                                ZhurekTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = labelFor(tab)
                                            )
                                        },
                                        label = { Text(labelFor(tab)) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = RubyPrimary,
                                            selectedTextColor = RubyPrimary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        ),
                                        modifier = Modifier.testTag("rail_${tab.route}")
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            Crossfade(
                                targetState = currentTab,
                                animationSpec = tween(220),
                                label = "tab_crossfade"
                            ) { tab ->
                                when (tab) {
                                    ZhurekTab.CHAT -> ChatScreen(
                                        messages = messages,
                                        isStreaming = isStreaming,
                                        streamingMessageId = streamingMessageId,
                                        activeSpeakingMessageId = activeSpeakingId,
                                        isSpeaking = isSpeaking,
                                        codingModeEnabled = codingModeEnabled,
                                        selectedModelId = preferences.selectedModelId,
                                        language = preferences.language,
                                        connectionMode = viewModel.connectionMode,
                                        copy = copy,
                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                        onNewChat = viewModel::startNewChat,
                                        onSendMessage = { viewModel.sendMessage(it) },
                                        onStopStreaming = viewModel::stopStreaming,
                                        onToggleCodingMode = viewModel::toggleCodingMode,
                                        onOpenVoice = { currentTab = ZhurekTab.VOICE },
                                        onCopyToast = viewModel::notifyCopied,
                                        onToggleSpeak = viewModel::toggleSpeakMessage,
                                        onSaveMessageAsMemory = viewModel::saveMessageAsMemory,
                                        onApproveSuggestedMemory = viewModel::approveMemory,
                                        onDismissSuggestedMemory = viewModel::dismissMemory,
                                        onSelectLanguage = viewModel::setLanguage
                                    )

                                    ZhurekTab.VOICE -> VoiceScreen(
                                        voiceUiState = voiceUiState,
                                        isListening = isListening,
                                        isSpeaking = isSpeaking,
                                        rmsLevel = rmsLevel,
                                        partialTranscript = partialTranscript,
                                        language = preferences.language,
                                        copy = copy,
                                        onSelectLanguage = viewModel::setLanguage,
                                        onStartListening = viewModel::startVoiceConversationTurn,
                                        onStopVoice = viewModel::stopVoiceInput
                                    )

                                    ZhurekTab.IMAGES -> ImagesScreen(
                                        images = images,
                                        isGenerating = isGeneratingImage,
                                        errorMessage = imageError,
                                        copy = copy,
                                        onGenerateImage = viewModel::generateImage,
                                        onSaveToGallery = viewModel::saveImageToGallery,
                                        onDeleteImage = viewModel::deleteImage
                                    )

                                    ZhurekTab.MEMORY -> MemoryScreen(
                                        memories = memories,
                                        memoryEnabled = preferences.memoryEnabled,
                                        copy = copy,
                                        onToggleMemoryEnabled = viewModel::setMemoryEnabled,
                                        onAddMemory = viewModel::addManualMemory,
                                        onUpdateMemory = viewModel::updateMemory,
                                        onDeleteMemory = viewModel::deleteMemory
                                    )

                                    ZhurekTab.SETTINGS -> SettingsScreen(
                                        preferences = preferences,
                                        connectionMode = viewModel.connectionMode,
                                        memoryCount = memories.size,
                                        copy = copy,
                                        onSelectModel = viewModel::setModel,
                                        onSelectImageModel = viewModel::setImageModel,
                                        onSelectLanguage = viewModel::setLanguage,
                                        onToggleDarkTheme = viewModel::setDarkTheme,
                                        onToggleMemoryEnabled = viewModel::setMemoryEnabled,
                                        onToggleAutoSuggestMemory = viewModel::setAutoSuggestMemory,
                                        onToggleAutoSpeak = viewModel::setAutoSpeakReplies,
                                        onSpeechRateChange = viewModel::setSpeechRate,
                                        onClearAllMemories = viewModel::clearAllMemories
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

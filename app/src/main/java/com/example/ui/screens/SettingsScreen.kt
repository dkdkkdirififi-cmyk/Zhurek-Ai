package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.UserPreferences
import com.example.data.model.AppLanguage
import com.example.data.model.ConnectionMode
import com.example.data.model.LocalizedCopy
import com.example.data.model.ZhurekModels
import com.example.ui.components.ZhurekHeartBadge
import com.example.ui.theme.RubyPrimary
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.WarningAmber

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    connectionMode: ConnectionMode,
    memoryCount: Int,
    copy: LocalizedCopy,
    onSelectModel: (String) -> Unit,
    onSelectImageModel: (String) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleMemoryEnabled: (Boolean) -> Unit,
    onToggleAutoSuggestMemory: (Boolean) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onClearAllMemories: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmClearMemories by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZhurekHeartBadge(size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = copy.settingsTitle,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "ZHUREK AI · v1.0",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }

        // Secure OpenRouter Connection Status Card (NO raw key exposure or input!)
        item {
            SectionCard(title = copy.connectionSection) {
                val (icon, tint, statusLabel, detail) = when (connectionMode) {
                    ConnectionMode.BACKEND_PROXY -> Quad(
                        Icons.Rounded.Security,
                        SuccessEmerald,
                        "Secure Backend Proxy",
                        "API key stays exclusively on your server."
                    )
                    ConnectionMode.DIRECT_SECRET -> Quad(
                        Icons.Rounded.CheckCircle,
                        SuccessEmerald,
                        "OpenRouter Secret Loaded",
                        "Injected securely via AI Studio Secrets (OPENROUTER_API_KEY)."
                    )
                    ConnectionMode.UNCONFIGURED -> Quad(
                        Icons.Rounded.WarningAmber,
                        WarningAmber,
                        "Not Configured",
                        copy.errorMissingKey
                    )
                }

                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = tint,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }

        // Language Selection
        item {
            SectionCard(title = copy.languageSection) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = preferences.language == lang
                        Surface(
                            onClick = { onSelectLanguage(lang) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) RubyPrimary else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    1.dp,
                                    if (selected) RubyPrimary else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(14.dp)
                                )
                                .testTag("settings_lang_${lang.code}")
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 14.dp, horizontal = 6.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = lang.nativeLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // AI Chat Model Selection
        item {
            SectionCard(title = copy.modelSection) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ZhurekModels.chatModels.forEach { model ->
                        val selected = preferences.selectedModelId == model.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectModel(model.id) }
                                .padding(vertical = 6.dp)
                                .testTag("model_option_${model.id.replace("/", "_")}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectModel(model.id) },
                                colors = RadioButtonDefaults.colors(selectedColor = RubyPrimary)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = model.displayName,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                )
                                Text(
                                    text = "${model.provider} · ${model.badge}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Image Model Selection
        item {
            SectionCard(title = copy.imagesTitle) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ZhurekModels.imageModels.forEach { model ->
                        val selected = preferences.selectedImageModelId == model.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectImageModel(model.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectImageModel(model.id) },
                                colors = RadioButtonDefaults.colors(selectedColor = RubyPrimary)
                            )
                            Column {
                                Text(
                                    text = model.displayName,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = "${model.provider} · ${model.badge}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Appearance
        item {
            SectionCard(title = copy.appearanceSection) {
                SettingsToggleRow(
                    title = copy.darkThemeLabel,
                    checked = preferences.darkTheme,
                    onCheckedChange = onToggleDarkTheme,
                    testTag = "dark_theme_switch"
                )
            }
        }

        // Memory Controls
        item {
            SectionCard(title = copy.memorySection) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsToggleRow(
                        title = copy.memoryEnabledLabel,
                        checked = preferences.memoryEnabled,
                        onCheckedChange = onToggleMemoryEnabled,
                        testTag = "settings_memory_switch"
                    )
                    SettingsToggleRow(
                        title = copy.autoMemoryLabel,
                        checked = preferences.autoSuggestMemory,
                        onCheckedChange = onToggleAutoSuggestMemory,
                        testTag = "settings_auto_memory_switch"
                    )
                    TextButton(
                        onClick = { confirmClearMemories = true },
                        enabled = memoryCount > 0,
                        modifier = Modifier.testTag("clear_memories_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            tint = if (memoryCount > 0) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${copy.clearMemories} ($memoryCount)",
                            color = if (memoryCount > 0) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }
                }
            }
        }

        // Voice Controls
        item {
            SectionCard(title = copy.voiceSection) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsToggleRow(
                        title = copy.autoSpeakLabel,
                        checked = preferences.autoSpeakReplies,
                        onCheckedChange = onToggleAutoSpeak,
                        testTag = "auto_speak_switch"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(copy.speechRateLabel, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "%.1fx".format(preferences.speechRate),
                            style = MaterialTheme.typography.labelLarge.copy(color = RubyPrimary)
                        )
                    }
                    Slider(
                        value = preferences.speechRate,
                        onValueChange = onSpeechRateChange,
                        valueRange = 0.6f..1.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = RubyPrimary,
                            activeTrackColor = RubyPrimary
                        )
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (confirmClearMemories) {
        AlertDialog(
            onDismissRequest = { confirmClearMemories = false },
            title = { Text(copy.clearMemories) },
            text = { Text(copy.deleteChatConfirm) },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllMemories()
                        confirmClearMemories = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(copy.delete) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearMemories = false }) { Text(copy.cancel) }
            }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = RubyPrimary),
            modifier = Modifier.testTag(testTag)
        )
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

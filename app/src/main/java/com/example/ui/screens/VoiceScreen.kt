package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.LocalizedCopy
import com.example.ui.VoiceUiState
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.RubyDeep
import com.example.ui.theme.RubyGlow
import com.example.ui.theme.RubyPrimary

@Composable
fun VoiceScreen(
    voiceUiState: VoiceUiState,
    isListening: Boolean,
    isSpeaking: Boolean,
    rmsLevel: Float,
    partialTranscript: String,
    language: AppLanguage,
    copy: LocalizedCopy,
    onSelectLanguage: (AppLanguage) -> Unit,
    onStartListening: () -> Unit,
    onStopVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) onStartListening()
    }

    val infinite = rememberInfiniteTransition(label = "voice_orb")
    val idlePulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    val statusText = when {
        !hasMicPermission -> copy.voicePermissionNeeded
        isListening -> copy.voiceListening
        voiceUiState.isThinking -> copy.voiceThinking
        isSpeaking -> copy.voiceSpeaking
        else -> copy.voiceTapToSpeak
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Atmospheric crimson silk backdrop
        Image(
            painter = painterResource(id = R.drawable.img_voice_orb_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (isListening || isSpeaking) 0.72f else 0.42f)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header + Language Switch
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = copy.voiceTitle,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = lang == language
                        Surface(
                            onClick = { onSelectLanguage(lang) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) RubyPrimary else Color(0xFF1F0C13).copy(alpha = 0.85f),
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    if (selected) RubyGlow else Color(0xFF471C2A),
                                    RoundedCornerShape(18.dp)
                                )
                                .testTag("voice_lang_${lang.code}")
                        ) {
                            Text(
                                text = lang.nativeLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (selected) Color.White else RoseSoft
                                ),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // Central Reactive Voice Orb
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.size(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = this.center
                        val baseRadius = size.minDimension * 0.30f
                        val energy = if (isListening) (0.2f + rmsLevel * 0.8f)
                        else if (isSpeaking) 0.55f
                        else 0.1f
                        val scale = idlePulse + energy * 0.18f

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    RubyGlow.copy(alpha = 0.45f),
                                    RubyPrimary.copy(alpha = 0.18f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = baseRadius * 2.1f * scale
                            ),
                            radius = baseRadius * 2.1f * scale,
                            center = center
                        )
                        drawCircle(
                            color = RubyGlow.copy(alpha = if (isListening || isSpeaking) 0.55f else 0.25f),
                            radius = baseRadius * 1.4f * scale,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawCircle(
                            brush = Brush.linearGradient(listOf(RubyGlow, RubyPrimary, RubyDeep)),
                            radius = baseRadius * scale,
                            center = center
                        )
                    }

                    Icon(
                        imageVector = if (isSpeaking) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(46.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = RoseSoft
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(12.dp))

                val shownUserText = if (isListening && partialTranscript.isNotBlank()) {
                    partialTranscript
                } else {
                    voiceUiState.lastUserUtterance
                }

                if (shownUserText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1D0A10).copy(alpha = 0.82f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .border(1.dp, Color(0xFF471C2A), RoundedCornerShape(16.dp))
                    ) {
                        Text(
                            text = shownUserText,
                            style = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (voiceUiState.lastAssistantReply.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF2B0B15).copy(alpha = 0.88f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .border(1.dp, RubyPrimary.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    ) {
                        Text(
                            text = voiceUiState.lastAssistantReply,
                            style = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                voiceUiState.errorText?.let { err ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFFF8BA0)),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // Primary Microphone Control
            if (!hasMicPermission) {
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RubyPrimary),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("grant_mic_permission_button")
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(copy.voiceGrantPermission)
                }
            } else {
                val active = isListening || isSpeaking || voiceUiState.isThinking
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                if (active) listOf(Color(0xFF6A1025), RubyDeep)
                                else listOf(RubyGlow, RubyPrimary, RubyDeep)
                            )
                        )
                        .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        .clickable {
                            if (active) onStopVoice() else onStartListening()
                        }
                        .testTag("voice_mic_action_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (active) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = stringResource(R.string.cd_microphone),
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    }
}

package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CodeCanvas
import com.example.ui.theme.CodeHeader
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.RubyPrimary
import com.example.ui.theme.SuccessEmerald
import com.example.util.MarkdownCodeParser
import kotlinx.coroutines.delay

@Composable
fun CodeBlockCard(
    language: String,
    code: String,
    copyLabel: String,
    copiedLabel: String,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val highlighted = remember(code, language) {
        MarkdownCodeParser.highlightCode(code, language)
    }

    val displayLang = when (language.lowercase()) {
        "py" -> "Python"
        "js" -> "JavaScript"
        "ts" -> "TypeScript"
        "kt" -> "Kotlin"
        "html" -> "HTML"
        "css" -> "CSS"
        else -> language.replaceFirstChar { it.uppercase() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CodeCanvas)
            .border(1.dp, CrimsonBorder, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CodeHeader)
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = null,
                    tint = RubyPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = displayLang,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = RoseSoft,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }

            Surface(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("code", code))
                    copied = true
                    onCopied()
                },
                shape = RoundedCornerShape(10.dp),
                color = Color.Transparent,
                modifier = Modifier.testTag("copy_code_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedContent(targetState = copied, label = "copy_icon") { isCopied ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = copyLabel,
                                tint = if (isCopied) SuccessEmerald else Color(0xFFD6BCC4),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isCopied) copiedLabel else copyLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (isCopied) SuccessEmerald else Color(0xFFD6BCC4)
                                )
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(
                text = highlighted,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
        }
    }
}

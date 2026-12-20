package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ObsidianHigh
import com.example.ui.theme.RubyDeep
import com.example.ui.theme.RubyGlow
import com.example.ui.theme.RubyPrimary

@Composable
fun ZhurekHeartBadge(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    pulsing: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "zhurek_pulse")
    val pulseScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (pulsing) 1.09f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF470C1C), ObsidianHigh)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(RubyGlow.copy(alpha = 0.65f), RubyDeep.copy(alpha = 0.35f))
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(size * 0.56f)
                .scale(pulseScale)
        ) {
            val w = this.size.width
            val h = this.size.height
            val path = Path().apply {
                moveTo(w * 0.5f, h * 0.88f)
                cubicTo(w * 0.14f, h * 0.64f, w * 0.02f, h * 0.36f, w * 0.16f, h * 0.18f)
                cubicTo(w * 0.28f, h * 0.04f, w * 0.45f, h * 0.12f, w * 0.5f, h * 0.28f)
                cubicTo(w * 0.55f, h * 0.12f, w * 0.72f, h * 0.04f, w * 0.84f, h * 0.18f)
                cubicTo(w * 0.98f, h * 0.36f, w * 0.86f, h * 0.64f, w * 0.5f, h * 0.88f)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(RubyGlow, RubyPrimary, RubyDeep)
                )
            )
        }
    }
}

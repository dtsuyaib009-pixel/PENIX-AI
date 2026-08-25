package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.models.AssistantState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlowingGreen
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple

@Composable
fun AudioWaveVisualizer(
    state: AssistantState,
    amplitude: Float,
    modifier: Modifier = Modifier
) {
    val barCount = 28
    val infiniteTransition = rememberInfiniteTransition(label = "wave_anim")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    val activeColor = when (state) {
        AssistantState.LISTENING -> NeonCyan
        AssistantState.THINKING -> NeonPurple
        AssistantState.SPEAKING -> GlowingGreen
        AssistantState.EXECUTING -> Color(0xFFFF9100)
        AssistantState.IDLE -> NeonCyan.copy(alpha = 0.4f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(48.dp)) {
            val totalWidth = size.width
            val barWidth = 4.dp.toPx()
            val spacing = (totalWidth - (barWidth * barCount)) / (barCount - 1)
            val centerY = size.height / 2f
            val maxHeight = size.height * 0.9f

            for (i in 0 until barCount) {
                val normalizedIndex = i.toFloat() / barCount
                val sineFactor = kotlin.math.sin(phase + (normalizedIndex * 4f)).toFloat()

                val heightFactor = when (state) {
                    AssistantState.LISTENING -> {
                        val base = 0.2f + (0.3f * kotlin.math.abs(sineFactor))
                        (base + (amplitude * 0.8f)).coerceIn(0.1f, 1.0f)
                    }
                    AssistantState.SPEAKING -> {
                        (0.3f + 0.5f * kotlin.math.abs(sineFactor)).coerceIn(0.15f, 1.0f)
                    }
                    AssistantState.THINKING -> {
                        val wavePos = ((phase / 6.28f) * barCount).toInt()
                        val dist = kotlin.math.abs(i - wavePos)
                        if (dist < 4) (1f - dist * 0.2f) else 0.15f
                    }
                    AssistantState.EXECUTING -> {
                        0.4f + (0.4f * kotlin.math.abs(sineFactor))
                    }
                    AssistantState.IDLE -> 0.12f
                }

                val currentHeight = maxHeight * heightFactor
                val x = i * (barWidth + spacing)
                val y = centerY - (currentHeight / 2f)

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            activeColor,
                            ElectricBlue
                        ),
                        startY = y,
                        endY = y + currentHeight
                    ),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, currentHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}

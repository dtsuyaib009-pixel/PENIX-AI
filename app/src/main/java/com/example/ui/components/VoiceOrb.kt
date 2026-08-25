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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.models.AssistantState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlowingGreen
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VoiceOrb(
    state: AssistantState,
    amplitude: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 190.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_pulse")

    // Continuous rotation
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    // Breathing pulse scale
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    // Dynamic scale driven by speech audio amplitude
    val liveScale = remember { Animatable(1f) }
    LaunchedEffect(amplitude, state) {
        val target = when (state) {
            AssistantState.LISTENING -> 1f + (amplitude * 0.45f)
            AssistantState.SPEAKING -> 1.05f + (amplitude * 0.25f)
            AssistantState.THINKING -> 1.12f
            AssistantState.EXECUTING -> 1.15f
            AssistantState.IDLE -> 1.0f
        }
        liveScale.animateTo(target, animationSpec = tween(80))
    }

    // Color gradient setup based on state
    val (coreColors, ringColor) = when (state) {
        AssistantState.LISTENING -> Pair(
            listOf(NeonCyan, ElectricBlue, Color(0xFF0055FF)),
            NeonCyan
        )
        AssistantState.THINKING -> Pair(
            listOf(NeonPurple, Color(0xFF7C4DFF), Color(0xFF304FFE)),
            NeonPurple
        )
        AssistantState.SPEAKING -> Pair(
            listOf(GlowingGreen, NeonCyan, Color(0xFF00B0FF)),
            GlowingGreen
        )
        AssistantState.EXECUTING -> Pair(
            listOf(Color(0xFFFF9100), Color(0xFFFF3D00), NeonCyan),
            Color(0xFFFF9100)
        )
        AssistantState.IDLE -> Pair(
            listOf(Color(0xFF00E5FF).copy(alpha = 0.8f), ElectricBlue.copy(alpha = 0.7f), Color(0xFF0A1128)),
            NeonCyan.copy(alpha = 0.6f)
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .testTag("voice_orb_button")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = size / 2),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerOffset = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = (this.size.minDimension / 2f) * 0.58f * pulseScale * liveScale.value

            // 1. Outer ambient glow ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = if (state == AssistantState.LISTENING) 0.45f else 0.2f),
                        Color.Transparent
                    ),
                    center = centerOffset,
                    radius = baseRadius * 1.55f
                ),
                radius = baseRadius * 1.55f,
                center = centerOffset
            )

            // 2. Outer decorative orbit particles
            val particleCount = 12
            for (i in 0 until particleCount) {
                val angle = Math.toRadians((rotation + (i * 360f / particleCount)).toDouble())
                val orbitRadius = baseRadius * 1.25f
                val particleX = (centerOffset.x + orbitRadius * cos(angle)).toFloat()
                val particleY = (centerOffset.y + orbitRadius * sin(angle)).toFloat()
                val particleSize = if (i % 2 == 0) 3.5f else 2f

                drawCircle(
                    color = ringColor.copy(alpha = 0.65f),
                    radius = particleSize * (1f + amplitude),
                    center = Offset(particleX, particleY)
                )
            }

            // 3. Rotating orbital ring
            drawCircle(
                color = ringColor.copy(alpha = 0.35f),
                radius = baseRadius * 1.25f,
                center = centerOffset,
                style = Stroke(width = 2f)
            )

            // 4. Middle energy ring with dash-like feel
            drawCircle(
                color = ringColor.copy(alpha = 0.6f),
                radius = baseRadius * 1.08f,
                center = centerOffset,
                style = Stroke(width = 3.5f)
            )

            // 5. Core sphere gradient
            drawCircle(
                brush = Brush.radialGradient(
                    colors = coreColors,
                    center = centerOffset,
                    radius = baseRadius
                ),
                radius = baseRadius,
                center = centerOffset
            )

            // 6. Inner reflective highlight
            val highlightOffset = Offset(
                centerOffset.x - (baseRadius * 0.3f),
                centerOffset.y - (baseRadius * 0.3f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.75f), Color.Transparent),
                    center = highlightOffset,
                    radius = baseRadius * 0.45f
                ),
                radius = baseRadius * 0.45f,
                center = highlightOffset
            )
        }
    }
}

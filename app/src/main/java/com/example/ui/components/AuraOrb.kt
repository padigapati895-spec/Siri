package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AssistantPhase
import com.example.ui.theme.AuraCoral
import com.example.ui.theme.AuraCyan
import com.example.ui.theme.AuraIndigo
import com.example.ui.theme.AuraRose
import com.example.ui.theme.AuraSky
import com.example.ui.theme.AuraViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AuraOrb(
    phase: AssistantPhase,
    rmsLevel: Float,
    hapticEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orbSize: Dp = 216.dp
) {
    val haptic = LocalHapticFeedback.current
    val orbDescription = stringResource(R.string.cd_voice_orb)
    val transition = rememberInfiniteTransition(label = "aura_orb_transition")

    val slowPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slow_rotation"
    )

    val fastPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    val pulseRing by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_ring"
    )

    val smoothRms by animateFloatAsState(
        targetValue = when (phase) {
            AssistantPhase.LISTENING -> rmsLevel.coerceIn(0.18f, 1f)
            AssistantPhase.SPEAKING -> 0.36f + (0.28f * breath)
            AssistantPhase.THINKING -> 0.30f + (0.14f * sin(fastPhase))
            AssistantPhase.ERROR -> 0.14f
            AssistantPhase.IDLE -> 0.08f * breath
        },
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 260f),
        label = "smooth_rms"
    )

    val palette = when (phase) {
        AssistantPhase.IDLE -> Triple(AuraCyan, AuraViolet, AuraRose)
        AssistantPhase.LISTENING -> Triple(AuraCyan, AuraSky, AuraViolet)
        AssistantPhase.THINKING -> Triple(AuraViolet, AuraCyan, AuraIndigo)
        AssistantPhase.SPEAKING -> Triple(AuraRose, AuraViolet, AuraCyan)
        AssistantPhase.ERROR -> Triple(AuraCoral, AuraViolet, AuraRose)
    }

    val spinMultiplier = when (phase) {
        AssistantPhase.THINKING -> 2.8f
        AssistantPhase.LISTENING -> 1.8f
        AssistantPhase.SPEAKING -> 2.2f
        AssistantPhase.IDLE -> 1.0f
        AssistantPhase.ERROR -> 0.7f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(orbSize)
            .clip(CircleShape)
            .semantics { contentDescription = orbDescription }
            .testTag("aura_voice_orb")
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (hapticEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                onClick()
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f
            val baseSphereR = maxR * (0.57f + (smoothRms * 0.08f))

            // 1. Expanding outer atmospheric aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.first.copy(alpha = 0.30f + smoothRms * 0.20f),
                        palette.second.copy(alpha = 0.16f + smoothRms * 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * (0.94f + smoothRms * 0.06f)
                ),
                radius = maxR,
                center = center
            )

            // 2. Acoustic pulse rings when listening, thinking, or speaking
            if (phase == AssistantPhase.LISTENING ||
                phase == AssistantPhase.SPEAKING ||
                phase == AssistantPhase.THINKING
            ) {
                for (index in 0..1) {
                    val shifted = (pulseRing + index * 0.5f) % 1f
                    val ringRadius = baseSphereR * (1.02f + shifted * (0.48f + smoothRms * 0.18f))
                    val ringAlpha = (1f - shifted) * (0.34f + smoothRms * 0.25f)
                    drawCircle(
                        color = (if (index == 0) palette.first else palette.third).copy(alpha = ringAlpha),
                        radius = ringRadius,
                        center = center,
                        style = Stroke(width = (1.8f + (1f - shifted) * 2.2f).dp.toPx())
                    )
                }
            }

            // 3. Core glass sphere base fill
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1A2246),
                        Color(0xFF0A0D1E),
                        Color(0xFF060812)
                    ),
                    center = Offset(center.x - baseSphereR * 0.22f, center.y - baseSphereR * 0.28f),
                    radius = baseSphereR * 1.45f
                ),
                radius = baseSphereR,
                center = center
            )

            // 4. Swirling iridescent ribbons clipped inside the sphere
            val sphereClip = Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        left = center.x - baseSphereR,
                        top = center.y - baseSphereR,
                        right = center.x + baseSphereR,
                        bottom = center.y + baseSphereR
                    )
                )
            }

            clipPath(sphereClip) {
                val angle = (slowPhase * spinMultiplier) % 360f

                // Inner luminous clouds
                val driftA = Offset(
                    x = center.x + cos(fastPhase) * baseSphereR * 0.28f,
                    y = center.y + sin(fastPhase * 0.9f) * baseSphereR * 0.24f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.first.copy(alpha = 0.62f), Color.Transparent),
                        center = driftA,
                        radius = baseSphereR * 0.92f
                    ),
                    radius = baseSphereR,
                    center = driftA
                )

                val driftB = Offset(
                    x = center.x - cos(fastPhase * 1.2f) * baseSphereR * 0.30f,
                    y = center.y + sin(fastPhase + 1.4f) * baseSphereR * 0.28f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.third.copy(alpha = 0.56f), Color.Transparent),
                        center = driftB,
                        radius = baseSphereR * 0.88f
                    ),
                    radius = baseSphereR,
                    center = driftB
                )

                rotate(degrees = angle, pivot = center) {
                    drawEnergyRibbon(
                        center = center,
                        radius = baseSphereR,
                        wavePhase = fastPhase,
                        amplitude = baseSphereR * (0.20f + smoothRms * 0.16f),
                        colorStart = palette.first.copy(alpha = 0.88f),
                        colorEnd = palette.second.copy(alpha = 0.72f),
                        strokePx = 13.dp.toPx(),
                        yOffsetFactor = -0.10f
                    )
                }

                rotate(degrees = -angle * 0.75f + 58f, pivot = center) {
                    drawEnergyRibbon(
                        center = center,
                        radius = baseSphereR,
                        wavePhase = -fastPhase * 1.15f + 1.1f,
                        amplitude = baseSphereR * (0.18f + smoothRms * 0.18f),
                        colorStart = palette.third.copy(alpha = 0.84f),
                        colorEnd = palette.first.copy(alpha = 0.66f),
                        strokePx = 10.dp.toPx(),
                        yOffsetFactor = 0.12f
                    )
                }

                rotate(degrees = angle * 0.55f + 124f, pivot = center) {
                    drawEnergyRibbon(
                        center = center,
                        radius = baseSphereR,
                        wavePhase = fastPhase * 1.4f + 2.2f,
                        amplitude = baseSphereR * (0.14f + smoothRms * 0.14f),
                        colorStart = Color.White.copy(alpha = 0.75f),
                        colorEnd = palette.second.copy(alpha = 0.52f),
                        strokePx = 4.5.dp.toPx(),
                        yOffsetFactor = 0.0f
                    )
                }

                // Bright core flash when speaking or listening
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.24f + smoothRms * 0.30f),
                            palette.first.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = baseSphereR * 0.56f
                    ),
                    radius = baseSphereR * 0.56f,
                    center = center
                )
            }

            // 5. Specular glass rim border
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.72f),
                        palette.first.copy(alpha = 0.80f),
                        palette.second.copy(alpha = 0.65f),
                        palette.third.copy(alpha = 0.72f),
                        Color.White.copy(alpha = 0.72f)
                    ),
                    center = center
                ),
                radius = baseSphereR,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // 6. Subtle top-left glass specular highlight
            drawArc(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.52f),
                        Color.Transparent
                    )
                ),
                startAngle = 205f,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = Offset(
                    x = center.x - baseSphereR * 0.82f,
                    y = center.y - baseSphereR * 0.82f
                ),
                size = androidx.compose.ui.geometry.Size(
                    width = baseSphereR * 1.64f,
                    height = baseSphereR * 1.64f
                ),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

private fun DrawScope.drawEnergyRibbon(
    center: Offset,
    radius: Float,
    wavePhase: Float,
    amplitude: Float,
    colorStart: Color,
    colorEnd: Color,
    strokePx: Float,
    yOffsetFactor: Float
) {
    val startX = center.x - radius * 1.25f
    val endX = center.x + radius * 1.25f
    val baseY = center.y + radius * yOffsetFactor
    val steps = 40
    val path = Path()
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val x = startX + (endX - startX) * t
        val env = sin(t * PI).toFloat()
        val y = baseY + sin(t * 2f * PI + wavePhase).toFloat() * amplitude * (0.4f + 0.6f * env)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }

    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(colorStart, colorEnd),
            start = Offset(startX, baseY),
            end = Offset(endX, baseY)
        ),
        style = Stroke(width = strokePx, cap = StrokeCap.Round)
    )
}

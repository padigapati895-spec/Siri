package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AssistantPhase
import com.example.model.DeviceAction
import com.example.model.DeviceActionType
import com.example.ui.theme.AuraBorderActive
import com.example.ui.theme.AuraBorderSubtle
import com.example.ui.theme.AuraCoral
import com.example.ui.theme.AuraCyan
import com.example.ui.theme.AuraInkSecondary
import com.example.ui.theme.AuraMint
import com.example.ui.theme.AuraRose
import com.example.ui.theme.AuraSurfaceGlass
import com.example.ui.theme.AuraViolet

@Composable
fun AuraGlassCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = AuraSurfaceGlass,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) AuraBorderActive else AuraBorderSubtle
        ),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    phase: AssistantPhase,
    modifier: Modifier = Modifier
) {
    val label = when (phase) {
        AssistantPhase.IDLE -> stringResource(R.string.status_ready)
        AssistantPhase.LISTENING -> stringResource(R.string.status_listening)
        AssistantPhase.THINKING -> stringResource(R.string.status_thinking)
        AssistantPhase.SPEAKING -> stringResource(R.string.status_speaking)
        AssistantPhase.ERROR -> stringResource(R.string.status_error)
    }

    val dotColor by animateColorAsState(
        targetValue = when (phase) {
            AssistantPhase.IDLE -> AuraMint
            AssistantPhase.LISTENING -> AuraCyan
            AssistantPhase.THINKING -> AuraViolet
            AssistantPhase.SPEAKING -> AuraRose
            AssistantPhase.ERROR -> AuraCoral
        },
        label = "status_dot_color"
    )

    val pulseTransition = rememberInfiniteTransition(label = "status_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "status_pulse_alpha"
    )

    val activePulse = phase != AssistantPhase.IDLE

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = AuraSurfaceGlass,
        border = BorderStroke(1.dp, dotColor.copy(alpha = if (activePulse) 0.55f else 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(if (activePulse) pulseAlpha else 1f)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun ActionResultCard(
    action: DeviceAction,
    statusMessage: String?,
    onRunAgain: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon = iconForAction(action.type)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("device_action_card"),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF132036),
        border = BorderStroke(1.dp, AuraCyan.copy(alpha = 0.38f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                AuraCyan.copy(alpha = 0.28f),
                                AuraViolet.copy(alpha = 0.32f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = action.type.label,
                    tint = AuraCyan,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = action.summary,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuraInkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            FilledTonalButton(
                onClick = onRunAgain,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = AuraCyan.copy(alpha = 0.18f),
                    contentColor = AuraCyan
                ),
                modifier = Modifier.testTag("run_action_button")
            ) {
                Text(
                    text = stringResource(R.string.action_open),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

fun iconForAction(type: DeviceActionType): ImageVector = when (type) {
    DeviceActionType.SET_ALARM -> Icons.Rounded.Alarm
    DeviceActionType.SET_TIMER -> Icons.Rounded.Timer
    DeviceActionType.WEB_SEARCH -> Icons.Rounded.Search
    DeviceActionType.MAPS -> Icons.Rounded.Map
    DeviceActionType.YOUTUBE -> Icons.Rounded.PlayArrow
    DeviceActionType.DIAL -> Icons.Rounded.Call
    DeviceActionType.SMS -> Icons.Rounded.ChatBubbleOutline
    DeviceActionType.OPEN_SETTINGS -> Icons.Rounded.Settings
    DeviceActionType.OPEN_CAMERA -> Icons.Rounded.CameraAlt
    DeviceActionType.OPEN_CALENDAR -> Icons.Rounded.CalendarMonth
    DeviceActionType.LOCK_PHONE -> Icons.Rounded.Lock
    DeviceActionType.OPEN_VOICE_LOCK -> Icons.Rounded.VerifiedUser
}

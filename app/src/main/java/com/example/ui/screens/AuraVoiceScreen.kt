package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AuraSettings
import com.example.model.ActiveExchange
import com.example.model.AssistantPhase
import com.example.model.DEFAULT_QUICK_PROMPTS
import com.example.model.DeviceAction
import com.example.ui.components.ActionResultCard
import com.example.ui.components.AuraGlassCard
import com.example.ui.components.AuraOrb
import com.example.ui.components.StatusPill
import com.example.ui.theme.AuraBorderSubtle
import com.example.ui.theme.AuraCoral
import com.example.ui.theme.AuraCyan
import com.example.ui.theme.AuraInkPrimary
import com.example.ui.theme.AuraInkSecondary
import com.example.ui.theme.AuraInkTertiary
import com.example.ui.theme.AuraRose
import com.example.ui.theme.AuraSurface
import com.example.ui.theme.AuraSurfaceGlass
import com.example.ui.theme.AuraViolet

@Composable
fun AuraVoiceScreen(
    phase: AssistantPhase,
    rmsLevel: Float,
    partialTranscript: String,
    speechError: String?,
    exchange: ActiveExchange,
    settings: AuraSettings,
    isTypingMode: Boolean,
    draftInput: String,
    hasMicPermission: Boolean,
    onOrbClick: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onToggleTypingMode: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSendDraft: () -> Unit,
    onQuickPromptClick: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onReplayReply: (String) -> Unit,
    onRunAction: (DeviceAction) -> Unit,
    onResetExchange: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val copiedMsg = stringResource(R.string.copied_to_clipboard)
    val hasConversation = exchange.userPrompt.isNotBlank() ||
        exchange.assistantReply.isNotBlank() ||
        !exchange.errorMessage.isNullOrBlank()

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val compactHeight = maxHeight < 680.dp
        val orbDiameter = when {
            compactHeight -> 156.dp
            hasConversation -> 168.dp
            else -> 228.dp
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top minimal header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = AuraInkPrimary
                    )
                    StatusPill(phase = phase)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasConversation) {
                        IconButton(
                            onClick = onResetExchange,
                            modifier = Modifier.testTag("reset_exchange_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Start fresh conversation",
                                tint = AuraInkSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleAutoSpeak,
                        modifier = Modifier.testTag("toggle_mute_button")
                    ) {
                        Icon(
                            imageVector = if (settings.autoSpeak) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = stringResource(R.string.cd_toggle_mute),
                            tint = if (settings.autoSpeak) AuraCyan else AuraInkTertiary
                        )
                    }
                }
            }

            // Center voice stage + live transcript
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (hasConversation) Arrangement.Top else Arrangement.Center
            ) {
                Spacer(modifier = Modifier.height(if (hasConversation) 8.dp else 4.dp))

                AuraOrb(
                    phase = phase,
                    rmsLevel = rmsLevel,
                    hapticEnabled = settings.hapticFeedback,
                    onClick = onOrbClick,
                    orbSize = orbDiameter
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Dynamic caption beneath orb
                AnimatedContent(
                    targetState = Triple(phase, partialTranscript, speechError),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "orb_caption"
                ) { (activePhase, partial, err) ->
                    when {
                        activePhase == AssistantPhase.LISTENING -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = partial.ifBlank { "Listening… speak naturally" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (partial.isBlank()) AuraCyan else AuraInkPrimary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        activePhase == AssistantPhase.THINKING && exchange.assistantReply.isBlank() -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Thinking…",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AuraViolet
                                )
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .width(120.dp)
                                        .height(3.dp)
                                        .clip(CircleShape),
                                    color = AuraCyan,
                                    trackColor = AuraSurface
                                )
                            }
                        }
                        !err.isNullOrBlank() && activePhase == AssistantPhase.ERROR -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AuraCoral,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        !hasConversation -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                Text(
                                    text = "What can I help with?",
                                    style = MaterialTheme.typography.displayLarge,
                                    color = AuraInkPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Ask anything, set alarms or timers, check maps, or launch device settings hands-free.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AuraInkSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        else -> {
                            Text(
                                text = when (activePhase) {
                                    AssistantPhase.SPEAKING -> "Tap orb to interrupt & speak"
                                    else -> "Tap orb for a follow-up"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = AuraInkTertiary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Inline permission prompt if user hasn't granted microphone yet
                AnimatedVisibility(visible = !hasMicPermission && !isTypingMode && !hasConversation) {
                    Surface(
                        modifier = Modifier
                            .padding(top = 18.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = AuraSurfaceGlass,
                        border = BorderStroke(1.dp, AuraViolet.copy(alpha = 0.36f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.mic_permission_needed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AuraInkSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = onRequestMicPermission,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = AuraCyan.copy(alpha = 0.2f),
                                    contentColor = AuraCyan
                                ),
                                modifier = Modifier.testTag("allow_mic_button")
                            ) {
                                Text(text = stringResource(R.string.mic_permission_action))
                            }
                        }
                    }
                }

                // Active conversation glass transcript card
                AnimatedVisibility(
                    visible = hasConversation,
                    enter = fadeIn() + slideInVertically { it / 5 },
                    exit = fadeOut() + slideOutVertically { it / 5 }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (exchange.userPrompt.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(
                                        topStart = 20.dp,
                                        topEnd = 6.dp,
                                        bottomStart = 20.dp,
                                        bottomEnd = 20.dp
                                    ),
                                    color = AuraViolet.copy(alpha = 0.26f),
                                    border = BorderStroke(1.dp, AuraViolet.copy(alpha = 0.45f)),
                                    modifier = Modifier.widthIn(max = 320.dp)
                                ) {
                                    Text(
                                        text = exchange.userPrompt,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = AuraInkPrimary,
                                        modifier = Modifier.padding(
                                            horizontal = 16.dp,
                                            vertical = 11.dp
                                        )
                                    )
                                }
                            }
                        }

                        if (!exchange.errorMessage.isNullOrBlank()) {
                            AuraGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                highlighted = false
                            ) {
                                Text(
                                    text = "Unable to respond",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AuraCoral
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = exchange.errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AuraInkSecondary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                FilledTonalButton(
                                    onClick = { onQuickPromptClick(exchange.userPrompt) },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = AuraCoral.copy(alpha = 0.18f),
                                        contentColor = AuraCoral
                                    ),
                                    modifier = Modifier.testTag("retry_prompt_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Try again")
                                }
                            }
                        } else if (exchange.assistantReply.isNotBlank() || exchange.isStreaming) {
                            AuraGlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("assistant_reply_card"),
                                highlighted = true
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = AuraCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (exchange.isStreaming) "AURA · LIVE" else "AURA",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AuraCyan
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = exchange.assistantReply.ifBlank { "…" },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = AuraInkPrimary
                                )

                                if (!exchange.isStreaming && exchange.assistantReply.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (phase == AssistantPhase.SPEAKING) {
                                            IconButton(
                                                onClick = onStopSpeaking,
                                                modifier = Modifier.testTag("stop_speaking_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Stop,
                                                    contentDescription = stringResource(R.string.cd_stop_speaking),
                                                    tint = AuraRose,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        } else {
                                            IconButton(
                                                onClick = { onReplayReply(exchange.assistantReply) },
                                                modifier = Modifier.testTag("replay_reply_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                                    contentDescription = stringResource(R.string.cd_replay_reply),
                                                    tint = AuraInkSecondary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(exchange.assistantReply))
                                                onShowMessage(copiedMsg)
                                            },
                                            modifier = Modifier.testTag("copy_reply_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = stringResource(R.string.cd_copy_reply),
                                                tint = AuraInkSecondary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }

                                        IconButton(
                                            onClick = {
                                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, exchange.assistantReply)
                                                }
                                                context.startActivity(
                                                    Intent.createChooser(sendIntent, "Share reply")
                                                )
                                            },
                                            modifier = Modifier.testTag("share_reply_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = stringResource(R.string.cd_share_reply),
                                                tint = AuraInkSecondary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (exchange.action != null) {
                            ActionResultCard(
                                action = exchange.action,
                                statusMessage = exchange.actionExecutedMessage,
                                onRunAgain = { onRunAction(exchange.action) }
                            )
                        }
                    }
                }
            }

            // Contextual Quick Prompt Chips
            AnimatedVisibility(visible = settings.showSuggestions && !isTypingMode && phase != AssistantPhase.LISTENING) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    items(DEFAULT_QUICK_PROMPTS, key = { it.text }) { suggestion ->
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onQuickPromptClick(suggestion.text) }
                                .testTag("quick_prompt_${suggestion.tag.lowercase()}"),
                            shape = RoundedCornerShape(18.dp),
                            color = AuraSurfaceGlass,
                            border = BorderStroke(1.dp, AuraBorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = suggestion.tag.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AuraCyan,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = suggestion.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AuraInkPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Dual Input Dock (Voice / Type to Aura)
            AnimatedContent(
                targetState = isTypingMode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 12.dp),
                label = "input_dock_mode"
            ) { typing ->
                if (typing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = AuraSurfaceGlass,
                            border = BorderStroke(1.dp, AuraBorderSubtle)
                        ) {
                            IconButton(
                                onClick = onToggleTypingMode,
                                modifier = Modifier.testTag("switch_to_voice_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = stringResource(R.string.cd_toggle_voice),
                                    tint = AuraCyan
                                )
                            }
                        }

                        OutlinedTextField(
                            value = draftInput,
                            onValueChange = onDraftChange,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.hint_ask_anything),
                                    color = AuraInkTertiary
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(26.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = AuraSurfaceGlass,
                                unfocusedContainerColor = AuraSurfaceGlass,
                                focusedBorderColor = AuraCyan.copy(alpha = 0.7f),
                                unfocusedBorderColor = AuraBorderSubtle,
                                focusedTextColor = AuraInkPrimary,
                                unfocusedTextColor = AuraInkPrimary,
                                cursorColor = AuraCyan
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { onSendDraft() }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("typed_prompt_input")
                        )

                        Surface(
                            shape = CircleShape,
                            color = if (draftInput.isNotBlank()) AuraCyan else AuraSurface
                        ) {
                            IconButton(
                                onClick = onSendDraft,
                                enabled = draftInput.isNotBlank(),
                                modifier = Modifier.testTag("send_prompt_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.cd_send_message),
                                    tint = if (draftInput.isNotBlank()) Color(0xFF070811) else AuraInkTertiary
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = AuraSurfaceGlass,
                            border = BorderStroke(1.dp, AuraBorderSubtle)
                        ) {
                            IconButton(
                                onClick = onToggleTypingMode,
                                modifier = Modifier.testTag("switch_to_keyboard_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Keyboard,
                                    contentDescription = stringResource(R.string.cd_toggle_keyboard),
                                    tint = AuraInkSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Surface(
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .clip(CircleShape)
                                .clickable { onOrbClick() }
                                .testTag("mic_pill_button"),
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (phase == AssistantPhase.LISTENING) {
                                    AuraCyan.copy(alpha = 0.85f)
                                } else {
                                    AuraBorderSubtle
                                }
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(
                                        Brush.linearGradient(
                                            colors = if (phase == AssistantPhase.LISTENING) {
                                                listOf(
                                                    AuraCyan.copy(alpha = 0.30f),
                                                    AuraViolet.copy(alpha = 0.30f)
                                                )
                                            } else {
                                                listOf(AuraSurfaceGlass, AuraSurfaceGlass)
                                            }
                                        )
                                    )
                                    .padding(horizontal = 24.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (phase == AssistantPhase.LISTENING) {
                                            Icons.Rounded.GraphicEq
                                        } else {
                                            Icons.Rounded.Mic
                                        },
                                        contentDescription = null,
                                        tint = if (phase == AssistantPhase.LISTENING) AuraCyan else AuraInkPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = when (phase) {
                                            AssistantPhase.LISTENING -> "Tap to finish"
                                            AssistantPhase.SPEAKING -> "Stop & speak"
                                            AssistantPhase.THINKING -> "Cancel"
                                            else -> stringResource(R.string.hint_tap_to_speak)
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AuraInkPrimary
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

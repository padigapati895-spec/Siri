package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AuraSettings
import com.example.model.AssistantStyle
import com.example.model.DeviceActionType
import com.example.ui.components.AuraGlassCard
import com.example.ui.components.iconForAction
import com.example.ui.theme.AuraBorderActive
import com.example.ui.theme.AuraBorderSubtle
import com.example.ui.theme.AuraCoral
import com.example.ui.theme.AuraCyan
import com.example.ui.theme.AuraInkPrimary
import com.example.ui.theme.AuraInkSecondary
import com.example.ui.theme.AuraInkTertiary
import com.example.ui.theme.AuraMidnight
import com.example.ui.theme.AuraSurface
import com.example.ui.theme.AuraSurfaceGlass
import com.example.ui.theme.AuraViolet
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AuraSettings,
    onSetStyle: (AssistantStyle) -> Unit,
    onSetAutoSpeak: (Boolean) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetSpeechPitch: (Float) -> Unit,
    onSetHaptic: (Boolean) -> Unit,
    onSetShowSuggestions: (Boolean) -> Unit,
    onTestVoice: (String) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val voiceSample = stringResource(R.string.test_voice_sample)
    var showClearDialog by remember { mutableStateOf(false) }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = AuraMidnight,
            title = { Text(stringResource(R.string.clear_history_title), color = AuraInkPrimary) },
            text = { Text(stringResource(R.string.clear_history_message), color = AuraInkSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = AuraCoral)
                ) {
                    Text(stringResource(R.string.confirm_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel), color = AuraInkSecondary)
                }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = AuraInkPrimary,
                modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)
            )

            // Persona selection
            AuraGlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "ASSISTANT STYLE",
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraCyan
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistantStyle.entries.forEach { style ->
                        val selected = settings.assistantStyle == style
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSetStyle(style) }
                                .testTag("style_option_${style.name.lowercase()}"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) AuraCyan.copy(alpha = 0.12f) else AuraSurface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) AuraBorderActive else AuraBorderSubtle
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (selected) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.RadioButtonUnchecked
                                    },
                                    contentDescription = style.displayName,
                                    tint = if (selected) AuraCyan else AuraInkTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = style.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AuraInkPrimary
                                    )
                                    Text(
                                        text = style.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AuraInkSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Voice output controls
            AuraGlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "VOICE OUTPUT",
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraCyan
                )
                Spacer(modifier = Modifier.height(8.dp))

                SettingsSwitchRow(
                    title = "Speak replies automatically",
                    subtitle = "Read Aura's answers aloud right after responding",
                    checked = settings.autoSpeak,
                    onCheckedChange = onSetAutoSpeak,
                    testTag = "switch_auto_speak"
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Speech rate",
                        style = MaterialTheme.typography.bodyLarge,
                        color = AuraInkPrimary
                    )
                    Text(
                        text = String.format(Locale.US, "%.2f×", settings.speechRate),
                        style = MaterialTheme.typography.labelLarge,
                        color = AuraCyan
                    )
                }
                Slider(
                    value = settings.speechRate,
                    onValueChange = onSetSpeechRate,
                    valueRange = 0.7f..1.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = AuraCyan,
                        activeTrackColor = AuraCyan,
                        inactiveTrackColor = AuraSurface
                    ),
                    modifier = Modifier.testTag("slider_speech_rate")
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Voice pitch",
                        style = MaterialTheme.typography.bodyLarge,
                        color = AuraInkPrimary
                    )
                    Text(
                        text = String.format(Locale.US, "%.2f×", settings.speechPitch),
                        style = MaterialTheme.typography.labelLarge,
                        color = AuraViolet
                    )
                }
                Slider(
                    value = settings.speechPitch,
                    onValueChange = onSetSpeechPitch,
                    valueRange = 0.75f..1.35f,
                    colors = SliderDefaults.colors(
                        thumbColor = AuraViolet,
                        activeTrackColor = AuraViolet,
                        inactiveTrackColor = AuraSurface
                    ),
                    modifier = Modifier.testTag("slider_speech_pitch")
                )

                Spacer(modifier = Modifier.height(8.dp))

                FilledTonalButton(
                    onClick = { onTestVoice(voiceSample) },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = AuraCyan.copy(alpha = 0.16f),
                        contentColor = AuraCyan
                    ),
                    modifier = Modifier.testTag("test_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Preview Voice")
                }
            }

            // Interaction toggles
            AuraGlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "INTERACTION",
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraCyan
                )
                Spacer(modifier = Modifier.height(8.dp))

                SettingsSwitchRow(
                    title = "Haptic feedback",
                    subtitle = "Gentle vibration when tapping the voice orb",
                    checked = settings.hapticFeedback,
                    onCheckedChange = onSetHaptic,
                    testTag = "switch_haptics"
                )

                Spacer(modifier = Modifier.height(10.dp))

                SettingsSwitchRow(
                    title = "Quick prompt chips",
                    subtitle = "Show helpful command suggestions on the home stage",
                    checked = settings.showSuggestions,
                    onCheckedChange = onSetShowSuggestions,
                    testTag = "switch_suggestions"
                )
            }

            // Supported device actions overview
            AuraGlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "QUICK DEVICE ACTIONS",
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraCyan
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Try asking Aura naturally to trigger any of these Android actions:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AuraInkSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeviceActionType.entries.forEach { actionType ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AuraSurface,
                            border = BorderStroke(1.dp, AuraBorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = iconForAction(actionType),
                                    contentDescription = null,
                                    tint = AuraCyan,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = actionType.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AuraInkPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Privacy & reset
            AuraGlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "PRIVACY & STORAGE",
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraCyan
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Conversation history stays locally on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AuraInkSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = { showClearDialog = true },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = AuraCoral.copy(alpha = 0.16f),
                        contentColor = AuraCoral
                    ),
                    modifier = Modifier.testTag("settings_clear_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear local history")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = AuraInkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = AuraInkSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AuraMidnight,
                checkedTrackColor = AuraCyan,
                uncheckedThumbColor = AuraInkSecondary,
                uncheckedTrackColor = AuraSurface
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

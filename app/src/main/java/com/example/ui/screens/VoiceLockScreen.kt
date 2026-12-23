package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AssistantPhase
import com.example.security.OwnerVoiceProfile
import com.example.security.VerificationStrictness
import com.example.ui.components.AuraGlassCard
import com.example.ui.components.AuraOrb
import com.example.ui.theme.AuraBorderActive
import com.example.ui.theme.AuraBorderSubtle
import com.example.ui.theme.AuraCoral
import com.example.ui.theme.AuraCyan
import com.example.ui.theme.AuraInkPrimary
import com.example.ui.theme.AuraInkSecondary
import com.example.ui.theme.AuraInkTertiary
import com.example.ui.theme.AuraMidnight
import com.example.ui.theme.AuraMint
import com.example.ui.theme.AuraObsidian
import com.example.ui.theme.AuraSurface
import com.example.ui.theme.AuraSurfaceGlass
import com.example.ui.theme.AuraViolet

data class VoiceLockUiState(
    val profile: OwnerVoiceProfile? = null,
    val isAdminActive: Boolean = false,
    val isShieldLocked: Boolean = false,
    val isEnrolling: Boolean = false,
    val enrollmentSamplesCollected: Int = 0,
    val enrollmentOwnerDraft: String = "",
    val enrollmentPassphraseDraft: String = "Aura unlock my phone",
    val isRecording: Boolean = false,
    val recordLevel: Float = 0f,
    val recordProgress: Float = 0f,
    val lastMatchScore: Int? = null,
    val lastMatchPassed: Boolean? = null,
    val statusMessage: String? = null,
    val failedAttempts: Int = 0,
    val lockoutSecondsRemaining: Int = 0
)

const val REQUIRED_ENROLLMENT_SAMPLES = 3
const val MAX_FAILED_VOICE_ATTEMPTS = 5

@Composable
fun VoiceLockScreen(
    state: VoiceLockUiState,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onOwnerNameChange: (String) -> Unit,
    onPassphraseChange: (String) -> Unit,
    onStartEnrollment: () -> Unit,
    onCancelEnrollment: () -> Unit,
    onRecordEnrollmentSample: () -> Unit,
    onVerifyVoice: (unlockShield: Boolean) -> Unit,
    onSetStrictness: (VerificationStrictness) -> Unit,
    onSetLockOnLaunch: (Boolean) -> Unit,
    onLockShieldNow: () -> Unit,
    onClearVoiceprint: () -> Unit,
    onEnableDeviceAdmin: () -> Unit,
    onDisableDeviceAdmin: () -> Unit,
    onLockPhoneNow: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showRemoveDialog by remember { mutableStateOf(false) }

    if (showRemoveDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveDialog = false },
            containerColor = AuraMidnight,
            title = { Text("Remove owner voiceprint?", color = AuraInkPrimary) },
            text = {
                Text(
                    "This deletes your encrypted local voice profile and disables Aura's Voice Lock shield.",
                    color = AuraInkSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveDialog = false
                        onClearVoiceprint()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = AuraCoral)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveDialog = false }) {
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
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.voice_lock_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = AuraInkPrimary
                )
                val badgeColor = if (state.profile != null) AuraMint else AuraViolet
                Surface(
                    shape = CircleShape,
                    color = AuraSurfaceGlass,
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (state.profile != null) Icons.Rounded.VerifiedUser else Icons.Rounded.Security,
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (state.profile != null) "OWNER SET" else "NOT ENROLLED",
                            style = MaterialTheme.typography.labelMedium,
                            color = badgeColor
                        )
                    }
                }
            }

            // Live status banner if present
            AnimatedVisibility(visible = !state.statusMessage.isNullOrBlank()) {
                val isPositive = state.lastMatchPassed == true
                val isError = state.lastMatchPassed == false
                val accent = when {
                    isPositive -> AuraMint
                    isError -> AuraCoral
                    else -> AuraCyan
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = accent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = state.statusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuraInkPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Voice Enrollment Wizard OR Active Owner Profile Card
            if (state.profile == null || state.isEnrolling) {
                EnrollmentCard(
                    state = state,
                    hasMicPermission = hasMicPermission,
                    onRequestMicPermission = onRequestMicPermission,
                    onOwnerNameChange = onOwnerNameChange,
                    onPassphraseChange = onPassphraseChange,
                    onRecordSample = onRecordEnrollmentSample,
                    onCancel = if (state.profile != null) onCancelEnrollment else null
                )
            } else {
                ActiveOwnerCard(
                    profile = state.profile,
                    state = state,
                    hasMicPermission = hasMicPermission,
                    onRequestMicPermission = onRequestMicPermission,
                    onVerifyVoice = { onVerifyVoice(false) },
                    onLockShieldNow = onLockShieldNow,
                    onReEnroll = onStartEnrollment,
                    onRemove = { showRemoveDialog = true },
                    onSetStrictness = onSetStrictness,
                    onSetLockOnLaunch = onSetLockOnLaunch
                )
            }

            // Device Admin real OS screen lock card
            AuraGlassCard(
                modifier = Modifier.fillMaxWidth(),
                highlighted = state.isAdminActive
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "PHONE SCREEN LOCK",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraCyan
                    )
                    Text(
                        text = if (state.isAdminActive) "ACTIVE" else "PERMISSION NEEDED",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isAdminActive) AuraMint else AuraInkTertiary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (state.isAdminActive) {
                        "Screen Lock is active. Say \"Lock my phone\" to Aura or tap below to lock your Android screen immediately."
                    } else {
                        "Grant Screen Lock permission (Device Admin, lock-only) so Aura can physically lock your phone screen on command."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = AuraInkSecondary
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (state.isAdminActive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onLockPhoneNow,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AuraCyan,
                                contentColor = AuraObsidian
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lock_phone_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lock Screen")
                        }
                        OutlinedButton(
                            onClick = onDisableDeviceAdmin,
                            border = BorderStroke(1.dp, AuraBorderSubtle),
                            modifier = Modifier.testTag("disable_admin_button")
                        ) {
                            Text("Disable", color = AuraInkSecondary)
                        }
                    }
                } else {
                    Button(
                        onClick = onEnableDeviceAdmin,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AuraViolet,
                            contentColor = AuraInkPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("enable_admin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Enable Screen Lock Permission")
                    }
                }
            }

            // Honest Android security capabilities note
            AuraGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = AuraCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "HOW ANDROID LOCK & UNLOCK WORKS",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraCyan
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Your voiceprint stays encrypted on this device with Android Keystore—raw audio is discarded right after analysis and never leaves your phone. Android allows apps to lock your screen immediately, while unlocking the system PIN/fingerprint screen by voice alone is restricted by OS security to prevent voice replay attacks. Use Android's Extend Unlock (Smart Lock) or Voice Match settings alongside Aura's Voice Lock shield.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AuraInkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Settings.ACTION_SECURITY_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Exception) {
                        }
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = AuraCyan.copy(alpha = 0.14f),
                        contentColor = AuraCyan
                    ),
                    modifier = Modifier.testTag("open_security_settings_button")
                ) {
                    Text("Android Security Settings")
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun EnrollmentCard(
    state: VoiceLockUiState,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onOwnerNameChange: (String) -> Unit,
    onPassphraseChange: (String) -> Unit,
    onRecordSample: () -> Unit,
    onCancel: (() -> Unit)?
) {
    AuraGlassCard(
        modifier = Modifier.fillMaxWidth(),
        highlighted = true
    ) {
        Text(
            text = "ENROLL OWNER VOICEPRINT",
            style = MaterialTheme.typography.labelMedium,
            color = AuraCyan
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Record $REQUIRED_ENROLLMENT_SAMPLES short voice samples so Aura recognizes your unique voice timbre and pitch.",
            style = MaterialTheme.typography.bodyMedium,
            color = AuraInkSecondary
        )

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = state.enrollmentOwnerDraft,
            onValueChange = onOwnerNameChange,
            label = { Text("Owner name", color = AuraInkSecondary) },
            placeholder = { Text("e.g. Alex", color = AuraInkTertiary) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = AuraSurface,
                unfocusedContainerColor = AuraSurface,
                focusedBorderColor = AuraCyan,
                unfocusedBorderColor = AuraBorderSubtle,
                focusedTextColor = AuraInkPrimary,
                unfocusedTextColor = AuraInkPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("owner_name_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = state.enrollmentPassphraseDraft,
            onValueChange = onPassphraseChange,
            label = { Text("Unlock passphrase", color = AuraInkSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = AuraSurface,
                unfocusedContainerColor = AuraSurface,
                focusedBorderColor = AuraCyan,
                unfocusedBorderColor = AuraBorderSubtle,
                focusedTextColor = AuraInkPrimary,
                unfocusedTextColor = AuraInkPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voice_passphrase_input")
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Sample progress dots
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(REQUIRED_ENROLLMENT_SAMPLES) { index ->
                val done = index < state.enrollmentSamplesCollected
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if (done) AuraMint.copy(alpha = 0.16f) else AuraSurface,
                    border = BorderStroke(
                        1.dp,
                        if (done) AuraMint.copy(alpha = 0.5f) else AuraBorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (done) AuraMint else AuraInkTertiary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Take ${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (done) AuraMint else AuraInkSecondary
                        )
                    }
                }
            }
        }

        if (state.isRecording) {
            Spacer(modifier = Modifier.height(12.dp))
            LiveAudioMeter(level = state.recordLevel, progress = state.recordProgress)
        }

        Spacer(modifier = Modifier.height(14.dp))

        val canRecord = state.enrollmentOwnerDraft.isNotBlank() &&
            state.enrollmentPassphraseDraft.isNotBlank() &&
            !state.isRecording

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    if (hasMicPermission) onRecordSample() else onRequestMicPermission()
                },
                enabled = if (hasMicPermission) canRecord else !state.isRecording,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AuraCyan,
                    contentColor = AuraObsidian
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("record_voice_sample_button")
            ) {
                Icon(
                    imageVector = if (state.isRecording) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        state.isRecording -> "Listening…"
                        !hasMicPermission -> "Allow Mic to Enroll"
                        else -> "Record Sample ${state.enrollmentSamplesCollected + 1}/$REQUIRED_ENROLLMENT_SAMPLES"
                    }
                )
            }

            if (onCancel != null) {
                OutlinedButton(
                    onClick = onCancel,
                    border = BorderStroke(1.dp, AuraBorderSubtle)
                ) {
                    Text(stringResource(R.string.cancel), color = AuraInkSecondary)
                }
            }
        }
    }
}

@Composable
private fun ActiveOwnerCard(
    profile: OwnerVoiceProfile,
    state: VoiceLockUiState,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onVerifyVoice: () -> Unit,
    onLockShieldNow: () -> Unit,
    onReEnroll: () -> Unit,
    onRemove: () -> Unit,
    onSetStrictness: (VerificationStrictness) -> Unit,
    onSetLockOnLaunch: (Boolean) -> Unit
) {
    AuraGlassCard(
        modifier = Modifier.fillMaxWidth(),
        highlighted = true
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "OWNER VOICEPRINT",
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraMint
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = profile.ownerName,
                    style = MaterialTheme.typography.titleLarge,
                    color = AuraInkPrimary
                )
                Text(
                    text = "Phrase: \"${profile.passphrase}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AuraInkSecondary
                )
            }

            if (state.lastMatchScore != null) {
                val passed = state.lastMatchPassed == true
                val tint = if (passed) AuraMint else AuraCoral
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = tint.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, tint.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${state.lastMatchScore}%",
                            style = MaterialTheme.typography.titleLarge,
                            color = tint,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (passed) "MATCH" else "DENIED",
                            style = MaterialTheme.typography.labelSmall,
                            color = tint
                        )
                    }
                }
            }
        }

        if (state.isRecording) {
            Spacer(modifier = Modifier.height(12.dp))
            LiveAudioMeter(level = state.recordLevel, progress = state.recordProgress)
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    if (hasMicPermission) onVerifyVoice() else onRequestMicPermission()
                },
                enabled = !state.isRecording && state.lockoutSecondsRemaining == 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AuraCyan,
                    contentColor = AuraObsidian
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("test_voice_match_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    when {
                        state.lockoutSecondsRemaining > 0 -> "Wait ${state.lockoutSecondsRemaining}s"
                        state.isRecording -> "Matching…"
                        else -> "Test Match"
                    }
                )
            }

            FilledTonalButton(
                onClick = onLockShieldNow,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = AuraViolet.copy(alpha = 0.24f),
                    contentColor = AuraInkPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("lock_shield_now_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Lock Aura")
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "MATCH STRICTNESS",
            style = MaterialTheme.typography.labelSmall,
            color = AuraInkTertiary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VerificationStrictness.entries.forEach { level ->
                val selected = profile.strictness == level
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSetStrictness(level) }
                        .testTag("strictness_${level.name.lowercase()}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) AuraCyan.copy(alpha = 0.16f) else AuraSurface,
                    border = BorderStroke(1.dp, if (selected) AuraBorderActive else AuraBorderSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = level.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) AuraCyan else AuraInkPrimary
                        )
                        Text(
                            text = "${level.threshold}%+",
                            style = MaterialTheme.typography.labelSmall,
                            color = AuraInkTertiary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSetLockOnLaunch(!profile.lockAppOnLaunch) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lock Aura on launch",
                    style = MaterialTheme.typography.bodyLarge,
                    color = AuraInkPrimary
                )
                Text(
                    text = "Ask for owner voice before opening conversations",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AuraInkSecondary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = profile.lockAppOnLaunch,
                onCheckedChange = onSetLockOnLaunch,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AuraMidnight,
                    checkedTrackColor = AuraCyan,
                    uncheckedThumbColor = AuraInkSecondary,
                    uncheckedTrackColor = AuraSurface
                ),
                modifier = Modifier.testTag("switch_lock_on_launch")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                onClick = onReEnroll,
                modifier = Modifier.testTag("reenroll_voice_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = AuraCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Re-enroll", color = AuraCyan)
            }
            TextButton(
                onClick = onRemove,
                colors = ButtonDefaults.textButtonColors(contentColor = AuraCoral),
                modifier = Modifier.testTag("remove_voiceprint_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Remove")
            }
        }
    }
}

@Composable
private fun LiveAudioMeter(
    level: Float,
    progress: Float
) {
    val smoothLevel by animateFloatAsState(targetValue = level.coerceIn(0.05f, 1f), label = "mic_lvl")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeat(18) { idx ->
                val factor = 1f - (kotlin.math.abs(idx - 8.5f) / 10f)
                val barHeight = (8 + (28 * smoothLevel * factor)).dp
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(barHeight)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(AuraCyan, AuraViolet)
                            )
                        )
                )
            }
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape),
            color = AuraCyan,
            trackColor = AuraSurface
        )
    }
}

@Composable
fun VoiceLockOverlay(
    state: VoiceLockUiState,
    hasMicPermission: Boolean,
    hapticEnabled: Boolean,
    onRequestMicPermission: () -> Unit,
    onUnlockWithVoice: () -> Unit,
    onUseDeviceCredential: () -> Unit
) {
    // Prevent dismissing the lock overlay via back button.
    BackHandler { }

    val profile = state.profile ?: return
    val phase = when {
        state.isRecording -> AssistantPhase.LISTENING
        state.lastMatchPassed == false -> AssistantPhase.ERROR
        state.lastMatchPassed == true -> AssistantPhase.SPEAKING
        else -> AssistantPhase.IDLE
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xF8070811),
                        Color(0xFA0C1124),
                        Color(0xF8070811)
                    )
                )
            )
            .testTag("voice_lock_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = AuraSurfaceGlass,
                border = BorderStroke(1.dp, AuraCyan.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = AuraCyan,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "OWNER LOCKED",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuraCyan
                    )
                }
            }

            AuraOrb(
                phase = phase,
                rmsLevel = state.recordLevel,
                hapticEnabled = hapticEnabled,
                onClick = {
                    if (state.lockoutSecondsRemaining == 0 && !state.isRecording) {
                        if (hasMicPermission) onUnlockWithVoice() else onRequestMicPermission()
                    }
                },
                orbSize = 196.dp
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Welcome back, ${profile.ownerName}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AuraInkPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (state.isRecording) {
                        "Say \"${profile.passphrase}\""
                    } else {
                        "Tap the orb and say your passphrase to unlock"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = AuraInkSecondary,
                    textAlign = TextAlign.Center
                )
            }

            AnimatedVisibility(visible = state.isRecording, enter = fadeIn(), exit = fadeOut()) {
                LiveAudioMeter(level = state.recordLevel, progress = state.recordProgress)
            }

            if (!state.statusMessage.isNullOrBlank()) {
                val color = if (state.lastMatchPassed == false) AuraCoral else AuraCyan
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = color,
                    textAlign = TextAlign.Center
                )
            }

            if (state.lockoutSecondsRemaining > 0) {
                Text(
                    text = "Too many attempts. Try voice again in ${state.lockoutSecondsRemaining}s.",
                    style = MaterialTheme.typography.labelLarge,
                    color = AuraCoral,
                    textAlign = TextAlign.Center
                )
            }

            Button(
                onClick = {
                    if (hasMicPermission) onUnlockWithVoice() else onRequestMicPermission()
                },
                enabled = !state.isRecording && state.lockoutSecondsRemaining == 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AuraCyan,
                    contentColor = AuraObsidian
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("overlay_unlock_voice_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.LockOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        state.lockoutSecondsRemaining > 0 -> "Locked (${state.lockoutSecondsRemaining}s)"
                        state.isRecording -> "Verifying voice…"
                        !hasMicPermission -> "Allow Mic to Unlock"
                        else -> "Unlock with Voice"
                    }
                )
            }

            OutlinedButton(
                onClick = onUseDeviceCredential,
                border = BorderStroke(1.dp, AuraBorderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("overlay_pin_fallback_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = AuraInkSecondary,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Use Device PIN / Biometrics", color = AuraInkSecondary)
            }
        }
    }
}

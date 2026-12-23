package com.example

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppDestination
import com.example.security.DeviceLockController
import com.example.ui.screens.AuraVoiceScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceLockOverlay
import com.example.ui.screens.VoiceLockScreen
import com.example.ui.theme.AuraCyan
import com.example.ui.theme.AuraInkSecondary
import com.example.ui.theme.AuraObsidian
import com.example.ui.theme.AuraSurfaceGlass
import com.example.ui.theme.AuraTheme
import com.example.viewmodel.AuraViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            AuraTheme {
                AuraApp()
            }
        }
    }
}

private data class NavItemSpec(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    NavItemSpec(
        destination = AppDestination.AURA,
        labelRes = R.string.nav_aura,
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Rounded.AutoAwesome,
        testTag = "nav_aura"
    ),
    NavItemSpec(
        destination = AppDestination.HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history"
    ),
    NavItemSpec(
        destination = AppDestination.VOICE_LOCK,
        labelRes = R.string.nav_lock,
        selectedIcon = Icons.Rounded.Lock,
        unselectedIcon = Icons.Outlined.Lock,
        testTag = "nav_lock"
    ),
    NavItemSpec(
        destination = AppDestination.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

@Composable
private fun AuraApp(viewModel: AuraViewModel = viewModel()) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val phase by viewModel.phase.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.rmsLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val speechError by viewModel.speechError.collectAsStateWithLifecycle()
    val exchange by viewModel.exchange.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isTypingMode by viewModel.isTypingMode.collectAsStateWithLifecycle()
    val draftInput by viewModel.draftInput.collectAsStateWithLifecycle()
    val hasMicPermission by viewModel.hasMicPermission.collectAsStateWithLifecycle()
    val filteredConversations by viewModel.filteredConversations.collectAsStateWithLifecycle()
    val historySearch by viewModel.historySearch.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val voiceLockState by viewModel.voiceLockState.collectAsStateWithLifecycle()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setHasMicPermission(granted)
        if (granted) {
            if (!voiceLockState.isShieldLocked && destination != AppDestination.VOICE_LOCK) {
                viewModel.startVoiceAfterPermission()
            } else {
                viewModel.showMessage("Microphone enabled. Tap again to speak.")
            }
        } else {
            viewModel.showMessage("Microphone denied. You can still type to Aura.")
        }
    }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshDeviceAdminStatus()
        if (DeviceLockController.isAdminActive(context)) {
            viewModel.showMessage("Screen Lock enabled. Say \"Lock my phone\" anytime.")
        }
    }

    val deviceCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.unlockShieldViaDeviceCredential()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshDeviceAdminStatus()
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.setHasMicPermission(granted)
        viewModel.refreshDeviceAdminStatus()
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AuraObsidian)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_aura_backdrop_1797998802033),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.62f)
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = AuraSurfaceGlass,
                            windowInsets = WindowInsets.navigationBars,
                            tonalElevation = 0.dp
                        ) {
                            NAV_ITEMS.forEach { item ->
                                val selected = destination == item.destination
                                val label = stringResource(item.labelRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(item.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = AuraCyan,
                                        selectedTextColor = AuraCyan,
                                        indicatorColor = AuraCyan.copy(alpha = 0.16f),
                                        unselectedIconColor = AuraInkSecondary,
                                        unselectedTextColor = AuraInkSecondary
                                    ),
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .statusBarsPadding()
                        .imePadding()
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = AuraSurfaceGlass,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            NAV_ITEMS.forEach { item ->
                                val selected = destination == item.destination
                                val label = stringResource(item.labelRes)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(item.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = AuraCyan,
                                        selectedTextColor = AuraCyan,
                                        indicatorColor = AuraCyan.copy(alpha = 0.16f),
                                        unselectedIconColor = AuraInkSecondary,
                                        unselectedTextColor = AuraInkSecondary
                                    ),
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    AnimatedContent(
                        targetState = destination,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        modifier = Modifier.weight(1f),
                        label = "destination_switch"
                    ) { current ->
                        when (current) {
                            AppDestination.AURA -> AuraVoiceScreen(
                                phase = phase,
                                rmsLevel = rmsLevel,
                                partialTranscript = partialTranscript,
                                speechError = speechError,
                                exchange = exchange,
                                settings = settings,
                                isTypingMode = isTypingMode,
                                draftInput = draftInput,
                                hasMicPermission = hasMicPermission,
                                onOrbClick = {
                                    viewModel.onOrbClicked {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onRequestMicPermission = {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onToggleTypingMode = viewModel::toggleTypingMode,
                                onToggleAutoSpeak = { viewModel.setAutoSpeak(!settings.autoSpeak) },
                                onDraftChange = viewModel::updateDraftInput,
                                onSendDraft = viewModel::submitTypedDraft,
                                onQuickPromptClick = viewModel::submitPrompt,
                                onStopSpeaking = viewModel::stopSpeaking,
                                onReplayReply = viewModel::speakText,
                                onRunAction = viewModel::executeActionAgain,
                                onResetExchange = viewModel::resetExchange,
                                onShowMessage = viewModel::showMessage
                            )

                            AppDestination.HISTORY -> HistoryScreen(
                                items = filteredConversations,
                                searchQuery = historySearch,
                                onSearchChange = viewModel::updateHistorySearch,
                                onReplay = viewModel::speakText,
                                onReusePrompt = viewModel::submitPrompt,
                                onRunAction = viewModel::executeActionFromHistory,
                                onDeleteItem = viewModel::deleteConversation,
                                onClearAll = viewModel::clearHistory,
                                onShowMessage = viewModel::showMessage,
                                onBack = { viewModel.navigateTo(AppDestination.AURA) }
                            )

                            AppDestination.VOICE_LOCK -> VoiceLockScreen(
                                state = voiceLockState,
                                hasMicPermission = hasMicPermission,
                                onRequestMicPermission = {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onOwnerNameChange = viewModel::updateEnrollmentOwnerName,
                                onPassphraseChange = viewModel::updateEnrollmentPassphrase,
                                onStartEnrollment = viewModel::startVoiceReEnrollment,
                                onCancelEnrollment = viewModel::cancelVoiceReEnrollment,
                                onRecordEnrollmentSample = viewModel::recordEnrollmentSample,
                                onVerifyVoice = viewModel::verifyOwnerVoice,
                                onSetStrictness = viewModel::setVoiceStrictness,
                                onSetLockOnLaunch = viewModel::setLockAppOnLaunch,
                                onLockShieldNow = viewModel::lockShieldNow,
                                onClearVoiceprint = viewModel::clearOwnerVoiceprint,
                                onEnableDeviceAdmin = {
                                    deviceAdminLauncher.launch(
                                        DeviceLockController.buildEnableAdminIntent(context)
                                    )
                                },
                                onDisableDeviceAdmin = viewModel::disableDeviceAdmin,
                                onLockPhoneNow = viewModel::lockPhoneNow,
                                onBack = { viewModel.navigateTo(AppDestination.AURA) }
                            )

                            AppDestination.SETTINGS -> SettingsScreen(
                                settings = settings,
                                onSetStyle = viewModel::setAssistantStyle,
                                onSetAutoSpeak = viewModel::setAutoSpeak,
                                onSetSpeechRate = viewModel::setSpeechRate,
                                onSetSpeechPitch = viewModel::setSpeechPitch,
                                onSetHaptic = viewModel::setHapticFeedback,
                                onSetShowSuggestions = viewModel::setShowSuggestions,
                                onTestVoice = viewModel::testVoice,
                                onClearHistory = viewModel::clearHistory,
                                onBack = { viewModel.navigateTo(AppDestination.AURA) }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = voiceLockState.isShieldLocked && voiceLockState.profile != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            VoiceLockOverlay(
                state = voiceLockState,
                hasMicPermission = hasMicPermission,
                hapticEnabled = settings.hapticFeedback,
                onRequestMicPermission = {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                onUnlockWithVoice = { viewModel.verifyOwnerVoice(unlockShield = true) },
                onUseDeviceCredential = {
                    val keyguard = context.getSystemService(KeyguardManager::class.java)
                    @Suppress("DEPRECATION")
                    val credentialIntent = keyguard?.createConfirmDeviceCredentialIntent(
                        "Unlock Aura",
                        "Verify with your phone PIN, pattern, or biometrics"
                    )
                    if (credentialIntent != null) {
                        deviceCredentialLauncher.launch(credentialIntent)
                    } else {
                        viewModel.unlockShieldViaDeviceCredential()
                    }
                }
            )
        }
    }
}

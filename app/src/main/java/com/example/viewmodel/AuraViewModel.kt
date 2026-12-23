package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.actions.ActionExecutionResult
import com.example.actions.ActionTagParser
import com.example.actions.DeviceActionExecutor
import com.example.ai.AuraAiService
import com.example.data.AuraDatabase
import com.example.data.AuraPreferencesRepository
import com.example.data.AuraSettings
import com.example.data.ConversationEntity
import com.example.data.ConversationRepository
import com.example.model.ActiveExchange
import com.example.model.AppDestination
import com.example.model.AssistantPhase
import com.example.model.AssistantStyle
import com.example.model.DeviceAction
import com.example.model.DeviceActionType
import com.example.security.DeviceLockController
import com.example.security.OwnerVoiceProfile
import com.example.security.ScreenLockResult
import com.example.security.VerificationStrictness
import com.example.security.VoiceCaptureOutcome
import com.example.security.VoiceprintEngine
import com.example.security.VoiceprintStore
import com.example.ui.screens.MAX_FAILED_VOICE_ATTEMPTS
import com.example.ui.screens.REQUIRED_ENROLLMENT_SAMPLES
import com.example.ui.screens.VoiceLockUiState
import com.example.voice.SpeechRecognizerManager
import com.example.voice.VoiceSpeaker
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "AuraViewModel"

class AuraViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val aiService = AuraAiService()
    private val preferencesRepository = AuraPreferencesRepository(appContext)
    private val conversationRepository = ConversationRepository(
        AuraDatabase.getInstance(appContext).conversationDao()
    )
    private val speaker = VoiceSpeaker(appContext)
    private val voiceprintStore = VoiceprintStore(appContext)
    private val speechManager = SpeechRecognizerManager(appContext) { spokenText ->
        submitPrompt(spokenText)
    }

    private var activeInferenceJob: Job? = null
    private var voiceLockJob: Job? = null
    private var lockoutTimerJob: Job? = null
    private val pendingEnrollmentEmbeddings = mutableListOf<FloatArray>()

    private val _voiceLockState = MutableStateFlow(
        run {
            val loaded = voiceprintStore.load()
            VoiceLockUiState(
                profile = loaded,
                isAdminActive = DeviceLockController.isAdminActive(appContext),
                isShieldLocked = loaded?.lockAppOnLaunch == true,
                enrollmentOwnerDraft = loaded?.ownerName.orEmpty(),
                enrollmentPassphraseDraft = loaded?.passphrase ?: "Aura unlock my phone"
            )
        }
    )
    val voiceLockState: StateFlow<VoiceLockUiState> = _voiceLockState.asStateFlow()

    private val _destination = MutableStateFlow(AppDestination.AURA)
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()

    private val _isTypingMode = MutableStateFlow(false)
    val isTypingMode: StateFlow<Boolean> = _isTypingMode.asStateFlow()

    private val _draftInput = MutableStateFlow("")
    val draftInput: StateFlow<String> = _draftInput.asStateFlow()

    private val _exchange = MutableStateFlow(ActiveExchange())
    val exchange: StateFlow<ActiveExchange> = _exchange.asStateFlow()

    private val _historySearch = MutableStateFlow("")
    val historySearch: StateFlow<String> = _historySearch.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _hasMicPermission = MutableStateFlow(false)
    val hasMicPermission: StateFlow<Boolean> = _hasMicPermission.asStateFlow()

    val settings: StateFlow<AuraSettings> = preferencesRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AuraSettings()
    )

    val allConversations: StateFlow<List<ConversationEntity>> =
        conversationRepository.conversations.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val filteredConversations: StateFlow<List<ConversationEntity>> =
        combine(allConversations, _historySearch) { list, query ->
            val trimmed = query.trim()
            if (trimmed.isEmpty()) list
            else list.filter {
                it.userPrompt.contains(trimmed, ignoreCase = true) ||
                    it.assistantReply.contains(trimmed, ignoreCase = true)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val partialTranscript: StateFlow<String> = speechManager.partialText
    val rmsLevel: StateFlow<Float> = speechManager.rmsLevel
    val isSpeaking: StateFlow<Boolean> = speaker.isSpeaking
    val isListening: StateFlow<Boolean> = speechManager.isListening

    val phase: StateFlow<AssistantPhase> = combine(
        speechManager.isListening,
        _isGenerating,
        speaker.isSpeaking,
        _exchange,
        speechManager.error
    ) { listening, generating, speaking, currentExchange, speechErr ->
        when {
            listening -> AssistantPhase.LISTENING
            generating -> AssistantPhase.THINKING
            speaking -> AssistantPhase.SPEAKING
            !currentExchange.errorMessage.isNullOrBlank() || !speechErr.isNullOrBlank() ->
                AssistantPhase.ERROR
            else -> AssistantPhase.IDLE
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AssistantPhase.IDLE
    )

    val speechError: StateFlow<String?> = speechManager.error

    init {
        viewModelScope.launch {
            preferencesRepository.settings.collect { current ->
                speaker.updateVoiceParams(current.speechRate, current.speechPitch)
            }
        }
    }

    fun navigateTo(dest: AppDestination) {
        _destination.value = dest
    }

    fun setHasMicPermission(granted: Boolean) {
        _hasMicPermission.value = granted
    }

    fun toggleTypingMode() {
        val next = !_isTypingMode.value
        _isTypingMode.value = next
        if (next && speechManager.isListening.value) {
            speechManager.cancel()
        }
    }

    fun updateDraftInput(value: String) {
        _draftInput.value = value
    }

    fun updateHistorySearch(value: String) {
        _historySearch.value = value
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun onOrbClicked(onRequestMicPermission: () -> Unit) {
        speechManager.clearError()
        when (phase.value) {
            AssistantPhase.LISTENING -> {
                speechManager.stopListening()
            }
            AssistantPhase.SPEAKING -> {
                speaker.stop()
                if (_hasMicPermission.value) {
                    speechManager.startListening()
                } else {
                    onRequestMicPermission()
                }
            }
            AssistantPhase.THINKING -> {
                activeInferenceJob?.cancel()
                _isGenerating.value = false
                _exchange.update { it.copy(isStreaming = false) }
            }
            AssistantPhase.IDLE, AssistantPhase.ERROR -> {
                if (_hasMicPermission.value) {
                    speaker.stop()
                    speechManager.startListening()
                } else {
                    onRequestMicPermission()
                }
            }
        }
    }

    fun startVoiceAfterPermission() {
        speechManager.clearError()
        speaker.stop()
        speechManager.startListening()
    }

    fun stopSpeaking() {
        speaker.stop()
    }

    fun speakText(text: String) {
        speaker.speak(text)
    }

    fun submitTypedDraft() {
        val query = _draftInput.value.trim()
        if (query.isEmpty()) return
        _draftInput.value = ""
        submitPrompt(query)
    }

    fun submitPrompt(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return

        speechManager.cancel()
        speechManager.clearError()
        speaker.stop()
        activeInferenceJob?.cancel()

        _destination.value = AppDestination.AURA
        _exchange.value = ActiveExchange(
            userPrompt = prompt,
            assistantReply = "",
            isStreaming = true
        )
        _isGenerating.value = true

        activeInferenceJob = viewModelScope.launch {
            try {
                val recentEntities = conversationRepository.getRecentContext(limit = 10)
                val historyContent = recentEntities.flatMap { entry ->
                    listOf(
                        content("user") { text(entry.userPrompt) },
                        content("model") { text(entry.assistantReply) }
                    )
                }

                val currentStyle = settings.value.assistantStyle
                var firstVisibleChunk = true
                val rawResponse = aiService.streamReply(
                    userPrompt = prompt,
                    style = currentStyle,
                    history = historyContent
                ) { accumulatedRaw ->
                    val cleaned = ActionTagParser.stripForStreamingDisplay(accumulatedRaw)
                    if (cleaned.isNotEmpty()) {
                        if (firstVisibleChunk) {
                            firstVisibleChunk = false
                        }
                        _exchange.update {
                            it.copy(assistantReply = cleaned, isStreaming = true)
                        }
                    }
                }

                val parsed = ActionTagParser.parseFinal(rawResponse)
                val actionStatus = parsed.action?.let { action ->
                    when (action.type) {
                        DeviceActionType.OPEN_VOICE_LOCK -> {
                            _destination.value = AppDestination.VOICE_LOCK
                            if (_voiceLockState.value.profile != null) {
                                _voiceLockState.update { it.copy(isShieldLocked = true) }
                                "Voice Lock ready — speak to unlock"
                            } else {
                                "Enroll your voiceprint in Voice Lock"
                            }
                        }
                        else -> when (val result = DeviceActionExecutor.execute(appContext, action)) {
                            is ActionExecutionResult.Success -> result.message
                            is ActionExecutionResult.Unavailable -> result.message
                        }
                    }
                }

                _exchange.value = ActiveExchange(
                    userPrompt = prompt,
                    assistantReply = parsed.displayText,
                    action = parsed.action,
                    actionExecutedMessage = actionStatus,
                    isStreaming = false
                )
                _isGenerating.value = false

                conversationRepository.save(
                    ConversationEntity(
                        userPrompt = prompt,
                        assistantReply = parsed.displayText,
                        actionType = parsed.action?.type?.wireName,
                        actionPrimaryArg = parsed.action?.primaryArg,
                        actionSecondaryArg = parsed.action?.secondaryArg,
                        actionExtraArg = parsed.action?.extraArg,
                        actionSummary = parsed.action?.summary
                    )
                )

                if (settings.value.autoSpeak) {
                    speaker.speak(parsed.displayText)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Assistant response timed out", e)
                _isGenerating.value = false
                _exchange.update {
                    it.copy(
                        isStreaming = false,
                        errorMessage = "That took too long. Check your connection and try again."
                    )
                }
            } catch (e: CancellationException) {
                _isGenerating.value = false
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Assistant inference failed", e)
                _isGenerating.value = false
                _exchange.update {
                    it.copy(
                        isStreaming = false,
                        errorMessage = e.localizedMessage
                            ?: "Couldn't reach Aura right now. Please try again."
                    )
                }
            }
        }
    }

    fun executeActionAgain(action: DeviceAction) {
        if (action.type == DeviceActionType.OPEN_VOICE_LOCK) {
            _destination.value = AppDestination.VOICE_LOCK
            return
        }
        when (val result = DeviceActionExecutor.execute(appContext, action)) {
            is ActionExecutionResult.Success -> {
                _exchange.update { it.copy(actionExecutedMessage = result.message) }
                _snackbarMessage.value = result.message
            }
            is ActionExecutionResult.Unavailable -> {
                _exchange.update { it.copy(actionExecutedMessage = result.message) }
                _snackbarMessage.value = result.message
            }
        }
    }

    fun executeActionFromHistory(item: ConversationEntity) {
        val type = item.actionType?.let(DeviceActionType::fromWireName) ?: return
        val action = DeviceAction(
            type = type,
            primaryArg = item.actionPrimaryArg.orEmpty(),
            secondaryArg = item.actionSecondaryArg.orEmpty(),
            extraArg = item.actionExtraArg.orEmpty(),
            summary = item.actionSummary ?: type.label
        )
        executeActionAgain(action)
    }

    fun resetExchange() {
        speaker.stop()
        speechManager.cancel()
        speechManager.clearError()
        _exchange.value = ActiveExchange()
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            conversationRepository.deleteById(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            conversationRepository.clearAll()
            _snackbarMessage.value = "Conversation history cleared"
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoSpeak(enabled)
            if (!enabled) speaker.stop()
        }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch {
            preferencesRepository.setSpeechRate(rate)
        }
    }

    fun setSpeechPitch(pitch: Float) {
        viewModelScope.launch {
            preferencesRepository.setSpeechPitch(pitch)
        }
    }

    fun setAssistantStyle(style: AssistantStyle) {
        viewModelScope.launch {
            preferencesRepository.setAssistantStyle(style)
        }
    }

    fun setHapticFeedback(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHapticFeedback(enabled)
        }
    }

    fun setShowSuggestions(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowSuggestions(enabled)
        }
    }

    fun testVoice(sample: String) {
        speaker.speak(sample)
    }

    // --- Owner Voice Lock & Device Admin Controls ---

    fun refreshDeviceAdminStatus() {
        _voiceLockState.update {
            it.copy(isAdminActive = DeviceLockController.isAdminActive(appContext))
        }
    }

    fun updateEnrollmentOwnerName(value: String) {
        _voiceLockState.update { it.copy(enrollmentOwnerDraft = value) }
    }

    fun updateEnrollmentPassphrase(value: String) {
        _voiceLockState.update { it.copy(enrollmentPassphraseDraft = value) }
    }

    fun startVoiceReEnrollment() {
        pendingEnrollmentEmbeddings.clear()
        _voiceLockState.update {
            it.copy(
                isEnrolling = true,
                enrollmentSamplesCollected = 0,
                enrollmentOwnerDraft = it.profile?.ownerName.orEmpty(),
                enrollmentPassphraseDraft = it.profile?.passphrase ?: "Aura unlock my phone",
                lastMatchScore = null,
                lastMatchPassed = null,
                statusMessage = null
            )
        }
    }

    fun cancelVoiceReEnrollment() {
        voiceLockJob?.cancel()
        pendingEnrollmentEmbeddings.clear()
        _voiceLockState.update {
            it.copy(
                isEnrolling = false,
                isRecording = false,
                recordLevel = 0f,
                recordProgress = 0f,
                enrollmentSamplesCollected = 0,
                statusMessage = null
            )
        }
    }

    fun recordEnrollmentSample() {
        val current = _voiceLockState.value
        val owner = current.enrollmentOwnerDraft.trim()
        val phrase = current.enrollmentPassphraseDraft.trim()
        if (owner.isEmpty() || phrase.isEmpty()) {
            _voiceLockState.update {
                it.copy(statusMessage = "Enter your name and unlock passphrase first.")
            }
            return
        }

        speechManager.cancel()
        speaker.stop()
        voiceLockJob?.cancel()

        voiceLockJob = viewModelScope.launch {
            _voiceLockState.update {
                it.copy(
                    isRecording = true,
                    recordLevel = 0f,
                    recordProgress = 0f,
                    lastMatchPassed = null,
                    statusMessage = "Speak clearly: \"$phrase\""
                )
            }

            when (
                val outcome = VoiceprintEngine.recordAndExtract(
                    durationMs = 2600L,
                    onLevel = { lvl -> _voiceLockState.update { it.copy(recordLevel = lvl) } },
                    onProgress = { prog -> _voiceLockState.update { it.copy(recordProgress = prog) } }
                )
            ) {
                is VoiceCaptureOutcome.Error -> {
                    _voiceLockState.update {
                        it.copy(
                            isRecording = false,
                            recordLevel = 0f,
                            recordProgress = 0f,
                            statusMessage = outcome.message
                        )
                    }
                }
                is VoiceCaptureOutcome.Captured -> {
                    pendingEnrollmentEmbeddings.add(outcome.result.embedding)
                    val count = pendingEnrollmentEmbeddings.size
                    if (count >= REQUIRED_ENROLLMENT_SAMPLES) {
                        val avg = VoiceprintEngine.averageEmbeddings(pendingEnrollmentEmbeddings)
                        val existing = _voiceLockState.value.profile
                        val newProfile = OwnerVoiceProfile(
                            ownerName = owner,
                            passphrase = phrase,
                            embedding = avg,
                            sampleCount = count,
                            strictness = existing?.strictness ?: VerificationStrictness.BALANCED,
                            lockAppOnLaunch = existing?.lockAppOnLaunch ?: false
                        )
                        val saved = voiceprintStore.save(newProfile)
                        pendingEnrollmentEmbeddings.clear()
                        _voiceLockState.update {
                            it.copy(
                                profile = if (saved) newProfile else it.profile,
                                isEnrolling = false,
                                isRecording = false,
                                recordLevel = 0f,
                                recordProgress = 0f,
                                enrollmentSamplesCollected = 0,
                                lastMatchPassed = saved,
                                statusMessage = if (saved) {
                                    "Owner voiceprint enrolled for $owner."
                                } else {
                                    "Could not save encrypted voiceprint on this device."
                                }
                            )
                        }
                        if (saved && settings.value.autoSpeak) {
                            speaker.speak("Owner voiceprint saved for $owner.")
                        }
                    } else {
                        _voiceLockState.update {
                            it.copy(
                                isRecording = false,
                                recordLevel = 0f,
                                recordProgress = 0f,
                                enrollmentSamplesCollected = count,
                                statusMessage = "Sample $count captured. Record ${REQUIRED_ENROLLMENT_SAMPLES - count} more."
                            )
                        }
                    }
                }
            }
        }
    }

    fun verifyOwnerVoice(unlockShield: Boolean) {
        val current = _voiceLockState.value
        val profile = current.profile ?: return
        if (current.lockoutSecondsRemaining > 0 || current.isRecording) return

        speechManager.cancel()
        speaker.stop()
        voiceLockJob?.cancel()

        voiceLockJob = viewModelScope.launch {
            _voiceLockState.update {
                it.copy(
                    isRecording = true,
                    recordLevel = 0f,
                    recordProgress = 0f,
                    lastMatchPassed = null,
                    statusMessage = "Listening for ${profile.ownerName}'s voice…"
                )
            }

            when (
                val outcome = VoiceprintEngine.recordAndExtract(
                    durationMs = 2600L,
                    onLevel = { lvl -> _voiceLockState.update { it.copy(recordLevel = lvl) } },
                    onProgress = { prog -> _voiceLockState.update { it.copy(recordProgress = prog) } }
                )
            ) {
                is VoiceCaptureOutcome.Error -> {
                    _voiceLockState.update {
                        it.copy(
                            isRecording = false,
                            recordLevel = 0f,
                            recordProgress = 0f,
                            statusMessage = outcome.message
                        )
                    }
                }
                is VoiceCaptureOutcome.Captured -> {
                    val score = VoiceprintEngine.computeMatchScore(
                        profile.embedding,
                        outcome.result.embedding
                    )
                    val passed = score >= profile.strictness.threshold
                    if (passed) {
                        lockoutTimerJob?.cancel()
                        _voiceLockState.update {
                            it.copy(
                                isRecording = false,
                                recordLevel = 0f,
                                recordProgress = 0f,
                                lastMatchScore = score,
                                lastMatchPassed = true,
                                failedAttempts = 0,
                                lockoutSecondsRemaining = 0,
                                isShieldLocked = if (unlockShield) false else it.isShieldLocked,
                                statusMessage = if (unlockShield) {
                                    "Unlocked · Welcome back, ${profile.ownerName} ($score%)"
                                } else {
                                    "Owner voice verified ($score% match)"
                                }
                            )
                        }
                        if (unlockShield) {
                            _snackbarMessage.value = "Welcome back, ${profile.ownerName}"
                            if (settings.value.autoSpeak) {
                                speaker.speak("Welcome back, ${profile.ownerName}.")
                            }
                        }
                    } else {
                        val fails = current.failedAttempts + 1
                        val startCooldown = fails >= MAX_FAILED_VOICE_ATTEMPTS
                        _voiceLockState.update {
                            it.copy(
                                isRecording = false,
                                recordLevel = 0f,
                                recordProgress = 0f,
                                lastMatchScore = score,
                                lastMatchPassed = false,
                                failedAttempts = if (startCooldown) 0 else fails,
                                statusMessage = if (startCooldown) {
                                    "Voice didn't match ($score%). Cooldown active—or use Device PIN."
                                } else {
                                    "Voice not recognized ($score% match, need ${profile.strictness.threshold}%+)."
                                }
                            )
                        }
                        if (startCooldown) {
                            startLockoutCooldown(30)
                        }
                    }
                }
            }
        }
    }

    private fun startLockoutCooldown(seconds: Int) {
        lockoutTimerJob?.cancel()
        lockoutTimerJob = viewModelScope.launch {
            for (remaining in seconds downTo 1) {
                _voiceLockState.update { it.copy(lockoutSecondsRemaining = remaining) }
                delay(1000L)
            }
            _voiceLockState.update { it.copy(lockoutSecondsRemaining = 0) }
        }
    }

    fun setVoiceStrictness(strictness: VerificationStrictness) {
        val current = _voiceLockState.value.profile ?: return
        val updated = current.copy(strictness = strictness)
        voiceprintStore.save(updated)
        _voiceLockState.update {
            it.copy(
                profile = updated,
                statusMessage = "Strictness set to ${strictness.label} (${strictness.threshold}%+)."
            )
        }
    }

    fun setLockAppOnLaunch(enabled: Boolean) {
        val current = _voiceLockState.value.profile ?: return
        val updated = current.copy(lockAppOnLaunch = enabled)
        voiceprintStore.save(updated)
        _voiceLockState.update { it.copy(profile = updated) }
    }

    fun lockShieldNow() {
        val profile = _voiceLockState.value.profile ?: return
        speechManager.cancel()
        speaker.stop()
        _voiceLockState.update {
            it.copy(
                isShieldLocked = true,
                lastMatchPassed = null,
                statusMessage = "Locked for ${profile.ownerName}"
            )
        }
    }

    fun unlockShieldViaDeviceCredential() {
        lockoutTimerJob?.cancel()
        _voiceLockState.update {
            it.copy(
                isShieldLocked = false,
                failedAttempts = 0,
                lockoutSecondsRemaining = 0,
                lastMatchPassed = true,
                statusMessage = "Unlocked with device credential"
            )
        }
        _snackbarMessage.value = "Aura unlocked"
    }

    fun clearOwnerVoiceprint() {
        voiceLockJob?.cancel()
        lockoutTimerJob?.cancel()
        pendingEnrollmentEmbeddings.clear()
        voiceprintStore.clear()
        _voiceLockState.update {
            VoiceLockUiState(
                isAdminActive = DeviceLockController.isAdminActive(appContext),
                statusMessage = "Owner voiceprint removed."
            )
        }
    }

    fun disableDeviceAdmin() {
        DeviceLockController.disableAdmin(appContext)
        refreshDeviceAdminStatus()
        _snackbarMessage.value = "Screen Lock permission disabled"
    }

    fun lockPhoneNow() {
        when (val res = DeviceLockController.lockScreenNow(appContext)) {
            ScreenLockResult.Locked -> {
                if (_voiceLockState.value.profile != null) {
                    _voiceLockState.update { it.copy(isShieldLocked = true) }
                }
            }
            ScreenLockResult.AdminNotEnabled -> {
                refreshDeviceAdminStatus()
                _snackbarMessage.value = "Enable Screen Lock permission first"
            }
            is ScreenLockResult.Failed -> _snackbarMessage.value = res.message
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeInferenceJob?.cancel()
        voiceLockJob?.cancel()
        lockoutTimerJob?.cancel()
        speechManager.release()
        speaker.release()
    }
}

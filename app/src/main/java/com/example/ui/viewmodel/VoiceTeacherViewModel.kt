package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.GeminiTutorRepository
import com.example.data.firebase.LiveVoiceEngine
import com.example.data.firebase.LiveVoiceEvent
import com.example.data.firebase.TutorChatMessage
import com.example.data.firebase.sanitizeErrorForStudent
import com.example.data.model.AcademicGroup
import com.example.data.model.ClassLevel
import com.example.data.model.PreferredLanguage
import com.example.data.model.VoiceGender
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class VoiceCallStatus(val label: String) {
    IDLE("Tap Start Voice Call to talk live"),
    CONNECTING("Connecting live call..."),
    LISTENING("Listening live — speak anytime..."),
    PROCESSING("Thinking..."),
    SPEAKING("Teacher speaking (speak anytime to interrupt)"),
    ERROR("Connection / Audio issue")
}

data class VoiceTeacherUiState(
    val isCallActive: Boolean = false,
    val isLiveVoiceMode: Boolean = false,
    val status: VoiceCallStatus = VoiceCallStatus.IDLE,
    val isMicMuted: Boolean = false,
    val isSpeakerMuted: Boolean = false,
    val isHandsFreeLoopEnabled: Boolean = true,
    val autoRestartListeningTick: Int = 0,
    val micAmplitude: Float = 0f,
    val preferredLanguage: PreferredLanguage = PreferredLanguage.ENGLISH,
    val selectedVoiceGender: VoiceGender = VoiceGender.FEMALE,
    val voiceFallbackNotice: String? = null,
    val speechRecognitionAvailable: Boolean = true,
    val partialTranscript: String = "",
    val turns: List<TutorChatMessage> = emptyList(),
    val pendingSpokenReply: String? = null,
    val errorMessage: String? = null
) {
    val activeModeLabel: String
        get() = when {
            isCallActive && isLiveVoiceMode -> "Live Audio Call"
            isCallActive -> "Turn-Based Voice (Streaming Fallback)"
            else -> "Ready"
        }
}

class VoiceTeacherViewModel(
    private val geminiRepo: GeminiTutorRepository = GeminiTutorRepository(),
    private val liveVoiceEngine: LiveVoiceEngine? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(VoiceTeacherUiState())
    val uiState: StateFlow<VoiceTeacherUiState> = _uiState.asStateFlow()

    private var activeReplyJob: Job? = null
    private var liveConnectJob: Job? = null
    private var activeAiLiveTurnId: String? = null
    private var activeClassLevel: ClassLevel = ClassLevel.CLASS_9
    private var activeAcademicGroup: AcademicGroup = AcademicGroup.SCIENCE_BIO

    init {
        viewModelScope.launch {
            geminiRepo.warmUpConnection()
        }
        if (liveVoiceEngine != null) {
            viewModelScope.launch {
                liveVoiceEngine.micAmplitude.collect { level ->
                    _uiState.update { state ->
                        if (state.isCallActive && state.isLiveVoiceMode) {
                            state.copy(micAmplitude = level)
                        } else {
                            state
                        }
                    }
                }
            }
            viewModelScope.launch {
                liveVoiceEngine.events.collect { event ->
                    handleLiveVoiceEvent(event)
                }
            }
        }
    }

    val supportsRealtimeVoiceCall: Boolean
        get() = liveVoiceEngine != null

    fun setLanguage(language: PreferredLanguage) {
        val state = _uiState.value
        if (state.preferredLanguage == language) return
        val wasLive = state.isCallActive && state.isLiveVoiceMode
        _uiState.update { it.copy(preferredLanguage = language, voiceFallbackNotice = null) }
        if (wasLive) {
            startLiveCall(activeClassLevel, activeAcademicGroup)
        }
    }

    fun setVoiceGender(gender: VoiceGender) {
        val state = _uiState.value
        if (state.selectedVoiceGender == gender) return
        val wasLive = state.isCallActive && state.isLiveVoiceMode
        _uiState.update { it.copy(selectedVoiceGender = gender, voiceFallbackNotice = null) }
        if (wasLive) {
            startLiveCall(activeClassLevel, activeAcademicGroup)
        }
    }

    fun toggleHandsFreeLoop() {
        _uiState.update { it.copy(isHandsFreeLoopEnabled = !it.isHandsFreeLoopEnabled) }
    }

    fun setVoiceFallbackNotice(notice: String?) {
        _uiState.update { it.copy(voiceFallbackNotice = notice) }
    }

    fun setSpeechRecognitionAvailable(available: Boolean) {
        _uiState.update { it.copy(speechRecognitionAvailable = available) }
    }

    fun startCall() {
        _uiState.update {
            it.copy(
                isCallActive = true,
                isLiveVoiceMode = false,
                status = VoiceCallStatus.IDLE,
                errorMessage = null
            )
        }
    }

    fun startLiveCall(
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        onFallbackToPushToTalk: (() -> Unit)? = null
    ) {
        activeClassLevel = classLevel
        activeAcademicGroup = academicGroup

        val engine = liveVoiceEngine
        if (engine == null) {
            startCall()
            onFallbackToPushToTalk?.invoke()
            return
        }

        liveConnectJob?.cancel()
        activeReplyJob?.cancel()
        activeAiLiveTurnId = null

        _uiState.update {
            it.copy(
                isCallActive = true,
                isLiveVoiceMode = true,
                isMicMuted = false,
                status = VoiceCallStatus.CONNECTING,
                partialTranscript = "",
                pendingSpokenReply = null,
                errorMessage = null
            )
        }

        liveConnectJob = viewModelScope.launch {
            val lang = _uiState.value.preferredLanguage
            val gender = _uiState.value.selectedVoiceGender
            engine.setMicMuted(false)
            engine.setSpeakerMuted(_uiState.value.isSpeakerMuted)
            val result = engine.startSession(classLevel, academicGroup, lang, gender)
            result.onFailure { err ->
                val friendly = sanitizeErrorForStudent(
                    err,
                    "Live voice call could not connect. You can still type or tap Mic below."
                )
                activeAiLiveTurnId = null
                _uiState.update {
                    it.copy(
                        isCallActive = onFallbackToPushToTalk != null,
                        isLiveVoiceMode = false,
                        status = if (onFallbackToPushToTalk != null) VoiceCallStatus.IDLE else VoiceCallStatus.ERROR,
                        errorMessage = if (onFallbackToPushToTalk != null) null else friendly
                    )
                }
                onFallbackToPushToTalk?.invoke()
            }
        }
    }

    private fun handleLiveVoiceEvent(event: LiveVoiceEvent) {
        when (event) {
            LiveVoiceEvent.Connected -> {
                _uiState.update {
                    it.copy(
                        isCallActive = true,
                        isLiveVoiceMode = true,
                        status = VoiceCallStatus.LISTENING,
                        errorMessage = null
                    )
                }
            }

            is LiveVoiceEvent.UserSpeechDelta -> {
                val delta = event.text
                if (delta.isEmpty()) return
                _uiState.update { state ->
                    val finalizedTurns = finalizeActiveAiTurnLocked(state.turns)
                    val combinedPartial = appendTranscriptDelta(state.partialTranscript, delta)
                    state.copy(
                        turns = finalizedTurns,
                        partialTranscript = combinedPartial,
                        status = VoiceCallStatus.LISTENING,
                        errorMessage = null
                    )
                }
            }

            LiveVoiceEvent.AiAudioActivity -> {
                _uiState.update { state ->
                    val withCommittedUser = commitPartialUserTurnIfPresent(state.turns, state.partialTranscript)
                    state.copy(
                        turns = withCommittedUser,
                        partialTranscript = "",
                        status = if (state.isSpeakerMuted) state.status else VoiceCallStatus.SPEAKING
                    )
                }
            }

            is LiveVoiceEvent.AiSpeechDelta -> {
                val delta = event.text
                if (delta.isEmpty()) return
                _uiState.update { state ->
                    val baseTurns = commitPartialUserTurnIfPresent(state.turns, state.partialTranscript)
                    val turnId = activeAiLiveTurnId ?: UUID.randomUUID().toString().also {
                        activeAiLiveTurnId = it
                    }
                    val existingIdx = baseTurns.indexOfFirst { it.id == turnId }
                    val updatedTurns = if (existingIdx >= 0) {
                        baseTurns.toMutableList().apply {
                            val existing = this[existingIdx]
                            this[existingIdx] = existing.copy(
                                text = appendTranscriptDelta(existing.text, delta),
                                isStreaming = true
                            )
                        }
                    } else {
                        baseTurns + TutorChatMessage(
                            id = turnId,
                            isUser = false,
                            text = delta.trimStart(),
                            isStreaming = true
                        )
                    }
                    state.copy(
                        turns = updatedTurns,
                        partialTranscript = "",
                        status = if (state.isSpeakerMuted) VoiceCallStatus.LISTENING else VoiceCallStatus.SPEAKING,
                        errorMessage = null
                    )
                }
            }

            LiveVoiceEvent.Interrupted -> {
                _uiState.update { state ->
                    val finalized = finalizeActiveAiTurnLocked(state.turns)
                    state.copy(
                        turns = finalized,
                        status = if (state.isCallActive) VoiceCallStatus.LISTENING else VoiceCallStatus.IDLE
                    )
                }
            }

            LiveVoiceEvent.TurnComplete -> {
                _uiState.update { state ->
                    val withUser = commitPartialUserTurnIfPresent(state.turns, state.partialTranscript)
                    val finalized = finalizeActiveAiTurnLocked(withUser)
                    state.copy(
                        turns = finalized,
                        partialTranscript = "",
                        status = if (state.isCallActive) VoiceCallStatus.LISTENING else VoiceCallStatus.IDLE
                    )
                }
            }

            is LiveVoiceEvent.Disconnected -> {
                liveConnectJob?.cancel()
                _uiState.update { state ->
                    val withUser = commitPartialUserTurnIfPresent(state.turns, state.partialTranscript)
                    val finalized = finalizeActiveAiTurnLocked(withUser)
                    state.copy(
                        isCallActive = false,
                        isLiveVoiceMode = false,
                        micAmplitude = 0f,
                        turns = finalized,
                        partialTranscript = "",
                        status = VoiceCallStatus.IDLE,
                        errorMessage = event.message
                    )
                }
            }

            is LiveVoiceEvent.Error -> {
                liveConnectJob?.cancel()
                val friendly = sanitizeErrorForStudent(
                    null,
                    event.message.ifBlank { "Live voice call connection lost. Please try again." }
                )
                _uiState.update { state ->
                    val withUser = commitPartialUserTurnIfPresent(state.turns, state.partialTranscript)
                    val finalized = finalizeActiveAiTurnLocked(withUser)
                    state.copy(
                        isCallActive = false,
                        isLiveVoiceMode = false,
                        micAmplitude = 0f,
                        turns = finalized,
                        partialTranscript = "",
                        status = VoiceCallStatus.ERROR,
                        errorMessage = friendly
                    )
                }
            }
        }
    }

    private fun commitPartialUserTurnIfPresent(
        turns: List<TutorChatMessage>,
        partial: String
    ): List<TutorChatMessage> {
        val cleaned = partial.trim()
        if (cleaned.isBlank()) return turns
        return turns + TutorChatMessage(isUser = true, text = cleaned)
    }

    private fun finalizeActiveAiTurnLocked(
        turns: List<TutorChatMessage>
    ): List<TutorChatMessage> {
        val currentId = activeAiLiveTurnId ?: return turns
        activeAiLiveTurnId = null
        return turns
            .map { msg -> if (msg.id == currentId) msg.copy(isStreaming = false, text = msg.text.trim()) else msg }
            .filterNot { it.id == currentId && it.text.isBlank() }
    }

    fun endCall() {
        liveConnectJob?.cancel()
        activeReplyJob?.cancel()
        viewModelScope.launch {
            runCatching { liveVoiceEngine?.stopSession() }
        }
        _uiState.update { state ->
            val withUser = commitPartialUserTurnIfPresent(state.turns, state.partialTranscript)
            val finalized = finalizeActiveAiTurnLocked(withUser)
            state.copy(
                isCallActive = false,
                isLiveVoiceMode = false,
                isMicMuted = false,
                micAmplitude = 0f,
                turns = finalized,
                status = VoiceCallStatus.IDLE,
                partialTranscript = "",
                pendingSpokenReply = null
            )
        }
    }

    fun setListeningState() {
        _uiState.update {
            it.copy(
                isCallActive = true,
                status = VoiceCallStatus.LISTENING,
                partialTranscript = "",
                errorMessage = null
            )
        }
    }

    fun updatePartialSpeech(partial: String) {
        _uiState.update { it.copy(partialTranscript = partial) }
    }

    fun toggleMicMute() {
        val nextMuted = !_uiState.value.isMicMuted
        liveVoiceEngine?.setMicMuted(nextMuted)
        _uiState.update {
            it.copy(
                isMicMuted = nextMuted,
                micAmplitude = if (nextMuted) 0f else it.micAmplitude
            )
        }
    }

    fun toggleMute() {
        val nextSpeakerMuted = !_uiState.value.isSpeakerMuted
        liveVoiceEngine?.setSpeakerMuted(nextSpeakerMuted)
        _uiState.update { state ->
            val updatedStatus = when {
                !state.isCallActive -> state.status
                nextSpeakerMuted && state.status == VoiceCallStatus.SPEAKING -> VoiceCallStatus.LISTENING
                else -> state.status
            }
            state.copy(
                isSpeakerMuted = nextSpeakerMuted,
                status = updatedStatus
            )
        }
    }

    fun interruptAiTeacher() {
        if (!_uiState.value.isCallActive) return
        if (_uiState.value.isLiveVoiceMode) {
            liveVoiceEngine?.interruptAiPlayback()
        } else {
            activeReplyJob?.cancel()
            activeReplyJob = null
            _uiState.update { state ->
                val finalized = state.turns.map { msg ->
                    if (msg.isStreaming) msg.copy(isStreaming = false, text = msg.text.trim()) else msg
                }.filterNot { !it.isUser && it.text.isBlank() }
                state.copy(
                    turns = finalized,
                    status = VoiceCallStatus.LISTENING,
                    pendingSpokenReply = null
                )
            }
        }
    }

    fun submitSpokenOrTypedTurn(
        userText: String,
        classLevel: ClassLevel,
        academicGroup: AcademicGroup
    ) {
        val cleaned = userText.trim()
        if (cleaned.isBlank()) {
            _uiState.update {
                it.copy(
                    status = if (it.isCallActive && it.isLiveVoiceMode) VoiceCallStatus.LISTENING else VoiceCallStatus.IDLE
                )
            }
            return
        }

        val currentState = _uiState.value
        if (currentState.isCallActive && currentState.isLiveVoiceMode && liveVoiceEngine != null) {
            val userTurn = TutorChatMessage(isUser = true, text = cleaned)
            _uiState.update { state ->
                val baseTurns = commitPartialUserTurnIfPresent(state.turns, state.partialTranscript)
                val finalized = finalizeActiveAiTurnLocked(baseTurns)
                state.copy(
                    turns = finalized + userTurn,
                    partialTranscript = "",
                    status = VoiceCallStatus.PROCESSING,
                    errorMessage = null
                )
            }
            viewModelScope.launch {
                val res = liveVoiceEngine.sendTypedMessage(cleaned)
                res.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            status = VoiceCallStatus.ERROR,
                            errorMessage = sanitizeErrorForStudent(err, "Could not send message. Please try again.")
                        )
                    }
                }
            }
            return
        }

        val priorHistory = _uiState.value.turns
        val userTurn = TutorChatMessage(isUser = true, text = cleaned)
        val aiTurnId = UUID.randomUUID().toString()
        val placeholderAiTurn = TutorChatMessage(id = aiTurnId, isUser = false, text = "", isStreaming = true)
        _uiState.update {
            it.copy(
                isCallActive = true,
                turns = it.turns + userTurn + placeholderAiTurn,
                partialTranscript = "",
                pendingSpokenReply = null,
                status = VoiceCallStatus.PROCESSING,
                errorMessage = null
            )
        }

        activeReplyJob?.cancel()
        activeReplyJob = viewModelScope.launch {
            val streamedBuffer = StringBuilder()
            try {
                val streamError = runCatching {
                    geminiRepo.streamVoiceTeacherReply(
                        priorHistory = priorHistory,
                        userSpeechText = cleaned,
                        classLevel = classLevel,
                        academicGroup = academicGroup,
                        preferredLanguage = _uiState.value.preferredLanguage
                    ).collect { delta ->
                        streamedBuffer.append(delta)
                        val snapshot = streamedBuffer.toString()
                        _uiState.update { state ->
                            val updatedTurns = state.turns.map { msg ->
                                if (msg.id == aiTurnId) msg.copy(text = snapshot, isStreaming = true) else msg
                            }
                            state.copy(turns = updatedTurns)
                        }
                    }
                }.exceptionOrNull()
                if (streamError is CancellationException) throw streamError

                var finalReply = streamedBuffer.toString().replace(Regex("[*#`_]"), "").trim()
                if (finalReply.isBlank()) {
                    val unaryFallback = geminiRepo.generateVoiceTeacherReply(
                        priorHistory = priorHistory,
                        userSpeechText = cleaned,
                        classLevel = classLevel,
                        academicGroup = academicGroup,
                        preferredLanguage = _uiState.value.preferredLanguage
                    )
                    finalReply = unaryFallback.getOrElse { err ->
                        throw streamError ?: err
                    }.replace(Regex("[*#`_]"), "").trim()
                }
                if (finalReply.isBlank()) {
                    throw streamError ?: IllegalStateException("AI Teacher returned an empty response. Please try again.")
                }
                _uiState.update { state ->
                    val updatedTurns = state.turns.map { msg ->
                        if (msg.id == aiTurnId) msg.copy(text = finalReply, isStreaming = false) else msg
                    }
                    val nextStatus = when {
                        !state.isCallActive -> VoiceCallStatus.IDLE
                        state.isSpeakerMuted -> VoiceCallStatus.LISTENING
                        else -> VoiceCallStatus.SPEAKING
                    }
                    state.copy(
                        turns = updatedTurns,
                        status = nextStatus,
                        pendingSpokenReply = if (state.isSpeakerMuted || !state.isCallActive) null else finalReply,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (error: Throwable) {
                _uiState.update { state ->
                    val cleanedTurns = state.turns.filterNot { it.id == aiTurnId && it.text.isBlank() }
                        .map { if (it.id == aiTurnId) it.copy(isStreaming = false) else it }
                    state.copy(
                        turns = cleanedTurns,
                        status = VoiceCallStatus.ERROR,
                        pendingSpokenReply = null,
                        errorMessage = sanitizeErrorForStudent(error, "Voice AI request failed. Please try again.")
                    )
                }
            }
        }
    }

    fun onSpokenReplyConsumed() {
        _uiState.update { it.copy(pendingSpokenReply = null) }
    }

    fun onTtsFinished() {
        _uiState.update { state ->
            val shouldAutoListen = state.isCallActive &&
                !state.isLiveVoiceMode &&
                state.isHandsFreeLoopEnabled &&
                !state.isMicMuted &&
                state.speechRecognitionAvailable
            itCopyIdleOrListening(state).copy(
                autoRestartListeningTick = if (shouldAutoListen) {
                    state.autoRestartListeningTick + 1
                } else {
                    state.autoRestartListeningTick
                }
            )
        }
    }

    private fun itCopyIdleOrListening(state: VoiceTeacherUiState): VoiceTeacherUiState {
        return state.copy(
            status = if (state.isCallActive && state.isLiveVoiceMode) VoiceCallStatus.LISTENING else VoiceCallStatus.IDLE
        )
    }

    fun reportAudioError(message: String) {
        val safeMsg = sanitizeErrorForStudent(null, message.ifBlank { "Voice input paused. Tap Mic to speak or type below." })
        _uiState.update {
            it.copy(
                status = VoiceCallStatus.ERROR,
                errorMessage = safeMsg
            )
        }
    }

    fun clearError() {
        _uiState.update {
            it.copy(
                status = if (it.isCallActive && it.isLiveVoiceMode) VoiceCallStatus.LISTENING else VoiceCallStatus.IDLE,
                errorMessage = null
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        liveConnectJob?.cancel()
        activeReplyJob?.cancel()
        liveVoiceEngine?.let { engine ->
            // Fire-and-forget cleanup on dispatcher independent of cancelled viewModelScope
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                runCatching { engine.stopSession() }
            }
        }
    }

    companion object {
        private fun appendTranscriptDelta(current: String, delta: String): String {
            if (current.isEmpty()) return delta.trimStart()
            return current + delta
        }
    }
}

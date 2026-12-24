package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AcademicGroup
import com.example.data.model.ClassLevel
import com.example.data.model.PreferredLanguage
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.UiState
import com.example.data.model.VoiceGender
import com.example.data.voice.TtsVoiceSelector
import com.example.ui.components.LarkanaTopBar
import com.example.ui.components.StudentAvatar
import com.example.ui.components.StudyCard3D
import com.example.ui.viewmodel.VoiceCallStatus
import com.example.ui.viewmodel.VoiceTeacherViewModel
import java.util.Locale
import java.util.UUID

@Composable
fun VoiceTeacherScreen(
    profileState: UiState<StudentProfile>,
    studyTools: StudyToolsSnapshot,
    voiceViewModel: VoiceTeacherViewModel,
    onBack: () -> Unit,
    onSelectVoiceGender: ((VoiceGender) -> Unit)? = null,
    onSelectLanguage: ((PreferredLanguage) -> Unit)? = null
) {
    val context = LocalContext.current
    val uiState by voiceViewModel.uiState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val classLevel = ClassLevel.fromCode(profile?.selectedClass)
    val group = AcademicGroup.fromCode(profile?.academicGroup, classLevel)
    val studentName = profile?.displayName?.ifBlank { "Student" } ?: "Student"
    val studentPhoto = studyTools.localPhotoPath ?: profile?.photoUrl

    var typedFallback by remember { mutableStateOf("") }
    var micPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val isRecognizerAvailable = remember(context) {
        SpeechRecognizer.isRecognitionAvailable(context)
    }

    LaunchedEffect(isRecognizerAvailable) {
        voiceViewModel.setSpeechRecognitionAvailable(isRecognizerAvailable)
    }
    LaunchedEffect(studyTools.preferredLanguage) {
        voiceViewModel.setLanguage(studyTools.preferredLanguage)
    }
    LaunchedEffect(studyTools.preferredVoiceGender) {
        voiceViewModel.setVoiceGender(studyTools.preferredVoiceGender)
    }

    // TextToSpeech lifecycle (for non-live / typed fallback mode)
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        TextToSpeech(context) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
        }
    }

    DisposableEffect(tts) {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                voiceViewModel.onTtsFinished()
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                voiceViewModel.onTtsFinished()
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                voiceViewModel.onTtsFinished()
            }
        })
        onDispose {
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    val currentClassLevel by rememberUpdatedState(classLevel)
    val currentGroup by rememberUpdatedState(group)

    // Push-to-talk SpeechRecognizer fallback (used only if live call mode isn't active)
    val speechRecognizer = remember(context, isRecognizerAvailable) {
        if (isRecognizerAvailable) SpeechRecognizer.createSpeechRecognizer(context) else null
    }
    var busyRetryCount by remember { mutableStateOf(0) }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                busyRetryCount = 0
                voiceViewModel.setListeningState()
            }
            override fun onBeginningOfSpeech() {
                runCatching { tts.stop() }
            }
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY && busyRetryCount < 1) {
                    busyRetryCount++
                    runCatching { speechRecognizer.cancel() }
                    voiceViewModel.reportAudioError("Microphone was busy. Tap Mic to try again.")
                    return
                }
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't catch that. Tap Mic and speak clearly."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice."
                    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error. Check that no other app is using the mic."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Voice input requires an internet connection."
                    else -> "Voice input paused. Tap Mic to speak or type below."
                }
                voiceViewModel.reportAudioError(msg)
            }
            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val finalSpeech = matches?.firstOrNull().orEmpty()
                if (finalSpeech.isBlank()) {
                    voiceViewModel.reportAudioError("No speech detected. Tap Mic to speak again.")
                } else {
                    voiceViewModel.submitSpokenOrTypedTurn(finalSpeech, currentClassLevel, currentGroup)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    runCatching { tts.stop() }
                    voiceViewModel.updatePartialSpeech(partial)
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            runCatching { speechRecognizer?.destroy() }
        }
    }

    val hostActivity = remember(context) { context.findHostActivity() }
    DisposableEffect(Unit) {
        onDispose {
            if (hostActivity?.isChangingConfigurations != true) {
                runCatching {
                    speechRecognizer?.stopListening()
                    tts.stop()
                }
                voiceViewModel.endCall()
            }
        }
    }

    fun startFallbackSpeechCapture() {
        if (speechRecognizer == null) {
            voiceViewModel.reportAudioError("Voice recognition is unavailable on this device. Use the text box below.")
            return
        }
        runCatching { tts.stop() }
        val localeTag = uiState.preferredLanguage.speechLocaleTag
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        voiceViewModel.setListeningState()
        runCatching {
            speechRecognizer.startListening(intent)
        }.onFailure {
            voiceViewModel.reportAudioError("Could not start microphone. Please check permission and try again.")
        }
    }

    LaunchedEffect(uiState.autoRestartListeningTick) {
        if (uiState.autoRestartListeningTick > 0 &&
            uiState.isCallActive &&
            !uiState.isLiveVoiceMode &&
            uiState.isHandsFreeLoopEnabled &&
            micPermissionGranted &&
            isRecognizerAvailable
        ) {
            kotlinx.coroutines.delay(220L)
            startFallbackSpeechCapture()
        }
    }

    fun beginRealtimeOrFallbackCall() {
        runCatching { tts.stop() }
        if (voiceViewModel.supportsRealtimeVoiceCall) {
            voiceViewModel.startLiveCall(
                classLevel = classLevel,
                academicGroup = group,
                onFallbackToPushToTalk = {
                    voiceViewModel.setVoiceFallbackNotice(
                        "Live audio call isn't available right now — switched to turn-based ${uiState.preferredLanguage.label} voice mode (${uiState.selectedVoiceGender.label} voice)."
                    )
                    if (isRecognizerAvailable && micPermissionGranted) {
                        startFallbackSpeechCapture()
                    }
                }
            )
        } else {
            voiceViewModel.startCall()
            startFallbackSpeechCapture()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micPermissionGranted = granted
        if (granted) {
            beginRealtimeOrFallbackCall()
        } else {
            voiceViewModel.reportAudioError("Microphone permission denied. You can still type questions below or grant Mic permission in Settings.")
        }
    }

    LaunchedEffect(uiState.pendingSpokenReply, uiState.isSpeakerMuted, ttsReady) {
        val textToSpeak = uiState.pendingSpokenReply ?: return@LaunchedEffect
        if (uiState.isSpeakerMuted) {
            voiceViewModel.onSpokenReplyConsumed()
            voiceViewModel.onTtsFinished()
            return@LaunchedEffect
        }
        // Wait until TextToSpeech finishes initializing instead of dropping the spoken reply silently
        if (!ttsReady) return@LaunchedEffect
        voiceViewModel.onSpokenReplyConsumed()
        val cleanText = stripMarkdownForSpeech(textToSpeak)
        if (cleanText.isBlank()) {
            voiceViewModel.onTtsFinished()
            return@LaunchedEffect
        }
        val (selectedVoice, outcome) = runCatching {
            TtsVoiceSelector.selectBestAndroidVoice(
                voices = tts.voices,
                language = uiState.preferredLanguage,
                preferredGender = uiState.selectedVoiceGender
            )
        }.getOrElse {
            null to com.example.data.voice.TtsSelectionOutcome(
                matchedVoiceName = null,
                fallbackLocaleTag = uiState.preferredLanguage.speechLocaleTag,
                pitchAdjustment = 1.0f,
                usedFallback = true,
                notice = null
            )
        }
        if (selectedVoice != null) {
            runCatching { tts.voice = selectedVoice }
        } else {
            val locale = Locale.forLanguageTag(outcome.fallbackLocaleTag)
            val langResult = runCatching { tts.setLanguage(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                runCatching { tts.language = Locale.US }
            }
        }
        runCatching { tts.setPitch(outcome.pitchAdjustment) }
        voiceViewModel.setVoiceFallbackNotice(outcome.notice)
        val speakStatus = runCatching {
            tts.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        }.getOrDefault(TextToSpeech.ERROR)
        if (speakStatus == TextToSpeech.ERROR) {
            voiceViewModel.onTtsFinished()
        }
    }

    val listState = rememberLazyListState()
    val lastTurnLen = uiState.turns.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(uiState.turns.size) {
        if (uiState.turns.isNotEmpty()) {
            listState.animateScrollToItem(uiState.turns.lastIndex)
        }
    }
    LaunchedEffect(lastTurnLen) {
        val lastIsStreaming = uiState.turns.lastOrNull()?.isStreaming == true
        if (lastIsStreaming && uiState.turns.isNotEmpty()) {
            listState.scrollToItem(uiState.turns.lastIndex, Int.MAX_VALUE)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "voice_orb")
    val idlePulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = when (uiState.status) {
            VoiceCallStatus.SPEAKING -> 1.13f
            VoiceCallStatus.CONNECTING, VoiceCallStatus.PROCESSING -> 1.07f
            VoiceCallStatus.LISTENING -> 1.05f
            else -> 1f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_scale"
    )
    val liveMicBoost by animateFloatAsState(
        targetValue = if (uiState.status == VoiceCallStatus.LISTENING && !uiState.isMicMuted) {
            uiState.micAmplitude * 0.18f
        } else {
            0f
        },
        animationSpec = tween(90),
        label = "mic_boost"
    )
    val orbScale = (idlePulseScale + liveMicBoost).coerceIn(1f, 1.25f)

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "Talk to AI Teacher",
                subtitle = if (uiState.isCallActive && uiState.isLiveVoiceMode) {
                    "Live Voice Call • ${uiState.preferredLanguage.label}"
                } else {
                    "${classLevel.title} • ${uiState.preferredLanguage.label} Voice"
                },
                onBackClick = {
                    runCatching {
                        speechRecognizer?.stopListening()
                        tts.stop()
                    }
                    voiceViewModel.endCall()
                    onBack()
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (!uiState.isSpeakerMuted) runCatching { tts.stop() }
                            voiceViewModel.toggleMute()
                        },
                        modifier = Modifier.testTag("voice_mute_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isSpeakerMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (uiState.isSpeakerMuted) "Unmute AI Teacher" else "Mute AI Teacher"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Language & Voice Gender Selector
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PreferredLanguage.entries, key = { it.code }) { lang ->
                        FilterChip(
                            selected = uiState.preferredLanguage == lang,
                            onClick = {
                                voiceViewModel.setLanguage(lang)
                                onSelectLanguage?.invoke(lang)
                            },
                            label = { Text(lang.label) },
                            modifier = Modifier.testTag("voice_lang_${lang.code}")
                        )
                    }
                    items(VoiceGender.entries, key = { "voice_${it.code}" }) { gender ->
                        FilterChip(
                            selected = uiState.selectedVoiceGender == gender,
                            onClick = {
                                voiceViewModel.setVoiceGender(gender)
                                onSelectVoiceGender?.invoke(gender)
                            },
                            label = { Text("${gender.label} Voice") },
                            modifier = Modifier.testTag("voice_gender_${gender.code}")
                        )
                    }
                    if (uiState.isCallActive && !uiState.isLiveVoiceMode) {
                        item(key = "hands_free_toggle") {
                            FilterChip(
                                selected = uiState.isHandsFreeLoopEnabled,
                                onClick = { voiceViewModel.toggleHandsFreeLoop() },
                                label = { Text(if (uiState.isHandsFreeLoopEnabled) "Auto-Listen: On" else "Auto-Listen: Off") },
                                modifier = Modifier.testTag("voice_hands_free_chip")
                            )
                        }
                    }
                }
                if (!uiState.voiceFallbackNotice.isNullOrBlank()) {
                    Text(
                        text = uiState.voiceFallbackNotice!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("voice_fallback_notice")
                    )
                }

                // Call Orb Hero Card
                StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(114.dp)
                                .graphicsLayer {
                                    scaleX = orbScale
                                    scaleY = orbScale
                                }
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            when (uiState.status) {
                                                VoiceCallStatus.LISTENING -> MaterialTheme.colorScheme.secondary
                                                VoiceCallStatus.SPEAKING -> MaterialTheme.colorScheme.primary
                                                VoiceCallStatus.CONNECTING -> MaterialTheme.colorScheme.tertiary
                                                VoiceCallStatus.ERROR -> MaterialTheme.colorScheme.error
                                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                            },
                                            MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_ai_tutor_avatar),
                                contentDescription = "AI Voice Teacher",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(86.dp)
                                    .clip(CircleShape)
                            )
                        }

                        Surface(
                            color = when {
                                uiState.isCallActive && uiState.isLiveVoiceMode ->
                                    MaterialTheme.colorScheme.secondaryContainer
                                uiState.isCallActive ->
                                    MaterialTheme.colorScheme.tertiaryContainer
                                else ->
                                    MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = CircleShape,
                            modifier = Modifier.testTag("voice_mode_status_pill")
                        ) {
                            val badgeText = when {
                                uiState.status == VoiceCallStatus.CONNECTING -> "CONNECTING"
                                uiState.status == VoiceCallStatus.PROCESSING -> "THINKING"
                                uiState.status == VoiceCallStatus.SPEAKING -> "SPEAKING • ${uiState.activeModeLabel}"
                                uiState.isCallActive && uiState.isMicMuted -> "MIC MUTED • ${uiState.activeModeLabel}"
                                uiState.status == VoiceCallStatus.LISTENING -> "LISTENING • ${uiState.activeModeLabel}"
                                uiState.status == VoiceCallStatus.ERROR -> "CONNECTION ISSUE"
                                else -> "IDLE • ${if (voiceViewModel.supportsRealtimeVoiceCall) "Live + Fallback Ready" else "Turn-Based Voice Ready"}"
                            }
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }

                        Text(
                            text = when {
                                uiState.isCallActive && uiState.isLiveVoiceMode && uiState.isMicMuted ->
                                    "Microphone muted • Tap Unmute Mic"
                                uiState.isCallActive && !uiState.isLiveVoiceMode && uiState.status == VoiceCallStatus.SPEAKING ->
                                    "Teacher speaking • Tap Stop to interrupt"
                                else -> uiState.status.label
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = when (uiState.status) {
                                VoiceCallStatus.LISTENING -> MaterialTheme.colorScheme.secondary
                                VoiceCallStatus.SPEAKING -> MaterialTheme.colorScheme.primary
                                VoiceCallStatus.ERROR -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            textAlign = TextAlign.Center
                        )

                        if (uiState.status == VoiceCallStatus.CONNECTING || uiState.status == VoiceCallStatus.PROCESSING) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        }

                        if (uiState.partialTranscript.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "\"${uiState.partialTranscript}\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (!uiState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = uiState.errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!uiState.isCallActive) {
                                Button(
                                    onClick = {
                                        if (micPermissionGranted) {
                                            beginRealtimeOrFallbackCall()
                                        } else {
                                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("voice_start_call_button")
                                ) {
                                    Icon(Icons.Filled.Call, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Start Voice Call", fontWeight = FontWeight.Bold)
                                }
                            } else if (uiState.isLiveVoiceMode) {
                                // Live bidirectional mode controls: Mute Mic, Interrupt Teacher (when speaking), and End Call
                                OutlinedButton(
                                    onClick = { voiceViewModel.toggleMicMute() },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("voice_mic_button")
                                ) {
                                    Icon(
                                        imageVector = if (uiState.isMicMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                        contentDescription = if (uiState.isMicMuted) "Unmute microphone" else "Mute microphone",
                                        tint = if (uiState.isMicMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (uiState.isMicMuted) "Unmute" else "Mic Live")
                                }

                                if (uiState.status == VoiceCallStatus.SPEAKING) {
                                    Button(
                                        onClick = { voiceViewModel.interruptAiTeacher() },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .height(50.dp)
                                            .testTag("voice_interrupt_button")
                                    ) {
                                        Icon(Icons.Filled.GraphicEq, contentDescription = "Interrupt teacher")
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Interrupt")
                                    }
                                }

                                Button(
                                    onClick = {
                                        runCatching { tts.stop() }
                                        voiceViewModel.endCall()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("voice_end_call_button")
                                ) {
                                    Icon(Icons.Filled.CallEnd, contentDescription = "End call", tint = Color.White)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("End Call", color = Color.White)
                                }
                            } else {
                                // Turn-based SpeechRecognizer fallback controls (with instant Interrupt while speaking)
                                val isListening = uiState.status == VoiceCallStatus.LISTENING
                                val isSpeaking = uiState.status == VoiceCallStatus.SPEAKING
                                if (isSpeaking) {
                                    Button(
                                        onClick = {
                                            runCatching { tts.stop() }
                                            voiceViewModel.interruptAiTeacher()
                                            if (micPermissionGranted && isRecognizerAvailable) {
                                                startFallbackSpeechCapture()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .height(50.dp)
                                            .testTag("voice_interrupt_button")
                                    ) {
                                        Icon(Icons.Filled.Stop, contentDescription = "Stop speaking and interrupt")
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Interrupt")
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            if (isListening) {
                                                runCatching { speechRecognizer?.stopListening() }
                                            } else if (micPermissionGranted) {
                                                startFallbackSpeechCapture()
                                            } else {
                                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        },
                                        enabled = uiState.status != VoiceCallStatus.PROCESSING,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isListening) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                        ),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .height(50.dp)
                                            .testTag("voice_mic_button")
                                    ) {
                                        Icon(
                                            imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                            contentDescription = if (isListening) "Stop listening" else "Speak now"
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(if (isListening) "Finish Speaking" else "Tap to Speak")
                                    }
                                }
                                Button(
                                    onClick = {
                                        runCatching {
                                            speechRecognizer?.stopListening()
                                            tts.stop()
                                        }
                                        voiceViewModel.endCall()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("voice_end_call_button")
                                ) {
                                    Icon(Icons.Filled.CallEnd, contentDescription = "End call", tint = Color.White)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("End Call", color = Color.White)
                                }
                            }
                        }
                    }
                }

                // Live Transcript
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (uiState.turns.isEmpty()) {
                        item {
                            Text(
                                text = "Tap Start Voice Call for a real-time hands-free conversation with your AI Teacher — speak naturally and interrupt anytime, or type below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp)
                            )
                        }
                    }
                    items(uiState.turns, key = { it.id }) { turn ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (turn.isUser) Arrangement.End else Arrangement.Start,
                            verticalAlignment = Alignment.Top
                        ) {
                            if (!turn.isUser) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_ai_tutor_avatar),
                                    contentDescription = "AI Teacher",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Surface(
                                color = if (turn.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                contentColor = if (turn.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.widthIn(max = 500.dp)
                            ) {
                                Text(
                                    text = turn.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                            if (turn.isUser) {
                                Spacer(modifier = Modifier.width(8.dp))
                                StudentAvatar(
                                    photoUrl = studentPhoto,
                                    displayName = studentName,
                                    size = 32.dp
                                )
                            }
                        }
                    }
                }

                // Always-available text input (works during live calls too)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = typedFallback,
                        onValueChange = { typedFallback = it },
                        placeholder = {
                            Text(
                                when {
                                    uiState.isCallActive && uiState.isLiveVoiceMode -> "Type a question during live call..."
                                    isRecognizerAvailable || voiceViewModel.supportsRealtimeVoiceCall ->
                                        "Or type a message to AI Teacher..."
                                    else -> "Type your question for AI Teacher..."
                                }
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_text_fallback_input")
                    )
                    IconButton(
                        onClick = {
                            val msg = typedFallback.trim()
                            if (msg.isNotEmpty() && uiState.status != VoiceCallStatus.CONNECTING) {
                                runCatching {
                                    speechRecognizer?.cancel()
                                    tts.stop()
                                }
                                typedFallback = ""
                                voiceViewModel.submitSpokenOrTypedTurn(msg, classLevel, group)
                            }
                        },
                        enabled = typedFallback.isNotBlank() && uiState.status != VoiceCallStatus.CONNECTING,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .testTag("voice_text_fallback_send")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send voice message",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}


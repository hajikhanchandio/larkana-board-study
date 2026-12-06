package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Spellcheck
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ClassLevel
import com.example.data.model.EnglishLevel
import com.example.data.model.EnglishTopicFocus
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.UiState
import com.example.ui.components.GradientSectionBanner
import com.example.ui.components.LarkanaTopBar
import com.example.ui.components.StudyCard3D
import com.example.ui.viewmodel.EnglishTeacherViewModel
import java.util.Locale
import java.util.UUID

@Composable
fun EnglishTeacherScreen(
    profileState: UiState<StudentProfile>,
    studyTools: StudyToolsSnapshot,
    englishViewModel: EnglishTeacherViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val uiState by englishViewModel.uiState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val profileClass = ClassLevel.fromCode(profile?.selectedClass)

    var studentInput by remember { mutableStateOf("") }
    var showSetupPanel by remember { mutableStateOf(true) }
    var isListeningMic by remember { mutableStateOf(false) }
    var micNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(profileClass) {
        if (!uiState.isLessonActive) {
            englishViewModel.configureSetup(classLevel = profileClass)
        }
    }

    var micPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val isRecognizerAvailable = remember(context) {
        SpeechRecognizer.isRecognitionAvailable(context)
    }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        TextToSpeech(context) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
        }
    }
    DisposableEffect(tts) {
        onDispose {
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    fun speakOut(text: String) {
        if (!ttsReady || uiState.isSpeakerMuted || text.isBlank()) return
        tts.language = Locale.US
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    LaunchedEffect(uiState.pendingSpeakText, ttsReady, uiState.isSpeakerMuted) {
        val spoken = uiState.pendingSpeakText ?: return@LaunchedEffect
        englishViewModel.consumePendingSpeech()
        speakOut(spoken)
    }

    val speechRecognizer = remember(context, isRecognizerAvailable) {
        if (isRecognizerAvailable) SpeechRecognizer.createSpeechRecognizer(context) else null
    }
    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListeningMic = true
                micNotice = null
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListeningMic = false
            }
            override fun onError(error: Int) {
                isListeningMic = false
                micNotice = "Could not capture speech (code $error). Try speaking again or type your sentence."
            }
            override fun onResults(results: Bundle?) {
                isListeningMic = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    englishViewModel.submitStudentResponse(spoken)
                } else {
                    micNotice = "No speech detected. Try again or type below."
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) studentInput = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose { runCatching { speechRecognizer?.destroy() } }
    }

    fun beginMicListening() {
        if (speechRecognizer == null) {
            micNotice = "Voice input is unavailable on this device. Please type your English sentence."
            return
        }
        runCatching { tts.stop() }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        runCatching {
            speechRecognizer.startListening(intent)
        }.onFailure {
            micNotice = "Could not start microphone."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micPermissionGranted = granted
        if (granted) beginMicListening() else micNotice = "Mic permission denied. You can still type your English reply."
    }

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "Learn English by Talking",
                subtitle = "${uiState.selectedClass.title} • ${uiState.englishLevel.label} • ${uiState.topicFocus.label}",
                onBackClick = {
                    runCatching {
                        speechRecognizer?.stopListening()
                        tts.stop()
                    }
                    onBack()
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (!uiState.isSpeakerMuted) runCatching { tts.stop() }
                            englishViewModel.toggleMute()
                        },
                        modifier = Modifier.testTag("english_mute_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isSpeakerMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Toggle Teacher Audio"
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
                    .widthIn(max = 760.dp)
            ) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        GradientSectionBanner(
                            title = "Speak & Master English",
                            subtitle = "Practice 1 question at a time. Get gentle grammar corrections, explanations & real examples.",
                            badgeText = "${uiState.turnsCompleted} Turns • ${uiState.mistakesCorrected} Corrections",
                            icon = Icons.Filled.RecordVoiceOver
                        )
                    }

                    // Setup & Level Selector Card
                    item {
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Lesson Setup",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${uiState.selectedClass.title} • ${uiState.englishLevel.label} • ${uiState.topicFocus.label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(onClick = { showSetupPanel = !showSetupPanel }) {
                                        Text(if (showSetupPanel) "Hide" else "Configure")
                                    }
                                }

                                AnimatedVisibility(visible = showSetupPanel) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Class Level", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(ClassLevel.entries, key = { it.code }) { cls ->
                                                FilterChip(
                                                    selected = uiState.selectedClass == cls,
                                                    onClick = { englishViewModel.configureSetup(classLevel = cls) },
                                                    label = { Text(cls.title) }
                                                )
                                            }
                                        }

                                        Text("English Level", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(EnglishLevel.entries, key = { it.name }) { lvl ->
                                                FilterChip(
                                                    selected = uiState.englishLevel == lvl,
                                                    onClick = { englishViewModel.configureSetup(level = lvl) },
                                                    label = { Text(lvl.label) },
                                                    modifier = Modifier.testTag("english_level_${lvl.name.lowercase()}")
                                                )
                                            }
                                        }

                                        Text("Conversation Topic", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(EnglishTopicFocus.entries, key = { it.name }) { topic ->
                                                FilterChip(
                                                    selected = uiState.topicFocus == topic,
                                                    onClick = { englishViewModel.configureSetup(topic = topic) },
                                                    label = { Text(topic.label) },
                                                    modifier = Modifier.testTag("english_topic_${topic.name.lowercase()}")
                                                )
                                            }
                                        }

                                        Button(
                                            onClick = {
                                                showSetupPanel = false
                                                englishViewModel.startLesson()
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("english_start_lesson_button")
                                        ) {
                                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (uiState.turns.isEmpty()) "Start English Conversation" else "Start Fresh Topic")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Active Teacher Question Card (1 Question at a time)
                    item {
                        StudyCard3D(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Teacher's Question #${uiState.turnsCompleted + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = { speakOut(uiState.activeQuestion) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "Listen to question",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Text(
                                    text = uiState.activeQuestion,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "Reply by speaking with the Mic or typing a complete English sentence below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (uiState.isEvaluating) {
                        item {
                            StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Text("Reviewing your grammar & preparing feedback...", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }

                    if (!uiState.errorMessage.isNullOrBlank()) {
                        item {
                            StudyCard3D(
                                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = uiState.errorMessage!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(onClick = { englishViewModel.dismissError() }) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }

                    // Turn-by-turn feedback cards (latest first for effortless inspection)
                    items(uiState.turns.asReversed(), key = { it.id }) { turn ->
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = if (turn.hasMistakes) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        },
                                        shape = CircleShape
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (turn.hasMistakes) Icons.Filled.Spellcheck else Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = if (turn.hasMistakes) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (turn.hasMistakes) "Correction & Tip" else "Great Sentence!",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    if (turn.nextDifficultyHint.isNotBlank()) {
                                        Text(
                                            text = turn.nextDifficultyHint,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Text(
                                    text = "You said: \"${turn.studentText}\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (turn.correctedSentence.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = if (turn.hasMistakes) "Better / Corrected Sentence:" else "Polished Phrasing:",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.secondary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = turn.correctedSentence,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "${turn.encouragement} ${turn.explanation}",
                                    style = MaterialTheme.typography.bodyMedium
                                )

                                if (turn.examples.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "Examples:",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        turn.examples.forEach { ex ->
                                            Text("• $ex", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Past saved English Lesson History
                    if (studyTools.englishLessons.isNotEmpty()) {
                        item {
                            Text(
                                text = "Recent English Lessons",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(studyTools.englishLessons.take(5), key = { it.id }) { rec ->
                            StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${rec.topic} (${rec.level})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = rec.lastFeedbackSummary.ifBlank { "Completed ${rec.turnsCompleted} practice turns" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
                                        Text(
                                            text = "${rec.turnsCompleted} turns",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!micNotice.isNullOrBlank()) {
                    Text(
                        text = micNotice!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                // Bottom Voice + Text Input Bar
                Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (isListeningMic) {
                                    runCatching { speechRecognizer?.stopListening() }
                                } else if (micPermissionGranted) {
                                    beginMicListening()
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            enabled = !uiState.isEvaluating,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isListeningMic) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.secondaryContainer
                                )
                                .testTag("english_mic_button")
                        ) {
                            Icon(
                                imageVector = if (isListeningMic) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = if (isListeningMic) "Stop listening" else "Speak English answer",
                                tint = if (isListeningMic) Color.White else MaterialTheme.colorScheme.secondary
                            )
                        }

                        OutlinedTextField(
                            value = studentInput,
                            onValueChange = { studentInput = it },
                            placeholder = { Text("Speak or type your English answer...") },
                            maxLines = 3,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("english_input")
                        )

                        IconButton(
                            onClick = {
                                val text = studentInput.trim()
                                if (text.isNotEmpty() && !uiState.isEvaluating) {
                                    studentInput = ""
                                    englishViewModel.submitStudentResponse(text)
                                }
                            },
                            enabled = studentInput.isNotBlank() && !uiState.isEvaluating,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (studentInput.isNotBlank()) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .testTag("english_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send English answer",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

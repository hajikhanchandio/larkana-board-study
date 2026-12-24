package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.model.AcademicGroup
import com.example.data.model.BookmarkType
import com.example.data.model.ClassLevel
import com.example.data.model.PreferredLanguage
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.TutorChatSession
import com.example.data.model.UiState
import com.example.data.voice.TtsVoiceSelector
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.BrandOrangeLight
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.viewmodel.AiTutorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiPersonalTutorScreen(
    profileState: UiState<StudentProfile>,
    studyTools: StudyToolsSnapshot,
    initialPrompt: String?,
    tutorViewModel: AiTutorViewModel,
    onSelectLanguage: (PreferredLanguage) -> Unit,
    onBookmarkAiReply: (BookmarkType, String, String, String, String, ClassLevel) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by tutorViewModel.uiState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val classLevel = ClassLevel.fromCode(profile?.selectedClass)
    val group = AcademicGroup.fromCode(profile?.academicGroup, classLevel)
    val studentName = profile?.displayName?.ifBlank { "Student" } ?: "Student"
    val studentPhoto = studyTools.localPhotoPath ?: profile?.photoUrl
    val classSubjects = remember(classLevel, group) {
        CurriculumCatalog.subjectsFor(classLevel, group)
    }

    var inputText by remember { mutableStateOf("") }
    var lastHandledInitialPrompt by rememberSaveable { mutableStateOf<String?>(null) }
    var copiedMessageId by remember { mutableStateOf<String?>(null) }

    // Overflow & Dialog States
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveTitleInput by remember { mutableStateOf("") }
    var chatPendingRename by remember { mutableStateOf<TutorChatSession?>(null) }
    var renameTitleInput by remember { mutableStateOf("") }
    var chatPendingDelete by remember { mutableStateOf<TutorChatSession?>(null) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showSubjectPickerDialog by remember { mutableStateOf(false) }

    // Staged Image Attachment State
    var pendingImageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingImagePath by remember { mutableStateOf<String?>(null) }
    var isProcessingImage by remember { mutableStateOf(false) }

    // Voice Recording (SpeechRecognizer) & Spoken Reply (TextToSpeech) State
    var isVoiceRecording by remember { mutableStateOf(false) }
    var voicePartialText by remember { mutableStateOf("") }
    var speakingMessageId by remember { mutableStateOf<String?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val clipboardManager = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val dateFormatter = remember { SimpleDateFormat("MMM d • hh:mm a", Locale.getDefault()) }

    val canSaveCurrentChat = uiState.messages.any { !it.isStreaming && it.text.isNotBlank() } && !uiState.isSavingChat

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    // Text-to-Speech lifecycle
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
        }
        instance
    }

    DisposableEffect(tts) {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                mainHandler.post { speakingMessageId = null }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post { speakingMessageId = null }
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post { speakingMessageId = null }
            }
        })
        onDispose {
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    fun speakMessage(messageId: String, rawMarkdown: String) {
        if (!ttsReady) {
            scope.launch {
                snackbarHostState.showSnackbar("Voice playback is still warming up or unavailable on this device.")
            }
            return
        }
        if (speakingMessageId == messageId) {
            runCatching { tts.stop() }
            speakingMessageId = null
            return
        }
        val cleanText = stripMarkdownForSpeech(rawMarkdown)
        if (cleanText.isBlank()) return
        val (selectedVoice, outcome) = runCatching {
            TtsVoiceSelector.selectBestAndroidVoice(
                voices = tts.voices,
                language = uiState.preferredLanguage,
                preferredGender = studyTools.preferredVoiceGender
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
        if (!outcome.notice.isNullOrBlank()) {
            scope.launch { snackbarHostState.showSnackbar(outcome.notice) }
        }
        speakingMessageId = messageId
        val result = runCatching {
            tts.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "tutor_msg_$messageId")
        }.getOrDefault(TextToSpeech.ERROR)
        if (result == TextToSpeech.ERROR) {
            speakingMessageId = null
            scope.launch { snackbarHostState.showSnackbar("Could not play audio on this device.") }
        }
    }

    // SpeechRecognizer lifecycle
    val isRecognizerAvailable = remember(context) {
        SpeechRecognizer.isRecognitionAvailable(context)
    }
    var micPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val speechRecognizer = remember(context, isRecognizerAvailable) {
        if (isRecognizerAvailable) SpeechRecognizer.createSpeechRecognizer(context) else null
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isVoiceRecording = true
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                isVoiceRecording = false
                voicePartialText = ""
                if (error == SpeechRecognizer.ERROR_CLIENT) return
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't catch any speech. Tap the mic and try again."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice input."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Voice recognition needs an internet connection."
                    else -> "Voice input stopped. Please try again or type your message."
                }
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
            override fun onResults(results: Bundle?) {
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                isVoiceRecording = false
                voicePartialText = ""
                if (spoken.isNotBlank()) {
                    inputText = if (inputText.isBlank()) spoken else "${inputText.trimEnd()} $spoken"
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    voicePartialText = partial
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            runCatching { speechRecognizer?.destroy() }
        }
    }

    fun startVoiceInput() {
        if (speechRecognizer == null) {
            scope.launch {
                snackbarHostState.showSnackbar("Speech recognition is not available on this device.")
            }
            return
        }
        runCatching { tts.stop() }
        speakingMessageId = null
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, uiState.preferredLanguage.speechLocaleTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        voicePartialText = ""
        isVoiceRecording = true
        runCatching {
            speechRecognizer.startListening(intent)
        }.onFailure {
            isVoiceRecording = false
            scope.launch {
                snackbarHostState.showSnackbar("Unable to start voice recording on this device.")
            }
        }
    }

    fun cancelVoiceInput() {
        isVoiceRecording = false
        voicePartialText = ""
        runCatching { speechRecognizer?.cancel() }
    }

    fun finishVoiceInput() {
        runCatching { speechRecognizer?.stopListening() }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micPermissionGranted = granted
        if (granted) {
            startVoiceInput()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Microphone permission denied. You can still type or attach images.")
            }
        }
    }

    // Zero-permission Photo Picker for image questions
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingImage = true
            scope.launch {
                val prepared = loadScaledImageAndPersist(context, uri)
                isProcessingImage = false
                if (prepared != null) {
                    pendingImageBitmap = prepared.first
                    pendingImagePath = prepared.second
                } else {
                    snackbarHostState.showSnackbar("Could not open the selected image. Try another photo.")
                }
            }
        }
    }

    LaunchedEffect(
        classLevel,
        group,
        studyTools.preferredLanguage,
        studyTools.completedChapterIds
    ) {
        tutorViewModel.syncCurriculumContext(
            classLevel = classLevel,
            academicGroup = group,
            preferredLanguage = studyTools.preferredLanguage,
            completedChapterIds = studyTools.completedChapterIds
        )
    }

    LaunchedEffect(initialPrompt) {
        if (!initialPrompt.isNullOrBlank() && initialPrompt != lastHandledInitialPrompt) {
            lastHandledInitialPrompt = initialPrompt
            tutorViewModel.sendMessage(initialPrompt, classLevel, group)
        }
    }

    LaunchedEffect(uiState.chatActionMessage) {
        val msg = uiState.chatActionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            tutorViewModel.clearChatActionMessage()
        }
    }

    LaunchedEffect(uiState.latestCompletedAssistantId, uiState.autoSpeakReplies) {
        val targetId = uiState.latestCompletedAssistantId ?: return@LaunchedEffect
        tutorViewModel.consumeLatestCompletedAssistantId()
        if (uiState.autoSpeakReplies) {
            val targetMsg = uiState.messages.firstOrNull { it.id == targetId && !it.isUser }
            if (targetMsg != null && targetMsg.text.isNotBlank()) {
                speakMessage(targetMsg.id, targetMsg.text)
            }
        }
    }

    val lastMsgLength = uiState.messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }
    LaunchedEffect(lastMsgLength, uiState.isStreaming) {
        if (uiState.isStreaming && uiState.messages.isNotEmpty()) {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val nearBottom = lastVisible >= (uiState.messages.lastIndex - 1).coerceAtLeast(0)
            if (nearBottom) {
                listState.scrollToItem(uiState.messages.lastIndex, Int.MAX_VALUE)
            }
        }
    }

    val recordingPulse = rememberInfiniteTransition(label = "mic_pulse")
    val micScale by recordingPulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "mic_scale"
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                drawerContentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                TutorHistorySidebarContent(
                    savedChats = uiState.savedChats,
                    activeChatId = uiState.currentChatId,
                    dateFormatter = dateFormatter,
                    onCloseDrawer = { scope.launch { drawerState.close() } },
                    onNewChat = {
                        scope.launch { drawerState.close() }
                        tutorViewModel.startNewChat()
                    },
                    onSelectChat = { session ->
                        tutorViewModel.loadChat(session)
                        scope.launch { drawerState.close() }
                    },
                    onRenameChat = { session ->
                        renameTitleInput = session.title
                        chatPendingRename = session
                    },
                    onDeleteChat = { session ->
                        chatPendingDelete = session
                    },
                    onRequestClearHistory = {
                        showClearHistoryDialog = true
                    }
                )
            }
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = uiState.currentChatTitle ?: stringResource(R.string.ai_tutor_title),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${classLevel.title} • ${uiState.preferredLanguage.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("top_bar_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Navigate back"
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("ai_tutor_history_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Menu,
                                    contentDescription = "Open chat history"
                                )
                            }
                        }
                    },
                    actions = {
                        if (onBack != null) {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("ai_tutor_history_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Menu,
                                    contentDescription = "Open chat history"
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                cancelVoiceInput()
                                pendingImageBitmap = null
                                pendingImagePath = null
                                tutorViewModel.startNewChat()
                            },
                            modifier = Modifier.testTag("ai_tutor_new_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "New chat",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showMoreMenu = true },
                                modifier = Modifier.testTag("ai_tutor_more_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "More chat options"
                                )
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (uiState.currentChatId != null) "Save / Update Chat" else "Save Chat") },
                                    leadingIcon = { Icon(Icons.Filled.Save, contentDescription = null) },
                                    enabled = canSaveCurrentChat,
                                    onClick = {
                                        showMoreMenu = false
                                        if (uiState.currentChatId != null) {
                                            tutorViewModel.saveCurrentChat()
                                        } else {
                                            saveTitleInput = tutorViewModel.deriveChatTitle(
                                                uiState.messages,
                                                uiState.selectedSubjectName
                                            )
                                            showSaveDialog = true
                                        }
                                    }
                                )
                                val activeSession = uiState.savedChats.firstOrNull { it.id == uiState.currentChatId }
                                if (activeSession != null) {
                                    DropdownMenuItem(
                                        text = { Text("Rename Current Chat") },
                                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            renameTitleInput = activeSession.title
                                            chatPendingRename = activeSession
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (uiState.autoSpeakReplies) "Auto-Speak Replies: On"
                                            else "Auto-Speak Replies: Off"
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (uiState.autoSpeakReplies) Icons.Filled.Check else Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = null,
                                            tint = if (uiState.autoSpeakReplies) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        if (uiState.autoSpeakReplies) {
                                            runCatching { tts.stop() }
                                            speakingMessageId = null
                                        }
                                        tutorViewModel.toggleAutoSpeak()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (uiState.selectedSubjectName != null) {
                                                "Subject Filter (${uiState.selectedSubjectName})"
                                            } else {
                                                "Optional Subject Filter"
                                            }
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Filled.FilterList, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showSubjectPickerDialog = true
                                    }
                                )
                                if (uiState.savedChats.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Clear History", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.DeleteSweep,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            showClearHistoryDialog = true
                                        }
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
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
                    // Optional active subject selection chip (only shown if selected, always removable via X)
                    if (!uiState.selectedSubjectName.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            InputChip(
                                selected = true,
                                onClick = { showSubjectPickerDialog = true },
                                label = {
                                    Text(
                                        text = uiState.selectedSubjectName!!,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { tutorViewModel.clearSubjectChip() },
                                        modifier = Modifier
                                            .size(28.dp)
                                            .testTag("ai_tutor_clear_subject_chip")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove subject filter",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                colors = InputChipDefaults.inputChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (uiState.messages.isEmpty()) {
                            item(key = "tutor_empty_welcome") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 24.dp, bottom = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_ai_tutor_avatar),
                                        contentDescription = "AI Tutor Avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    )
                                    Text(
                                        text = "How can I help you today?",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Ask any question, send a photo of a problem, or practice ${classLevel.title} topics.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                    if (uiState.savedChats.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = { scope.launch { drawerState.open() } },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Menu,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Recent Chats (${uiState.savedChats.size})")
                                        }
                                    }
                                }
                            }
                        }

                        items(uiState.messages, key = { it.id }) { msg ->
                            val formattedTime = remember(msg.timestampMs) {
                                timeFormatter.format(Date(msg.timestampMs))
                            }
                            val bubbleShape = if (msg.isUser) {
                                RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)
                            } else {
                                RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start,
                                verticalAlignment = Alignment.Top
                            ) {
                                if (!msg.isUser) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_ai_tutor_avatar),
                                        contentDescription = "AI Tutor Avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Surface(
                                    color = if (msg.isUser) MaterialTheme.colorScheme.primary else DarkSurfaceVariant,
                                    contentColor = if (msg.isUser) Color.White else DarkTextPrimary,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 2.dp,
                                    border = if (msg.isUser) null else BorderStroke(1.dp, DarkOutline),
                                    shape = bubbleShape,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .widthIn(max = 560.dp)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (msg.isUser) studentName else "AI Tutor",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = if (msg.isUser) {
                                                    Color.White.copy(alpha = 0.92f)
                                                } else {
                                                    BrandOrangeLight
                                                }
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = formattedTime,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (msg.isUser) {
                                                    Color.White.copy(alpha = 0.78f)
                                                } else {
                                                    DarkTextSecondary
                                                }
                                            )
                                        }

                                        if (msg.isUser && !msg.attachmentUri.isNullOrBlank()) {
                                            val imageModel = remember(msg.attachmentUri) {
                                                if (msg.attachmentUri.startsWith("/")) {
                                                    File(msg.attachmentUri).takeIf { it.exists() }
                                                } else {
                                                    msg.attachmentUri
                                                }
                                            }
                                            if (imageModel != null) {
                                                AsyncImage(
                                                    model = imageModel,
                                                    contentDescription = "Attached question photo",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(max = 200.dp)
                                                        .padding(bottom = 8.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                )
                                            }
                                        }

                                        if (msg.text.isBlank() && msg.isStreaming) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.padding(vertical = 4.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = BrandOrangeLight
                                                )
                                                Text(
                                                    text = "Thinking...",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = DarkTextSecondary
                                                )
                                            }
                                        } else if (msg.isUser) {
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White
                                            )
                                        } else {
                                            RichTutorMessageContent(
                                                markdown = msg.text,
                                                textColor = DarkTextPrimary,
                                                accentColor = BrandOrangeLight
                                            )
                                            if (msg.isStreaming) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier.padding(top = 8.dp)
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(12.dp),
                                                        strokeWidth = 1.5.dp,
                                                        color = BrandOrangeLight
                                                    )
                                                    Text(
                                                        text = "Writing...",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = BrandOrangeLight
                                                    )
                                                }
                                            }
                                        }

                                        if (!msg.isUser && !msg.isStreaming && msg.text.isNotBlank()) {
                                            HorizontalDivider(
                                                color = DarkOutline.copy(alpha = 0.75f),
                                                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                                            )
                                            val isSpeakingThis = speakingMessageId == msg.id
                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                TextButton(
                                                    onClick = {
                                                        clipboardManager.setText(AnnotatedString(msg.text))
                                                        copiedMessageId = msg.id
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("ai_tutor_copy_button")
                                                ) {
                                                    Icon(
                                                        imageVector = if (copiedMessageId == msg.id) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                                        contentDescription = "Copy response",
                                                        tint = if (copiedMessageId == msg.id) Color(0xFF4ADE80) else DarkTextSecondary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = if (copiedMessageId == msg.id) "Copied" else "Copy",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (copiedMessageId == msg.id) Color(0xFF4ADE80) else DarkTextSecondary
                                                    )
                                                }
                                                TextButton(
                                                    onClick = {
                                                        onBookmarkAiReply(
                                                            BookmarkType.AI_ANSWER,
                                                            msg.text.lineSequence().firstOrNull()?.take(80) ?: "AI Tutor Note",
                                                            "${uiState.selectedSubjectName ?: "AI Tutor"} • ${classLevel.title}",
                                                            msg.text,
                                                            uiState.selectedSubjectId ?: "ai_tutor",
                                                            classLevel
                                                        )
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar("Saved to Bookmarks")
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("ai_tutor_bookmark_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.BookmarkAdd,
                                                        contentDescription = "Save response to bookmarks",
                                                        tint = BrandOrangeLight,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "Save",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = BrandOrangeLight
                                                    )
                                                }
                                                TextButton(
                                                    onClick = { speakMessage(msg.id, msg.text) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("ai_tutor_speak_button")
                                                ) {
                                                    Icon(
                                                        imageVector = if (isSpeakingThis) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                                        contentDescription = if (isSpeakingThis) "Stop reading" else "Read response aloud",
                                                        tint = if (isSpeakingThis) BrandOrangeLight else DarkTextSecondary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = if (isSpeakingThis) "Stop" else "Listen",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (isSpeakingThis) BrandOrangeLight else DarkTextSecondary
                                                    )
                                                }
                                                TextButton(
                                                    onClick = {
                                                        runCatching { tts.stop() }
                                                        speakingMessageId = null
                                                        tutorViewModel.regenerateReply(msg.id, classLevel, group)
                                                    },
                                                    enabled = !uiState.isStreaming,
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("ai_tutor_regenerate_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Refresh,
                                                        contentDescription = "Regenerate response",
                                                        tint = DarkTextSecondary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "Regenerate",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = DarkTextSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (msg.isUser) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    StudentAvatar(
                                        photoUrl = studentPhoto,
                                        displayName = studentName,
                                        size = 34.dp
                                    )
                                }
                            }
                        }

                        if (!uiState.errorMessage.isNullOrBlank()) {
                            item(key = "tutor_error_card") {
                                Surface(
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ErrorOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "Could not complete response",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                        Text(
                                            text = uiState.errorMessage!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (!uiState.failedPrompt.isNullOrBlank()) {
                                                Button(
                                                    onClick = { tutorViewModel.retryLastMessage(classLevel, group) },
                                                    enabled = !uiState.isStreaming,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("ai_tutor_retry_button")
                                                ) {
                                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Retry")
                                                }
                                            }
                                            TextButton(
                                                onClick = { tutorViewModel.dismissError() },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("Dismiss")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Contextual Suggested Follow-ups (shown only when useful)
                    if (uiState.suggestedQuestions.isNotEmpty() && !uiState.isStreaming) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(uiState.suggestedQuestions.take(3), key = { it }) { suggestion ->
                                AssistChip(
                                    onClick = {
                                        tutorViewModel.sendMessage(suggestion, classLevel, group)
                                    },
                                    label = { Text(suggestion, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Lightbulb,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        labelColor = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }
                        }
                    }

                    if (uiState.isStreaming) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Active Voice Recording Strip with X / Cancel option
                    if (isVoiceRecording) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .testTag("ai_tutor_recording_bar")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .graphicsLayer {
                                            scaleX = micScale
                                            scaleY = micScale
                                        }
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Mic,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Listening...",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = voicePartialText.ifBlank { "Speak your question now" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { finishVoiceInput() },
                                    modifier = Modifier.testTag("ai_tutor_voice_done_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Finish voice recording",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { cancelVoiceInput() },
                                    modifier = Modifier.testTag("ai_tutor_voice_cancel_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Cancel voice recording",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    // Staged Image Attachment Preview with X Remove Button
                    if (pendingImageBitmap != null || isProcessingImage) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isProcessingImage) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Preparing image...",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    pendingImageBitmap?.let { bmp ->
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Attached photo preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Image attached",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Type a question or tap Send to analyze",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            pendingImageBitmap = null
                                            pendingImagePath = null
                                        },
                                        modifier = Modifier.testTag("ai_tutor_remove_attachment")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove attached image"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Composer Bar
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val canSend = (inputText.isNotBlank() || pendingImageBitmap != null) && !uiState.isStreaming && !isProcessingImage
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    imagePickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !uiState.isStreaming && !isProcessingImage,
                                modifier = Modifier.testTag("ai_tutor_attach_image_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AddPhotoAlternate,
                                    contentDescription = "Attach image",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (isVoiceRecording) {
                                        cancelVoiceInput()
                                    } else if (micPermissionGranted) {
                                        startVoiceInput()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                enabled = !uiState.isStreaming,
                                modifier = Modifier.testTag("ai_tutor_voice_button")
                            ) {
                                Icon(
                                    imageVector = if (isVoiceRecording) Icons.Filled.Close else Icons.Filled.Mic,
                                    contentDescription = if (isVoiceRecording) "Cancel voice recording" else "Voice input",
                                    tint = if (isVoiceRecording) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = {
                                    Text(
                                        when (uiState.preferredLanguage) {
                                            PreferredLanguage.ROMAN_URDU -> "Apna sawal poochein..."
                                            PreferredLanguage.URDU -> "اپنا سوال لکھیں..."
                                            PreferredLanguage.ENGLISH -> "Message AI Tutor..."
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                maxLines = 4,
                                shape = RoundedCornerShape(24.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_tutor_input")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            if (uiState.isStreaming) {
                                IconButton(
                                    onClick = {
                                        runCatching { tts.stop() }
                                        speakingMessageId = null
                                        tutorViewModel.stopGeneration()
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error)
                                        .testTag("ai_tutor_stop_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Stop,
                                        contentDescription = "Stop generating",
                                        tint = MaterialTheme.colorScheme.onError
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        val text = inputText.trim()
                                        val bmp = pendingImageBitmap
                                        val imgPath = pendingImagePath
                                        if ((text.isNotEmpty() || bmp != null) && !uiState.isStreaming) {
                                            runCatching { tts.stop() }
                                            speakingMessageId = null
                                            inputText = ""
                                            pendingImageBitmap = null
                                            pendingImagePath = null
                                            if (isVoiceRecording) cancelVoiceInput()
                                            tutorViewModel.sendMessage(
                                                prompt = text,
                                                classLevel = classLevel,
                                                academicGroup = group,
                                                attachedBitmap = bmp,
                                                attachmentUri = imgPath
                                            )
                                        }
                                    },
                                    enabled = canSend,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (canSend) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        )
                                        .testTag("ai_tutor_send_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send message",
                                        tint = if (canSend) {
                                            Color.White
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Save Chat Title Dialog
    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Conversation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Give this chat a short title so you can revisit it anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = saveTitleInput,
                        onValueChange = { saveTitleInput = it.take(120) },
                        label = { Text("Chat Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_chat_title_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val title = saveTitleInput.trim()
                        showSaveDialog = false
                        tutorViewModel.saveCurrentChat(title.ifBlank { null })
                    },
                    modifier = Modifier.testTag("confirm_save_chat_button")
                ) {
                    Text("Save Chat")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Rename Chat Dialog
    chatPendingRename?.let { target ->
        AlertDialog(
            onDismissRequest = { chatPendingRename = null },
            title = { Text("Rename Chat") },
            text = {
                OutlinedTextField(
                    value = renameTitleInput,
                    onValueChange = { renameTitleInput = it.take(120) },
                    label = { Text("Chat Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_chat_title_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = renameTitleInput.trim()
                        if (trimmed.isNotBlank()) {
                            tutorViewModel.renameChat(target.id, trimmed)
                            chatPendingRename = null
                        }
                    },
                    enabled = renameTitleInput.isNotBlank(),
                    modifier = Modifier.testTag("confirm_rename_chat_button")
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { chatPendingRename = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Chat Confirmation Dialog
    chatPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { chatPendingDelete = null },
            title = { Text("Delete Conversation?") },
            text = {
                Text("Are you sure you want to delete \"${target.title}\"? This action cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        tutorViewModel.deleteChat(target.id)
                        chatPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_chat_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { chatPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Clear All History Confirmation Dialog
    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear Chat History?") },
            text = {
                Text("This will permanently remove all saved AI Tutor conversations from this account.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearHistoryDialog = false
                        scope.launch { drawerState.close() }
                        tutorViewModel.clearAllHistory()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_clear_history_button")
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Optional Subject Filter Dialog (reachable from 3-dot menu or active chip)
    if (showSubjectPickerDialog) {
        AlertDialog(
            onDismissRequest = { showSubjectPickerDialog = false },
            title = { Text("Subject Focus (${classLevel.title})") },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(max = 320.dp)
                ) {
                    item(key = "subject_none") {
                        Surface(
                            color = if (uiState.selectedSubjectId == null) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    tutorViewModel.clearSubjectChip()
                                    showSubjectPickerDialog = false
                                }
                        ) {
                            Text(
                                text = "General (No Subject Filter)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                    items(classSubjects, key = { it.id }) { subject ->
                        val isSelected = uiState.selectedSubjectId == subject.id
                        Surface(
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    tutorViewModel.selectTopicContext(
                                        subjectId = subject.id,
                                        chapterTitle = subject.chapters.firstOrNull()?.title,
                                        classLevel = classLevel,
                                        academicGroup = group,
                                        completedChapterIds = studyTools.completedChapterIds
                                    )
                                    showSubjectPickerDialog = false
                                }
                        ) {
                            Text(
                                text = subject.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSubjectPickerDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun TutorHistorySidebarContent(
    savedChats: List<TutorChatSession>,
    activeChatId: String?,
    dateFormatter: SimpleDateFormat,
    onCloseDrawer: () -> Unit,
    onNewChat: () -> Unit,
    onSelectChat: (TutorChatSession) -> Unit,
    onRenameChat: (TutorChatSession) -> Unit,
    onDeleteChat: (TutorChatSession) -> Unit,
    onRequestClearHistory: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Chat History",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${savedChats.size} saved conversation${if (savedChats.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onCloseDrawer,
                modifier = Modifier.testTag("close_history_drawer_button")
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close history sidebar")
            }
        }

        Button(
            onClick = onNewChat,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sidebar_new_chat_button")
        ) {
            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("New Chat", fontWeight = FontWeight.SemiBold)
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

        if (savedChats.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChatBubbleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = "No saved chats yet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Your conversations are saved here automatically so you can resume anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(savedChats, key = { it.id }) { session ->
                    val isActive = session.id == activeChatId
                    val updatedMs = session.updatedAt?.toDate()?.time
                        ?: session.createdAt?.toDate()?.time
                        ?: session.messages.lastOrNull()?.timestampMs
                        ?: System.currentTimeMillis()
                    Surface(
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectChat(session) }
                            .testTag("saved_chat_item_${session.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (session.preview.isNotBlank()) {
                                    Text(
                                        text = session.preview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val metaParts = listOfNotNull(
                                    session.subjectName.takeIf { it.isNotBlank() },
                                    "${session.messageCount.coerceAtLeast(session.messages.size.toLong())} msgs",
                                    dateFormatter.format(Date(updatedMs))
                                )
                                Text(
                                    text = metaParts.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onRenameChat(session) },
                                modifier = Modifier.testTag("rename_chat_${session.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Rename chat",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteChat(session) },
                                modifier = Modifier.testTag("delete_chat_${session.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Delete chat",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onRequestClearHistory,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sidebar_clear_history_button")
            ) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Clear History", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

internal fun stripMarkdownForSpeech(raw: String): String {
    return raw
        .replace(Regex("```[\\s\\S]*?```"), " code example omitted. ")
        .replace("$$", " ")
        .replace("$", "")
        .replace(Regex("^#{1,6}\\s*", RegexOption.MULTILINE), "")
        .replace(Regex("[*_`~>|]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

private suspend fun loadScaledImageAndPersist(
    context: Context,
    uri: Uri
): Pair<Bitmap, String>? = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val maxDim = 1280
        var sampleSize = 1
        while ((boundsOpts.outWidth / sampleSize) > maxDim * 2 ||
            (boundsOpts.outHeight / sampleSize) > maxDim * 2
        ) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@runCatching null

        val width = decoded.width
        val height = decoded.height
        val scaled = if (width > maxDim || height > maxDim) {
            val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
            Bitmap.createScaledBitmap(
                decoded,
                (width * ratio).toInt().coerceAtLeast(1),
                (height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            decoded
        }
        if (scaled !== decoded) decoded.recycle()

        val imagesDir = File(context.filesDir, "tutor_images").apply { mkdirs() }
        val outFile = File(imagesDir, "img_${UUID.randomUUID()}.jpg")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos)
        }
        scaled to outFile.absolutePath
    }.getOrNull()
}

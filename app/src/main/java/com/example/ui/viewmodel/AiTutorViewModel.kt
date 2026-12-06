package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.RecommendedTopicItem
import com.example.data.firebase.FirestoreStudentRepository
import com.example.data.firebase.GeminiTutorRepository
import com.example.data.firebase.TutorChatMessage
import com.example.data.firebase.sanitizeErrorForStudent
import com.example.data.model.AcademicGroup
import com.example.data.model.ClassLevel
import com.example.data.model.PreferredLanguage
import com.example.data.model.TutorChatMessageRecord
import com.example.data.model.TutorChatSession
import com.example.data.preferences.UserPreferencesRepository
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

interface TutorChatStore {
    fun observeChats(): Flow<List<TutorChatSession>>
    suspend fun saveChat(session: TutorChatSession): Result<TutorChatSession>
    suspend fun renameChat(chatId: String, newTitle: String): Result<Unit>
    suspend fun deleteChat(chatId: String): Result<Unit>
    suspend fun clearAllChats(): Result<Unit>
}

class FirestoreTutorChatStore(
    private val repository: FirestoreStudentRepository,
    private val userId: String
) : TutorChatStore {
    override fun observeChats(): Flow<List<TutorChatSession>> =
        repository.observeTutorChats(userId)

    override suspend fun saveChat(session: TutorChatSession): Result<TutorChatSession> =
        repository.saveTutorChat(session)

    override suspend fun renameChat(chatId: String, newTitle: String): Result<Unit> =
        repository.renameTutorChat(chatId, newTitle)

    override suspend fun deleteChat(chatId: String): Result<Unit> =
        repository.deleteTutorChat(chatId)

    override suspend fun clearAllChats(): Result<Unit> =
        repository.clearAllTutorChats()
}

class GuestTutorChatStore(
    private val preferencesRepo: UserPreferencesRepository
) : TutorChatStore {
    override fun observeChats(): Flow<List<TutorChatSession>> =
        preferencesRepo.guestTutorChats

    override suspend fun saveChat(session: TutorChatSession): Result<TutorChatSession> = runCatching {
        val current = preferencesRepo.guestTutorChats.first()
        val existing = current.firstOrNull { it.id == session.id }
        val safeId = session.id.takeIf { it.isNotBlank() } ?: "chat_${UUID.randomUUID()}"
        val now = Timestamp.now()
        val updatedSession = session.copy(
            id = safeId,
            userId = "guest",
            createdAt = existing?.createdAt ?: session.createdAt ?: now,
            updatedAt = now
        )
        val merged = (listOf(updatedSession) + current.filterNot { it.id == safeId }).take(40)
        preferencesRepo.saveGuestTutorChats(merged)
        updatedSession
    }

    override suspend fun renameChat(chatId: String, newTitle: String): Result<Unit> = runCatching {
        val safeTitle = newTitle.trim().take(120)
        require(safeTitle.isNotBlank()) { "Chat title cannot be blank" }
        val current = preferencesRepo.guestTutorChats.first()
        val now = Timestamp.now()
        val updated = current.map { chat ->
            if (chat.id == chatId) chat.copy(title = safeTitle, updatedAt = now) else chat
        }
        preferencesRepo.saveGuestTutorChats(updated)
    }

    override suspend fun deleteChat(chatId: String): Result<Unit> = runCatching {
        val current = preferencesRepo.guestTutorChats.first()
        preferencesRepo.saveGuestTutorChats(current.filterNot { it.id == chatId })
    }

    override suspend fun clearAllChats(): Result<Unit> = runCatching {
        preferencesRepo.saveGuestTutorChats(emptyList())
    }
}

data class AiTutorUiState(
    val messages: List<TutorChatMessage> = emptyList(),
    val isStreaming: Boolean = false,
    val errorMessage: String? = null,
    val failedPrompt: String? = null,
    val failedUserMessageId: String? = null,
    val retryStatusNote: String? = null,
    val selectedSubjectId: String? = null,
    val selectedSubjectName: String? = null,
    val selectedChapterTitle: String? = null,
    val preferredLanguage: PreferredLanguage = PreferredLanguage.ENGLISH,
    val suggestedQuestions: List<String> = emptyList(),
    val exploreNextTopic: RecommendedTopicItem? = null,
    val currentChatId: String? = null,
    val currentChatTitle: String? = null,
    val hasUnsavedChanges: Boolean = false,
    val isSavingChat: Boolean = false,
    val savedChats: List<TutorChatSession> = emptyList(),
    val chatActionMessage: String? = null,
    val autoSpeakReplies: Boolean = false,
    val latestCompletedAssistantId: String? = null
)

class AiTutorViewModel(
    private val geminiRepo: GeminiTutorRepository = GeminiTutorRepository(),
    private val chatStore: TutorChatStore? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiTutorUiState())
    val uiState: StateFlow<AiTutorUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null
    private val messageBitmaps = ConcurrentHashMap<String, Bitmap>()

    init {
        viewModelScope.launch {
            geminiRepo.warmUpConnection()
        }
        viewModelScope.launch {
            geminiRepo.transientStatusMessage.collect { note ->
                _uiState.update { it.copy(retryStatusNote = note) }
            }
        }
        if (chatStore != null) {
            viewModelScope.launch {
                chatStore.observeChats()
                    .catch { err ->
                        safeLogError("Failed to observe tutor chats", err)
                    }
                    .collect { chats ->
                        _uiState.update { state ->
                            val matchingCurrent = state.currentChatId?.let { id ->
                                chats.firstOrNull { it.id == id }
                            }
                            state.copy(
                                savedChats = chats,
                                currentChatTitle = matchingCurrent?.title ?: state.currentChatTitle
                            )
                        }
                    }
            }
        }
    }

    fun syncCurriculumContext(
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        preferredLanguage: PreferredLanguage,
        completedChapterIds: Set<String> = emptySet(),
        subjectId: String? = _uiState.value.selectedSubjectId,
        chapterTitle: String? = _uiState.value.selectedChapterTitle
    ) {
        val explicitSubject = subjectId?.takeIf { it.isNotBlank() }?.let { CurriculumCatalog.findSubject(it) }
        val resolvedChapter = if (explicitSubject != null) {
            chapterTitle?.takeIf { it.isNotBlank() } ?: explicitSubject.chapters.firstOrNull()?.title
        } else {
            null
        }
        val nextTopic = explicitSubject?.let { subj ->
            CurriculumCatalog.nextTopicSuggestion(
                subjectId = subj.id,
                currentChapterTitle = resolvedChapter,
                classLevel = classLevel,
                group = academicGroup,
                completedChapterIds = completedChapterIds
            )
        }
        val currentState = _uiState.value
        val suggestions = if (currentState.messages.isEmpty()) {
            buildInitialSuggestions(
                classLevel = classLevel,
                academicGroup = academicGroup,
                subjectName = explicitSubject?.name,
                chapterTitle = resolvedChapter,
                language = preferredLanguage
            )
        } else {
            currentState.suggestedQuestions
        }
        _uiState.update {
            it.copy(
                selectedSubjectId = explicitSubject?.id,
                selectedSubjectName = explicitSubject?.name,
                selectedChapterTitle = resolvedChapter,
                preferredLanguage = preferredLanguage,
                suggestedQuestions = suggestions,
                exploreNextTopic = nextTopic
            )
        }
    }

    fun selectTopicContext(
        subjectId: String,
        chapterTitle: String?,
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        completedChapterIds: Set<String> = emptySet()
    ) {
        val subject = CurriculumCatalog.findSubject(subjectId)
        val nextTopic = CurriculumCatalog.nextTopicSuggestion(
            subjectId = subject?.id,
            currentChapterTitle = chapterTitle,
            classLevel = classLevel,
            group = academicGroup,
            completedChapterIds = completedChapterIds
        )
        val currentState = _uiState.value
        val suggestions = if (currentState.messages.isEmpty()) {
            buildInitialSuggestions(
                classLevel = classLevel,
                academicGroup = academicGroup,
                subjectName = subject?.name,
                chapterTitle = chapterTitle,
                language = currentState.preferredLanguage
            )
        } else {
            currentState.suggestedQuestions
        }
        _uiState.update {
            it.copy(
                selectedSubjectId = subject?.id,
                selectedSubjectName = subject?.name,
                selectedChapterTitle = chapterTitle ?: subject?.chapters?.firstOrNull()?.title,
                suggestedQuestions = suggestions,
                exploreNextTopic = nextTopic
            )
        }
    }

    fun clearSubjectChip() {
        _uiState.update { state ->
            state.copy(
                selectedSubjectId = null,
                selectedSubjectName = null,
                selectedChapterTitle = null,
                exploreNextTopic = null
            )
        }
    }

    fun setPreferredLanguage(language: PreferredLanguage) {
        _uiState.update { state ->
            state.copy(preferredLanguage = language)
        }
    }

    fun toggleAutoSpeak() {
        _uiState.update { state ->
            state.copy(autoSpeakReplies = !state.autoSpeakReplies)
        }
    }

    fun consumeLatestCompletedAssistantId() {
        _uiState.update { it.copy(latestCompletedAssistantId = null) }
    }

    fun clearChatActionMessage() {
        _uiState.update { it.copy(chatActionMessage = null) }
    }

    fun sendMessage(
        prompt: String,
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        attachedBitmap: Bitmap? = null,
        attachmentUri: String? = null
    ) {
        val rawTrimmed = prompt.trim()
        if ((rawTrimmed.isBlank() && attachedBitmap == null) || _uiState.value.isStreaming) return

        val effectivePrompt = rawTrimmed.ifBlank { "Please analyze this image and help me understand it." }
        val priorHistory = _uiState.value.messages
        val userMsg = TutorChatMessage(
            isUser = true,
            text = effectivePrompt,
            attachmentUri = attachmentUri
        )
        if (attachedBitmap != null) {
            if (messageBitmaps.size >= MAX_CACHED_BITMAPS) {
                messageBitmaps.clear()
            }
            messageBitmaps[userMsg.id] = attachedBitmap
        }
        val assistantPlaceholder = TutorChatMessage(isUser = false, text = "", isStreaming = true)

        _uiState.update {
            it.copy(
                messages = it.messages + userMsg + assistantPlaceholder,
                isStreaming = true,
                errorMessage = null,
                failedPrompt = null,
                failedUserMessageId = null,
                suggestedQuestions = emptyList(),
                hasUnsavedChanges = true
            )
        }

        launchTutorStream(
            priorHistory = priorHistory,
            promptToSend = effectivePrompt,
            userMessageId = userMsg.id,
            placeholderId = assistantPlaceholder.id,
            classLevel = classLevel,
            academicGroup = academicGroup,
            attachedBitmap = attachedBitmap
        )
    }

    fun retryLastMessage(
        classLevel: ClassLevel,
        academicGroup: AcademicGroup
    ) {
        val promptToRetry = _uiState.value.failedPrompt?.trim()
        if (promptToRetry.isNullOrBlank() || _uiState.value.isStreaming) return

        val currentMessages = _uiState.value.messages
        val baseMessages = when {
            currentMessages.lastOrNull()?.isUser == false -> currentMessages.dropLast(1)
            else -> currentMessages
        }
        val targetUserMsg = baseMessages.lastOrNull { it.isUser }
        val priorHistory = if (baseMessages.lastOrNull()?.isUser == true) {
            baseMessages.dropLast(1)
        } else {
            baseMessages
        }
        val assistantPlaceholder = TutorChatMessage(isUser = false, text = "", isStreaming = true)

        _uiState.update {
            it.copy(
                messages = baseMessages + assistantPlaceholder,
                isStreaming = true,
                errorMessage = null,
                failedPrompt = null,
                failedUserMessageId = null
            )
        }

        viewModelScope.launch {
            val bitmap = resolveBitmapForMessage(targetUserMsg)
            launchTutorStream(
                priorHistory = priorHistory,
                promptToSend = promptToRetry,
                userMessageId = targetUserMsg?.id,
                placeholderId = assistantPlaceholder.id,
                classLevel = classLevel,
                academicGroup = academicGroup,
                attachedBitmap = bitmap
            )
        }
    }

    fun regenerateReply(
        assistantMessageId: String? = null,
        classLevel: ClassLevel,
        academicGroup: AcademicGroup
    ) {
        if (_uiState.value.isStreaming) return
        val messages = _uiState.value.messages
        val targetIdx = if (assistantMessageId != null) {
            messages.indexOfFirst { it.id == assistantMessageId && !it.isUser }
        } else {
            messages.indexOfLast { !it.isUser }
        }
        if (targetIdx <= 0) return

        val precedingUserIdx = (targetIdx - 1 downTo 0).firstOrNull { messages[it].isUser } ?: return
        val targetUserMsg = messages[precedingUserIdx]
        val priorHistory = messages.subList(0, precedingUserIdx)
        val retainedPrefix = messages.subList(0, precedingUserIdx + 1)
        val assistantPlaceholder = TutorChatMessage(isUser = false, text = "", isStreaming = true)

        _uiState.update {
            it.copy(
                messages = retainedPrefix + assistantPlaceholder,
                isStreaming = true,
                errorMessage = null,
                failedPrompt = null,
                failedUserMessageId = null,
                suggestedQuestions = emptyList(),
                hasUnsavedChanges = true
            )
        }

        viewModelScope.launch {
            val bitmap = resolveBitmapForMessage(targetUserMsg)
            launchTutorStream(
                priorHistory = priorHistory,
                promptToSend = targetUserMsg.text,
                userMessageId = targetUserMsg.id,
                placeholderId = assistantPlaceholder.id,
                classLevel = classLevel,
                academicGroup = academicGroup,
                attachedBitmap = bitmap
            )
        }
    }

    fun stopGeneration() {
        activeJob?.cancel()
        _uiState.update { state ->
            val cleaned = state.messages
                .filterNot { it.isStreaming && it.text.isBlank() }
                .map { if (it.isStreaming) it.copy(isStreaming = false) else it }
            state.copy(
                messages = cleaned,
                isStreaming = false,
                retryStatusNote = null
            )
        }
    }

    private suspend fun resolveBitmapForMessage(userMsg: TutorChatMessage?): Bitmap? {
        if (userMsg == null) return null
        messageBitmaps[userMsg.id]?.let { return it }
        val localPath = userMsg.attachmentUri?.takeIf { it.startsWith("/") } ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val file = File(localPath)
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
            }.getOrNull()
        }?.also { decoded ->
            messageBitmaps[userMsg.id] = decoded
        }
    }

    private fun launchTutorStream(
        priorHistory: List<TutorChatMessage>,
        promptToSend: String,
        userMessageId: String?,
        placeholderId: String,
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        attachedBitmap: Bitmap? = null
    ) {
        val snapshot = _uiState.value
        val subjectContext = listOfNotNull(
            snapshot.selectedSubjectName,
            snapshot.selectedChapterTitle
        ).joinToString(" — ").takeIf { it.isNotBlank() }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            var finalReplyText = ""
            var completedSuccessfully = false
            try {
                geminiRepo.streamTutorReply(
                    priorHistory = priorHistory,
                    userPrompt = promptToSend,
                    classLevel = classLevel,
                    academicGroup = academicGroup,
                    preferredLanguage = snapshot.preferredLanguage,
                    subjectContext = subjectContext,
                    attachedBitmap = attachedBitmap
                ).collect { accumulated ->
                    finalReplyText = accumulated
                    _uiState.update { state ->
                        val updated = state.messages.map { msg ->
                            if (msg.id == placeholderId) {
                                msg.copy(text = accumulated, isStreaming = true)
                            } else msg
                        }
                        state.copy(messages = updated)
                    }
                }
                completedSuccessfully = true
                _uiState.update { state ->
                    val finalized = state.messages.map { msg ->
                        if (msg.id == placeholderId) msg.copy(isStreaming = false) else msg
                    }
                    val followUps = buildContextualFollowUps(
                        lastPrompt = promptToSend,
                        lastReply = finalReplyText,
                        classLevel = classLevel,
                        academicGroup = academicGroup,
                        subjectName = state.selectedSubjectName,
                        chapterTitle = state.selectedChapterTitle,
                        language = state.preferredLanguage
                    )
                    state.copy(
                        messages = finalized,
                        isStreaming = false,
                        failedPrompt = null,
                        failedUserMessageId = null,
                        suggestedQuestions = followUps,
                        hasUnsavedChanges = true,
                        latestCompletedAssistantId = if (state.autoSpeakReplies) placeholderId else null
                    )
                }
                if (chatStore != null && finalReplyText.isNotBlank()) {
                    persistChatInternal(customTitle = null, notifyUser = false)
                }
            } catch (e: TimeoutCancellationException) {
                safeLogError("AI Tutor stream timed out", e)
                removePlaceholderWithError(
                    placeholderId = placeholderId,
                    message = "The response took too long. Please check your connection and tap Retry.",
                    failedPrompt = promptToSend,
                    failedUserMessageId = userMessageId
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                safeLogError("AI Tutor failed", e)
                removePlaceholderWithError(
                    placeholderId = placeholderId,
                    message = sanitizeErrorForStudent(
                        e,
                        "Something went wrong while generating a reply. Please tap Retry."
                    ),
                    failedPrompt = promptToSend,
                    failedUserMessageId = userMessageId
                )
            } finally {
                if (!completedSuccessfully) {
                    _uiState.update { state ->
                        val finalized = state.messages
                            .filterNot { it.id == placeholderId && it.text.isBlank() }
                            .map { if (it.id == placeholderId) it.copy(isStreaming = false) else it }
                        if (state.isStreaming || finalized.size != state.messages.size) {
                            state.copy(messages = finalized, isStreaming = false, retryStatusNote = null)
                        } else {
                            state
                        }
                    }
                }
            }
        }
    }

    private fun removePlaceholderWithError(
        placeholderId: String,
        message: String,
        failedPrompt: String,
        failedUserMessageId: String?
    ) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.filterNot { it.id == placeholderId && it.text.isBlank() }
                    .map { if (it.id == placeholderId) it.copy(isStreaming = false) else it },
                isStreaming = false,
                errorMessage = message,
                failedPrompt = failedPrompt,
                failedUserMessageId = failedUserMessageId
            )
        }
    }

    fun startNewChat() {
        clearChat()
    }

    fun clearChat() {
        activeJob?.cancel()
        messageBitmaps.clear()
        _uiState.update { state ->
            state.copy(
                messages = emptyList(),
                isStreaming = false,
                errorMessage = null,
                failedPrompt = null,
                failedUserMessageId = null,
                retryStatusNote = null,
                currentChatId = null,
                currentChatTitle = null,
                hasUnsavedChanges = false,
                suggestedQuestions = emptyList(),
                latestCompletedAssistantId = null
            )
        }
    }

    fun saveCurrentChat(customTitle: String? = null) {
        val snapshot = _uiState.value
        val validMessages = snapshot.messages.filter { it.text.isNotBlank() && !it.isStreaming }
        if (validMessages.isEmpty() || snapshot.isSavingChat) return

        viewModelScope.launch {
            persistChatInternal(customTitle = customTitle, notifyUser = true)
        }
    }

    private suspend fun persistChatInternal(customTitle: String?, notifyUser: Boolean) {
        val snapshot = _uiState.value
        val validMessages = snapshot.messages.filter { it.text.isNotBlank() && !it.isStreaming }
        if (validMessages.isEmpty() || snapshot.isSavingChat) return

        val resolvedTitle = customTitle?.trim()?.take(120)?.takeIf { it.isNotBlank() }
            ?: snapshot.currentChatTitle?.takeIf { it.isNotBlank() }
            ?: deriveChatTitle(validMessages, snapshot.selectedSubjectName)

        val previewText = validMessages.lastOrNull { !it.isUser }?.text
            ?: validMessages.lastOrNull()?.text.orEmpty()
        val cleanPreview = previewText.replace(Regex("\\s+"), " ").trim().take(180)
        val chatId = snapshot.currentChatId ?: "chat_${UUID.randomUUID()}"

        val records = validMessages.map { msg ->
            TutorChatMessageRecord(
                id = msg.id,
                role = if (msg.isUser) "user" else "assistant",
                text = msg.text,
                timestampMs = msg.timestampMs,
                attachmentUri = msg.attachmentUri.orEmpty()
            )
        }

        val session = TutorChatSession(
            id = chatId,
            userId = "",
            title = resolvedTitle,
            subjectId = snapshot.selectedSubjectId.orEmpty(),
            subjectName = snapshot.selectedSubjectName.orEmpty(),
            preferredLanguage = snapshot.preferredLanguage.code,
            preview = cleanPreview,
            messageCount = records.size.toLong(),
            messages = records,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )

        _uiState.update { it.copy(isSavingChat = true) }
        if (chatStore != null) {
            chatStore.saveChat(session)
                .onSuccess { saved ->
                    _uiState.update { state ->
                        val merged = listOf(saved) + state.savedChats.filterNot { it.id == saved.id }
                        state.copy(
                            isSavingChat = false,
                            currentChatId = saved.id,
                            currentChatTitle = saved.title,
                            hasUnsavedChanges = false,
                            savedChats = merged,
                            chatActionMessage = if (notifyUser) "Chat saved" else state.chatActionMessage
                        )
                    }
                }
                .onFailure { err ->
                    safeLogError("Failed to persist chat", err)
                    _uiState.update { state ->
                        state.copy(
                            isSavingChat = false,
                            chatActionMessage = if (notifyUser) {
                                sanitizeErrorForStudent(err, "Failed to save chat.")
                            } else {
                                state.chatActionMessage
                            }
                        )
                    }
                }
        } else {
            _uiState.update { state ->
                val merged = listOf(session) + state.savedChats.filterNot { it.id == session.id }
                state.copy(
                    isSavingChat = false,
                    currentChatId = session.id,
                    currentChatTitle = session.title,
                    hasUnsavedChanges = false,
                    savedChats = merged,
                    chatActionMessage = if (notifyUser) "Chat saved" else state.chatActionMessage
                )
            }
        }
    }

    fun loadChat(session: TutorChatSession) {
        activeJob?.cancel()
        messageBitmaps.clear()
        val restoredMessages = session.messages.map { record ->
            TutorChatMessage(
                id = record.id.ifBlank { UUID.randomUUID().toString() },
                isUser = record.role == "user",
                text = record.text,
                isStreaming = false,
                timestampMs = record.timestampMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                attachmentUri = record.attachmentUri.takeIf { it.isNotBlank() }
            )
        }
        val restoredLang = PreferredLanguage.fromCode(session.preferredLanguage)
        val restoredSubject = session.subjectId.takeIf { it.isNotBlank() }?.let { CurriculumCatalog.findSubject(it) }
        val restoredSubjectName = restoredSubject?.name ?: session.subjectName.takeIf { it.isNotBlank() }
        val lastUserPrompt = restoredMessages.lastOrNull { it.isUser }?.text.orEmpty()
        val lastAiReply = restoredMessages.lastOrNull { !it.isUser }?.text.orEmpty()

        _uiState.update { state ->
            val followUps = if (lastUserPrompt.isNotBlank() && lastAiReply.isNotBlank()) {
                buildContextualFollowUps(
                    lastPrompt = lastUserPrompt,
                    lastReply = lastAiReply,
                    classLevel = ClassLevel.CLASS_9,
                    academicGroup = AcademicGroup.SCIENCE_BIO,
                    subjectName = restoredSubjectName,
                    chapterTitle = null,
                    language = restoredLang
                )
            } else {
                emptyList()
            }
            state.copy(
                messages = restoredMessages,
                isStreaming = false,
                errorMessage = null,
                failedPrompt = null,
                failedUserMessageId = null,
                retryStatusNote = null,
                selectedSubjectId = restoredSubject?.id,
                selectedSubjectName = restoredSubjectName,
                selectedChapterTitle = null,
                preferredLanguage = restoredLang,
                currentChatId = session.id,
                currentChatTitle = session.title,
                hasUnsavedChanges = false,
                suggestedQuestions = followUps,
                latestCompletedAssistantId = null
            )
        }
    }

    fun renameChat(chatId: String, newTitle: String) {
        val safeTitle = newTitle.trim().take(120)
        if (chatId.isBlank() || safeTitle.isBlank()) return
        viewModelScope.launch {
            if (chatStore != null) {
                chatStore.renameChat(chatId, safeTitle)
                    .onSuccess {
                        _uiState.update { state ->
                            state.copy(
                                savedChats = state.savedChats.map {
                                    if (it.id == chatId) it.copy(title = safeTitle) else it
                                },
                                currentChatTitle = if (state.currentChatId == chatId) safeTitle else state.currentChatTitle,
                                chatActionMessage = "Chat renamed"
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(chatActionMessage = sanitizeErrorForStudent(err, "Failed to rename chat."))
                        }
                    }
            } else {
                _uiState.update { state ->
                    state.copy(
                        savedChats = state.savedChats.map {
                            if (it.id == chatId) it.copy(title = safeTitle) else it
                        },
                        currentChatTitle = if (state.currentChatId == chatId) safeTitle else state.currentChatTitle,
                        chatActionMessage = "Chat renamed"
                    )
                }
            }
        }
    }

    fun deleteChat(chatId: String) {
        if (chatId.isBlank()) return
        viewModelScope.launch {
            if (chatStore != null) {
                chatStore.deleteChat(chatId)
                    .onSuccess {
                        _uiState.update { state ->
                            val isDeletingCurrent = state.currentChatId == chatId
                            state.copy(
                                savedChats = state.savedChats.filterNot { it.id == chatId },
                                currentChatId = if (isDeletingCurrent) null else state.currentChatId,
                                currentChatTitle = if (isDeletingCurrent) null else state.currentChatTitle,
                                hasUnsavedChanges = if (isDeletingCurrent && state.messages.isNotEmpty()) true else state.hasUnsavedChanges,
                                chatActionMessage = "Chat deleted"
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(chatActionMessage = sanitizeErrorForStudent(err, "Failed to delete chat."))
                        }
                    }
            } else {
                _uiState.update { state ->
                    val isDeletingCurrent = state.currentChatId == chatId
                    state.copy(
                        savedChats = state.savedChats.filterNot { it.id == chatId },
                        currentChatId = if (isDeletingCurrent) null else state.currentChatId,
                        currentChatTitle = if (isDeletingCurrent) null else state.currentChatTitle,
                        hasUnsavedChanges = if (isDeletingCurrent && state.messages.isNotEmpty()) true else state.hasUnsavedChanges,
                        chatActionMessage = "Chat deleted"
                    )
                }
            }
        }
    }

    fun clearAllHistory() {
        activeJob?.cancel()
        messageBitmaps.clear()
        viewModelScope.launch {
            if (chatStore != null) {
                chatStore.clearAllChats()
                    .onSuccess {
                        _uiState.update { state ->
                            state.copy(
                                savedChats = emptyList(),
                                messages = emptyList(),
                                isStreaming = false,
                                currentChatId = null,
                                currentChatTitle = null,
                                hasUnsavedChanges = false,
                                suggestedQuestions = emptyList(),
                                errorMessage = null,
                                failedPrompt = null,
                                failedUserMessageId = null,
                                chatActionMessage = "Chat history cleared"
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(chatActionMessage = sanitizeErrorForStudent(err, "Failed to clear chat history."))
                        }
                    }
            } else {
                _uiState.update { state ->
                    state.copy(
                        savedChats = emptyList(),
                        messages = emptyList(),
                        isStreaming = false,
                        currentChatId = null,
                        currentChatTitle = null,
                        hasUnsavedChanges = false,
                        suggestedQuestions = emptyList(),
                        errorMessage = null,
                        failedPrompt = null,
                        failedUserMessageId = null,
                        chatActionMessage = "Chat history cleared"
                    )
                }
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    internal fun deriveChatTitle(
        messages: List<TutorChatMessage>,
        subjectName: String?
    ): String {
        val meaningfulUser = messages.firstOrNull {
            it.isUser && it.text.isNotBlank() && !GeminiTutorRepository.isCasualGreetingPrompt(it.text)
        } ?: messages.firstOrNull { it.isUser && it.text.isNotBlank() }

        val candidate = meaningfulUser?.text
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.take(48)
            ?.trimEnd('.', ',', ';', ':')
        return candidate?.takeIf { it.isNotBlank() }
            ?: subjectName?.takeIf { it.isNotBlank() }?.let { "$it Discussion" }
            ?: "AI Tutor Chat"
    }

    internal fun buildInitialSuggestions(
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        subjectName: String?,
        chapterTitle: String?,
        language: PreferredLanguage
    ): List<String> {
        if (subjectName.isNullOrBlank()) {
            return if (language == PreferredLanguage.ROMAN_URDU) {
                listOf(
                    "${classLevel.title} ka koi topic asaan alfaaz mein samjhao",
                    "Physics ya Math ka ek numerical step-by-step solve karwao",
                    "Study notes aur revision plan banane mein madad karo"
                )
            } else {
                listOf(
                    "Explain a ${classLevel.title} concept simply",
                    "Solve a Physics or Math problem step by step",
                    "Help me prepare a quick revision table"
                )
            }
        }
        val subj = subjectName
        val chap = chapterTitle ?: "Chapter 1"
        if (language == PreferredLanguage.ROMAN_URDU) {
            return listOf(
                "${classLevel.title} $subj ke chapter '$chap' ko asaan alfaaz mein samjhao",
                "'$chap' ke important BISE Larkana short questions aur answers do",
                "$subj ke is topic par ek solved numerical step-by-step sikhao"
            )
        }
        val subjectLower = subj.lowercase()
        return when {
            "physics" in subjectLower -> listOf(
                "Explain '$chap' (${classLevel.title} Physics) with formulas and SI units",
                "Solve a step-by-step board numerical from '$chap'",
                "Compare key concepts from '$chap' in a summary table"
            )
            "chem" in subjectLower -> listOf(
                "Explain '$chap' (${classLevel.title} Chemistry) with balanced equations",
                "Compare key reactions & mechanisms in '$chap'",
                "Solve a stoichiometry / pH numerical from '$chap'"
            )
            "math" in subjectLower -> listOf(
                "Explain core formulas and theorems of '$chap' (${classLevel.title})",
                "Solve 2 board-level problems from '$chap' step by step",
                "Show a quick formula sheet for '$chap'"
            )
            "bio" in subjectLower -> listOf(
                "Summarize '$chap' (${classLevel.title} Biology) with key definitions",
                "Explain the main biological process in '$chap' step by step",
                "Compare key structures & terms from '$chap' in a table"
            )
            "english" in subjectLower -> listOf(
                "Summarize '$chap' (${classLevel.title} English) with key points",
                "Practice active/passive & grammar rules from '$chap'",
                "Help me write an exam-ready essay or letter"
            )
            else -> listOf(
                "Explain '$chap' in ${classLevel.title} $subj simply",
                "Give key formulas, rules & notes for '$chap'",
                "Quiz me with 3 practice questions on '$chap'"
            )
        }
    }

    internal fun buildContextualFollowUps(
        lastPrompt: String,
        lastReply: String,
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        subjectName: String?,
        chapterTitle: String?,
        language: PreferredLanguage
    ): List<String> {
        // Show suggested prompts only when useful — skip after casual greetings
        if (GeminiTutorRepository.isCasualGreetingPrompt(lastPrompt) || lastReply.trim().length < 24) {
            return emptyList()
        }

        val promptLower = lastPrompt.lowercase()
        val replyLower = lastReply.lowercase()

        if (language == PreferredLanguage.ROMAN_URDU) {
            return listOf(
                "Isko ek example ke saath samjhao",
                "Mujhe is par ek practice sawal do",
                "Isko simple English mein summarize karo"
            )
        }

        val isCalculationOrFormula = listOf(
            "formula", "equation", "numerical", "calculate", "derive",
            "velocity", "force", "ohm", "kinetic", "quadratic", "integral",
            "matrix", "solve", "="
        ).any { it in promptLower || it in replyLower }

        val isAcademicContext = subjectName?.lowercase()?.let { it in promptLower } == true ||
            listOf(
                "physics", "chemistry", "biology", "math", "algebra", "reaction",
                "atom", "cell", "law", "theorem", "bise", "stbb", "chapter", "syllabus"
            ).any { it in promptLower || it in replyLower }

        return when {
            isCalculationOrFormula -> listOf(
                "Explain this with an example.",
                "Give me a practice numerical.",
                "Explain it in Roman Urdu."
            )
            isAcademicContext -> listOf(
                "Explain this with an example.",
                "Give me a practice question.",
                "Explain it in Roman Urdu."
            )
            else -> listOf(
                "Give a brief example.",
                "Summarize the key points in a table.",
                "Explain it in Roman Urdu."
            )
        }
    }

    private fun safeLogError(message: String, tr: Throwable) {
        runCatching { Log.e(TAG, message, tr) }
    }

    private companion object {
        const val TAG = "AiTutorViewModel"
        const val MAX_CACHED_BITMAPS = 16
    }
}

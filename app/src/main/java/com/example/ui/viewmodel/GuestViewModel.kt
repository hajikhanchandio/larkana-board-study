package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AcademicGroup
import com.example.data.model.BookmarkItem
import com.example.data.model.BookmarkType
import com.example.data.model.ClassLevel
import com.example.data.model.ExamPrepTask
import com.example.data.model.QuizAttempt
import com.example.data.model.QuizMode
import com.example.data.model.StudentProfile
import com.example.data.model.UiState
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Manages study state when the user browses as a guest without signing in.
 * Persists profile, attempts, bookmarks, and exam prep goals locally in Jetpack DataStore
 * with zero Firestore calls while reflecting updates immediately in UI state.
 */
class GuestViewModel(
    private val preferencesRepo: UserPreferencesRepository
) : ViewModel() {

    val profileState: StateFlow<UiState<StudentProfile>> = preferencesRepo.guestProfile
        .map<StudentProfile, UiState<StudentProfile>> { UiState.Success(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(
                StudentProfile(
                    id = "guest",
                    userId = "guest",
                    displayName = "Guest Student"
                )
            )
        )

    private val _attempts = MutableStateFlow<List<QuizAttempt>>(emptyList())
    val attemptsState: StateFlow<UiState<List<QuizAttempt>>> = _attempts
        .map<List<QuizAttempt>, UiState<List<QuizAttempt>>> { UiState.Success(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(emptyList())
        )

    private val _bookmarks = MutableStateFlow<List<BookmarkItem>>(emptyList())
    val bookmarksState: StateFlow<UiState<List<BookmarkItem>>> = _bookmarks
        .map<List<BookmarkItem>, UiState<List<BookmarkItem>>> { UiState.Success(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(emptyList())
        )

    private val _studyGoals = MutableStateFlow<List<ExamPrepTask>>(emptyList())
    val studyGoalsState: StateFlow<UiState<List<ExamPrepTask>>> = _studyGoals
        .map<List<ExamPrepTask>, UiState<List<ExamPrepTask>>> { UiState.Success(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(emptyList())
        )

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { preferencesRepo.guestAttempts.first() }
                .onSuccess { saved ->
                    if (saved.isNotEmpty() && _attempts.value.isEmpty()) {
                        _attempts.value = saved
                    }
                }
            runCatching { preferencesRepo.guestBookmarks.first() }
                .onSuccess { saved ->
                    if (saved.isNotEmpty() && _bookmarks.value.isEmpty()) {
                        _bookmarks.value = saved
                    }
                }
            runCatching { preferencesRepo.guestTasks.first() }
                .onSuccess { saved ->
                    if (saved.isNotEmpty() && _studyGoals.value.isEmpty()) {
                        _studyGoals.value = saved
                    }
                }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun updateClassAndGroup(classLevel: ClassLevel, group: AcademicGroup) {
        viewModelScope.launch {
            preferencesRepo.updateGuestClassAndGroup(classLevel, group)
            _statusMessage.value = "Updated to ${classLevel.title} • ${group.title}"
        }
    }

    fun updateProfileDetails(displayName: String, district: String, dailyGoalMcqs: Int) {
        viewModelScope.launch {
            preferencesRepo.updateGuestProfileDetails(displayName, district, dailyGoalMcqs)
            _statusMessage.value = "Student preferences saved on device"
        }
    }

    fun recordQuizAttempt(
        subjectId: String,
        subjectName: String,
        chapterTitle: String,
        classLevel: ClassLevel,
        mode: QuizMode,
        score: Int,
        totalQuestions: Int,
        durationSeconds: Int
    ) {
        val safeTotal = totalQuestions.coerceIn(1, 200)
        val safeScore = score.coerceIn(0, safeTotal)
        val attempt = QuizAttempt(
            id = "guest_attempt_${UUID.randomUUID()}",
            userId = "guest",
            subjectId = subjectId.ifBlank { "general" },
            subjectName = subjectName.ifBlank { "Subject" },
            chapterTitle = chapterTitle.ifBlank { "Practice Quiz" },
            classLevel = classLevel.code,
            mode = mode.name,
            score = safeScore.toLong(),
            totalQuestions = safeTotal.toLong(),
            durationSeconds = durationSeconds.coerceAtLeast(0).toLong()
        )
        _attempts.update { listOf(attempt) + it }
        viewModelScope.launch {
            preferencesRepo.recordGuestQuizTotals(safeScore, safeTotal)
            preferencesRepo.saveGuestAttempt(attempt)
        }
    }

    fun addBookmark(
        type: BookmarkType,
        title: String,
        subtitle: String,
        content: String,
        subjectId: String,
        classLevel: ClassLevel
    ) {
        val item = BookmarkItem(
            id = "guest_bm_${UUID.randomUUID()}",
            userId = "guest",
            itemType = type.name,
            title = title.trim().take(140).ifBlank { "Saved Study Item" },
            subtitle = subtitle.trim().take(140).ifBlank { "BISE Larkana" },
            content = content.trim().take(5000).ifBlank { "Saved note" },
            subjectId = subjectId.trim().take(60).ifBlank { "general" },
            classLevel = classLevel.code
        )
        _bookmarks.update { listOf(item) + it }
        viewModelScope.launch {
            preferencesRepo.saveGuestBookmarks(_bookmarks.value)
        }
        _statusMessage.value = "Saved on device (Sign in on Profile to sync)"
    }

    fun deleteBookmark(bookmarkId: String) {
        _bookmarks.update { list -> list.filterNot { it.id == bookmarkId } }
        viewModelScope.launch {
            preferencesRepo.saveGuestBookmarks(_bookmarks.value)
        }
        _statusMessage.value = "Bookmark removed"
    }

    fun addExamPrepTask(title: String, subjectName: String, classLevel: ClassLevel) {
        val cleanTitle = title.trim().take(140)
        if (cleanTitle.isBlank()) return
        val task = ExamPrepTask(
            id = "guest_task_${UUID.randomUUID()}",
            userId = "guest",
            title = cleanTitle,
            subjectName = subjectName.trim().take(80).ifBlank { "General" },
            classLevel = classLevel.code,
            done = false
        )
        _studyGoals.update { listOf(task) + it }
        viewModelScope.launch {
            preferencesRepo.saveGuestTasks(_studyGoals.value)
        }
        _statusMessage.value = "Revision task added"
    }

    fun toggleExamPrepTask(taskId: String, done: Boolean) {
        _studyGoals.update { list ->
            list.map { if (it.id == taskId) it.copy(done = done) else it }
        }
        viewModelScope.launch {
            preferencesRepo.saveGuestTasks(_studyGoals.value)
        }
    }

    fun deleteExamPrepTask(taskId: String) {
        _studyGoals.update { list -> list.filterNot { it.id == taskId } }
        viewModelScope.launch {
            preferencesRepo.saveGuestTasks(_studyGoals.value)
        }
    }
}

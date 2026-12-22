package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.FirestoreStudentRepository
import com.example.data.firebase.sanitizeErrorForStudent
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.model.AcademicGroup
import com.example.data.model.BookmarkItem
import com.example.data.model.BookmarkType
import com.example.data.model.ClassLevel
import com.example.data.model.ExamPrepTask
import com.example.data.model.QuizAttempt
import com.example.data.model.QuizMode
import com.example.data.model.StudentProfile
import com.example.data.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: FirestoreStudentRepository,
    private val currentUserId: String
) : ViewModel() {

    val profileState: StateFlow<UiState<StudentProfile>> = repository.observeProfile(currentUserId)
        .map<StudentProfile?, UiState<StudentProfile>> { profile ->
            UiState.Success(profile ?: StudentProfile(userId = currentUserId, displayName = "BISE Student"))
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(sanitizeErrorForStudent(rootError, "Failed to load student profile")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val attemptsState: StateFlow<UiState<List<QuizAttempt>>> = repository.observeQuizAttempts(currentUserId)
        .map<List<QuizAttempt>, UiState<List<QuizAttempt>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing quiz attempts", rootError)
            emit(UiState.Error(sanitizeErrorForStudent(rootError, "Failed to load quiz history")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val bookmarksState: StateFlow<UiState<List<BookmarkItem>>> = repository.observeBookmarks(currentUserId)
        .map<List<BookmarkItem>, UiState<List<BookmarkItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing bookmarks", rootError)
            emit(UiState.Error(sanitizeErrorForStudent(rootError, "Failed to load bookmarks")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val studyGoalsState: StateFlow<UiState<List<ExamPrepTask>>> = repository.observeExamPrepTasks(currentUserId)
        .map<List<ExamPrepTask>, UiState<List<ExamPrepTask>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing exam prep tasks", rootError)
            emit(UiState.Error(sanitizeErrorForStudent(rootError, "Failed to load exam prep plan")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isPhotoUpdating = MutableStateFlow(false)
    val isPhotoUpdating: StateFlow<Boolean> = _isPhotoUpdating.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun saveLocalProfilePhotoPreview(
        sourceUri: Uri,
        preferencesRepo: UserPreferencesRepository,
        onComplete: (Result<String>) -> Unit = {}
    ) {
        if (_isPhotoUpdating.value) return
        viewModelScope.launch {
            _isPhotoUpdating.value = true
            val result = preferencesRepo.savePickedProfilePhoto(sourceUri, currentUserId)
            _isPhotoUpdating.value = false
            result.onSuccess {
                _statusMessage.value = "Profile photo preview updated on this device"
            }.onFailure { err ->
                _statusMessage.value = sanitizeErrorForStudent(err, "Could not load selected image.")
            }
            onComplete(result)
        }
    }

    fun removeProfilePhoto(
        preferencesRepo: UserPreferencesRepository,
        clearCloudPhotoUrl: Boolean,
        onComplete: (Result<Unit>) -> Unit = {}
    ) {
        if (_isPhotoUpdating.value) return
        viewModelScope.launch {
            _isPhotoUpdating.value = true
            preferencesRepo.clearLocalProfilePhoto(currentUserId)
            val result = if (clearCloudPhotoUrl) {
                repository.updateProfilePhotoUrl(photoUrl = null)
            } else {
                Result.success(Unit)
            }
            _isPhotoUpdating.value = false
            result.onSuccess {
                _statusMessage.value = "Profile photo removed"
            }.onFailure { err ->
                _statusMessage.value = sanitizeErrorForStudent(err, "Could not remove profile photo.")
            }
            onComplete(result)
        }
    }

    fun restoreGoogleProfilePhoto(
        googlePhotoUrl: String,
        preferencesRepo: UserPreferencesRepository,
        onComplete: (Result<Unit>) -> Unit = {}
    ) {
        if (_isPhotoUpdating.value || googlePhotoUrl.isBlank()) return
        viewModelScope.launch {
            _isPhotoUpdating.value = true
            preferencesRepo.clearLocalProfilePhoto(currentUserId)
            val result = repository.updateProfilePhotoUrl(photoUrl = googlePhotoUrl)
            _isPhotoUpdating.value = false
            result.onSuccess {
                _statusMessage.value = "Google profile photo restored"
            }.onFailure { err ->
                _statusMessage.value = sanitizeErrorForStudent(err, "Could not restore Google profile photo.")
            }
            onComplete(result)
        }
    }

    fun ensureInitialized(displayName: String?, email: String?, photoUrl: String?) {
        viewModelScope.launch {
            repository.ensureProfileInitialized(displayName, email, photoUrl)
                .onFailure { err ->
                    _statusMessage.value = sanitizeErrorForStudent(err, "Could not initialize student profile.")
                }
        }
    }

    fun updateClassAndGroup(classLevel: ClassLevel, group: AcademicGroup) {
        viewModelScope.launch {
            repository.updateStudentClassAndGroup(classLevel, group)
                .onSuccess {
                    _statusMessage.value = "Updated to ${classLevel.title} • ${group.title}"
                }
                .onFailure { err ->
                    _statusMessage.value = sanitizeErrorForStudent(err, "Failed to update class & group.")
                }
        }
    }

    fun updateProfileDetails(displayName: String, district: String, dailyGoalMcqs: Int) {
        viewModelScope.launch {
            repository.updateStudentProfileDetails(displayName, district, dailyGoalMcqs)
                .onSuccess {
                    _statusMessage.value = "Student profile saved"
                }
                .onFailure { err ->
                    _statusMessage.value = sanitizeErrorForStudent(err, "Failed to save profile.")
                }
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
        viewModelScope.launch {
            repository.recordQuizAttempt(
                subjectId = subjectId,
                subjectName = subjectName,
                chapterTitle = chapterTitle,
                classLevel = classLevel,
                mode = mode,
                score = score,
                totalQuestions = totalQuestions,
                durationSeconds = durationSeconds
            ).onFailure { err ->
                _statusMessage.value = sanitizeErrorForStudent(err, "Could not save quiz score.")
            }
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
        viewModelScope.launch {
            repository.addBookmark(type, title, subtitle, content, subjectId, classLevel)
                .onSuccess {
                    _statusMessage.value = "Saved to Bookmarks"
                }
                .onFailure { err ->
                    _statusMessage.value = sanitizeErrorForStudent(err, "Failed to save bookmark.")
                }
        }
    }

    fun deleteBookmark(bookmarkId: String) {
        viewModelScope.launch {
            repository.deleteBookmark(bookmarkId)
                .onSuccess {
                    _statusMessage.value = "Bookmark removed"
                }
                .onFailure { err ->
                    _statusMessage.value = sanitizeErrorForStudent(err, "Failed to remove bookmark.")
                }
        }
    }

    fun addExamPrepTask(title: String, subjectName: String, classLevel: ClassLevel) {
        viewModelScope.launch {
            repository.addExamPrepTask(title, subjectName, classLevel)
                .onSuccess {
                    _statusMessage.value = "Revision task added"
                }
                .onFailure { err ->
                    _statusMessage.value = sanitizeErrorForStudent(err, "Could not add revision task.")
                }
        }
    }

    fun toggleExamPrepTask(taskId: String, done: Boolean) {
        viewModelScope.launch {
            repository.toggleExamPrepTask(taskId, done)
                .onFailure { err ->
                    _statusMessage.value = sanitizeErrorForStudent(err, "Failed to update task.")
                }
        }
    }

    fun deleteExamPrepTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteExamPrepTask(taskId)
                .onFailure { err ->
                    _statusMessage.value = sanitizeErrorForStudent(err, "Failed to delete task.")
                }
        }
    }

    private companion object {
        const val TAG = "MainViewModel"
    }
}

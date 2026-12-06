package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.GeminiTutorRepository
import com.example.data.firebase.sanitizeErrorForStudent
import com.example.data.model.ClassLevel
import com.example.data.model.EnglishLevel
import com.example.data.model.EnglishLessonRecord
import com.example.data.model.EnglishTopicFocus
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class EnglishTurnUiItem(
    val id: String = UUID.randomUUID().toString(),
    val studentText: String,
    val encouragement: String,
    val hasMistakes: Boolean,
    val correctedSentence: String,
    val explanation: String,
    val examples: List<String>,
    val nextQuestion: String,
    val nextDifficultyHint: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

data class EnglishTeacherUiState(
    val selectedClass: ClassLevel = ClassLevel.CLASS_9,
    val englishLevel: EnglishLevel = EnglishLevel.BEGINNER,
    val topicFocus: EnglishTopicFocus = EnglishTopicFocus.DAILY_CONVERSATION,
    val isLessonActive: Boolean = false,
    val isEvaluating: Boolean = false,
    val isSpeakerMuted: Boolean = false,
    val activeQuestion: String = EnglishTopicFocus.DAILY_CONVERSATION.starterQuestion,
    val turns: List<EnglishTurnUiItem> = emptyList(),
    val turnsCompleted: Int = 0,
    val mistakesCorrected: Int = 0,
    val pendingSpeakText: String? = null,
    val errorMessage: String? = null,
    val activeLessonId: String = UUID.randomUUID().toString()
)

class EnglishTeacherViewModel(
    private val geminiRepo: GeminiTutorRepository = GeminiTutorRepository(),
    private val prefsRepo: UserPreferencesRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(EnglishTeacherUiState())
    val uiState: StateFlow<EnglishTeacherUiState> = _uiState.asStateFlow()

    private var evaluationJob: Job? = null

    fun configureSetup(
        classLevel: ClassLevel? = null,
        level: EnglishLevel? = null,
        topic: EnglishTopicFocus? = null
    ) {
        _uiState.update { current ->
            val newTopic = topic ?: current.topicFocus
            current.copy(
                selectedClass = classLevel ?: current.selectedClass,
                englishLevel = level ?: current.englishLevel,
                topicFocus = newTopic,
                activeQuestion = if (current.turns.isEmpty()) newTopic.starterQuestion else current.activeQuestion
            )
        }
    }

    fun startLesson() {
        val state = _uiState.value
        val starter = state.topicFocus.starterQuestion
        _uiState.update {
            it.copy(
                isLessonActive = true,
                activeQuestion = starter,
                turns = emptyList(),
                turnsCompleted = 0,
                mistakesCorrected = 0,
                errorMessage = null,
                activeLessonId = "eng_${System.currentTimeMillis()}",
                pendingSpeakText = if (it.isSpeakerMuted) null else starter
            )
        }
    }

    fun toggleMute() {
        _uiState.update { it.copy(isSpeakerMuted = !it.isSpeakerMuted) }
    }

    fun consumePendingSpeech() {
        _uiState.update { it.copy(pendingSpeakText = null) }
    }

    fun endLesson() {
        evaluationJob?.cancel()
        _uiState.update { it.copy(isLessonActive = false, isEvaluating = false) }
    }

    fun submitStudentResponse(studentInput: String) {
        val cleaned = studentInput.trim()
        val snapshot = _uiState.value
        if (cleaned.isBlank() || snapshot.isEvaluating) return

        val recentSummary = snapshot.turns.takeLast(4).joinToString("\n") { turn ->
            "Q: ${turn.nextQuestion}\nStudent: ${turn.studentText}\nCorrected: ${turn.correctedSentence}"
        }
        val nextTurnNumber = snapshot.turnsCompleted + 1

        _uiState.update {
            it.copy(
                isLessonActive = true,
                isEvaluating = true,
                errorMessage = null
            )
        }

        evaluationJob?.cancel()
        evaluationJob = viewModelScope.launch {
            val result = geminiRepo.evaluateEnglishTeacherTurn(
                recentTurnsSummary = recentSummary,
                studentReply = cleaned,
                classLevel = snapshot.selectedClass,
                englishLevel = snapshot.englishLevel,
                topicFocus = snapshot.topicFocus,
                turnNumber = nextTurnNumber
            )

            result.fold(
                onSuccess = { eval ->
                    val newTurn = EnglishTurnUiItem(
                        studentText = cleaned,
                        encouragement = eval.encouragement,
                        hasMistakes = eval.hasMistakes,
                        correctedSentence = eval.correctedSentence,
                        explanation = eval.explanation,
                        examples = eval.examples,
                        nextQuestion = eval.nextQuestion,
                        nextDifficultyHint = eval.nextDifficultyHint
                    )
                    val updatedTurns = snapshot.turns + newTurn
                    val updatedMistakes = snapshot.mistakesCorrected + if (eval.hasMistakes) 1 else 0
                    val updatedCompleted = updatedTurns.size
                    val spokenFollowUp = buildString {
                        append(eval.encouragement)
                        append(" ")
                        if (eval.hasMistakes && eval.correctedSentence.isNotBlank()) {
                            append("A better way to say it is: ${eval.correctedSentence}. ")
                        }
                        append(eval.nextQuestion)
                    }

                    _uiState.update {
                        it.copy(
                            isEvaluating = false,
                            turns = updatedTurns,
                            turnsCompleted = updatedCompleted,
                            mistakesCorrected = updatedMistakes,
                            activeQuestion = eval.nextQuestion,
                            pendingSpeakText = if (it.isSpeakerMuted) null else spokenFollowUp,
                            errorMessage = null
                        )
                    }

                    prefsRepo?.recordEnglishLesson(
                        EnglishLessonRecord(
                            id = snapshot.activeLessonId,
                            topic = snapshot.topicFocus.label,
                            level = snapshot.englishLevel.label,
                            classCode = snapshot.selectedClass.code,
                            turnsCompleted = updatedCompleted,
                            mistakesCorrected = updatedMistakes,
                            lastFeedbackSummary = eval.explanation.take(140)
                        )
                    )
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isEvaluating = false,
                            errorMessage = sanitizeErrorForStudent(
                                error,
                                "English Teacher could not evaluate right now. Please retry."
                            )
                        )
                    }
                }
            )
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        evaluationJob?.cancel()
    }
}

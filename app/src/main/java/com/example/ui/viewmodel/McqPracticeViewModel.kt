package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.CurriculumMcqsAndTests
import com.example.data.firebase.GeminiTutorRepository
import com.example.data.firebase.sanitizeErrorForStudent
import com.example.data.model.AcademicGroup
import com.example.data.model.ClassLevel
import com.example.data.model.DifficultyLevel
import com.example.data.model.McqQuestion
import com.example.data.model.QuizMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class McqSessionState(
    val isLoading: Boolean = false,
    val isAppendingBatch: Boolean = false,
    val generationGeneratedCount: Int = 0,
    val generationTargetCount: Int = 0,
    val errorMessage: String? = null,
    val retryStatusNote: String? = null,
    val mode: QuizMode = QuizMode.PRACTICE,
    val difficulty: DifficultyLevel = DifficultyLevel.MEDIUM,
    val classLevel: ClassLevel = ClassLevel.CLASS_9,
    val academicGroup: AcademicGroup = AcademicGroup.SCIENCE_BIO,
    val subjectId: String = "",
    val subjectName: String = "",
    val chapterId: String = "",
    val chapterTitle: String = "",
    val questions: List<McqQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    val isFinished: Boolean = false,
    val elapsedSeconds: Int = 0,
    val timeLimitSeconds: Int? = null
) {
    val currentQuestion: McqQuestion?
        get() = questions.getOrNull(currentIndex)

    val correctCount: Int
        get() = questions.indices.count { idx ->
            selectedAnswers[idx] == questions[idx].correctIndex
        }
}

class McqPracticeViewModel(
    private val geminiRepo: GeminiTutorRepository = GeminiTutorRepository()
) : ViewModel() {

    private val _state = MutableStateFlow(McqSessionState())
    val state: StateFlow<McqSessionState> = _state.asStateFlow()

    private var timerJob: Job? = null
    private var generationJob: Job? = null
    private var lastAiRequest: LastAiMcqRequest? = null

    private data class LastAiMcqRequest(
        val classLevel: ClassLevel,
        val academicGroup: AcademicGroup,
        val subjectId: String,
        val subjectName: String,
        val chapterId: String,
        val chapterTitle: String,
        val count: Int,
        val difficulty: DifficultyLevel
    )

    init {
        viewModelScope.launch {
            geminiRepo.warmUpConnection()
        }
        viewModelScope.launch {
            geminiRepo.transientStatusMessage.collect { note ->
                _state.update { it.copy(retryStatusNote = note) }
            }
        }
    }

    fun startCurriculumQuiz(
        classLevel: ClassLevel,
        academicGroup: AcademicGroup = AcademicGroup.fromCode(null, classLevel),
        subjectId: String?,
        chapterTitle: String? = null,
        mode: QuizMode = QuizMode.PRACTICE,
        customQuestions: List<McqQuestion>? = null,
        timeLimitSeconds: Int? = null
    ) {
        generationJob?.cancel()
        timerJob?.cancel()
        val subject = subjectId?.let { CurriculumCatalog.findSubject(it) }
        val loadedQuestions = (customQuestions ?: CurriculumMcqsAndTests.mcqsFor(classLevel, subjectId))
            .shuffled()
        val resolvedSubjectName = subject?.name ?: "Mixed STBB Subjects"
        val resolvedChapter = chapterTitle ?: subject?.chapters?.firstOrNull()?.title ?: "Chapter Practice"
        val resolvedChapterId = subject?.chapters?.firstOrNull()?.id ?: ""

        _state.value = McqSessionState(
            isLoading = false,
            mode = mode,
            classLevel = classLevel,
            academicGroup = academicGroup,
            subjectId = subject?.id ?: "mixed_${classLevel.code}",
            subjectName = resolvedSubjectName,
            chapterId = resolvedChapterId,
            chapterTitle = resolvedChapter,
            questions = loadedQuestions,
            timeLimitSeconds = timeLimitSeconds
        )
        startTimer()
    }

    fun generateAiQuiz(
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        subjectId: String,
        subjectName: String,
        chapterId: String,
        chapterTitle: String,
        count: Int = 10,
        difficulty: DifficultyLevel = DifficultyLevel.MEDIUM
    ) {
        generationJob?.cancel()
        timerJob?.cancel()
        val safeCount = count.coerceIn(5, 50)
        lastAiRequest = LastAiMcqRequest(
            classLevel = classLevel,
            academicGroup = academicGroup,
            subjectId = subjectId,
            subjectName = subjectName,
            chapterId = chapterId,
            chapterTitle = chapterTitle,
            count = safeCount,
            difficulty = difficulty
        )
        _state.value = McqSessionState(
            isLoading = true,
            generationGeneratedCount = 0,
            generationTargetCount = safeCount,
            mode = QuizMode.AI_GENERATED,
            difficulty = difficulty,
            classLevel = classLevel,
            academicGroup = academicGroup,
            subjectId = subjectId,
            subjectName = subjectName,
            chapterId = chapterId,
            chapterTitle = chapterTitle
        )
        generationJob = viewModelScope.launch {
            try {
                val result = geminiRepo.generateDynamicMcqs(
                    classLevel = classLevel,
                    academicGroup = academicGroup,
                    subjectId = subjectId,
                    subjectName = subjectName,
                    chapterId = chapterId,
                    chapterTitle = chapterTitle,
                    count = safeCount,
                    difficulty = difficulty,
                    onProgress = { generated, target ->
                        _state.update {
                            it.copy(
                                generationGeneratedCount = generated,
                                generationTargetCount = target
                            )
                        }
                    }
                )
                result.fold(
                    onSuccess = { generated ->
                        _state.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = null,
                                questions = generated
                            )
                        }
                        startTimer()
                    },
                    onFailure = { error ->
                        _state.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = sanitizeErrorForStudent(error, "Failed to generate practice questions. Please try again.")
                            )
                        }
                    }
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = sanitizeErrorForStudent(e, "Failed to generate practice questions. Please try again.")
                    )
                }
            } finally {
                _state.update { current ->
                    if (current.isLoading) current.copy(isLoading = false, retryStatusNote = null) else current
                }
            }
        }
    }

    fun appendAiBatch(
        additionalCount: Int = 5,
        difficultyOverride: DifficultyLevel? = null
    ) {
        val current = _state.value
        if (current.isLoading || current.isAppendingBatch) return
        val safeAdditional = additionalCount.coerceIn(5, 10)
        val req = lastAiRequest
        val targetClass = req?.classLevel ?: current.classLevel
        val targetGroup = req?.academicGroup ?: current.academicGroup
        val targetSubjectId = req?.subjectId ?: current.subjectId
        val targetSubjectName = req?.subjectName ?: current.subjectName
        val targetChapterId = req?.chapterId ?: current.chapterId
        val targetChapterTitle = req?.chapterTitle ?: current.chapterTitle
        val targetDifficulty = difficultyOverride ?: current.difficulty
        val existingStems = current.questions.map { it.question }

        generationJob?.cancel()
        _state.update {
            it.copy(
                isAppendingBatch = true,
                errorMessage = null,
                generationGeneratedCount = 0,
                generationTargetCount = safeAdditional,
                difficulty = targetDifficulty
            )
        }

        generationJob = viewModelScope.launch {
            try {
                val result = geminiRepo.generateDynamicMcqs(
                    classLevel = targetClass,
                    academicGroup = targetGroup,
                    subjectId = targetSubjectId,
                    subjectName = targetSubjectName,
                    chapterId = targetChapterId,
                    chapterTitle = targetChapterTitle,
                    count = safeAdditional,
                    difficulty = targetDifficulty,
                    excludeQuestions = existingStems,
                    onProgress = { generated, target ->
                        _state.update {
                            it.copy(
                                generationGeneratedCount = generated,
                                generationTargetCount = target
                            )
                        }
                    }
                )
                result.fold(
                    onSuccess = { newQuestions ->
                        _state.update { s ->
                            val previousCount = s.questions.size
                            val merged = s.questions + newQuestions
                            val nextIdx = if (s.isFinished || s.currentIndex >= previousCount - 1) {
                                previousCount.coerceAtMost((merged.size - 1).coerceAtLeast(0))
                            } else {
                                s.currentIndex
                            }
                            s.copy(
                                isAppendingBatch = false,
                                isFinished = false,
                                errorMessage = null,
                                questions = merged,
                                currentIndex = nextIdx
                            )
                        }
                        startTimer()
                    },
                    onFailure = { error ->
                        _state.update {
                            it.copy(
                                isAppendingBatch = false,
                                errorMessage = sanitizeErrorForStudent(error, "Could not load another question batch. Please try again.")
                            )
                        }
                    }
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update {
                    it.copy(
                        isAppendingBatch = false,
                        errorMessage = sanitizeErrorForStudent(e, "Could not load another question batch. Please try again.")
                    )
                }
            } finally {
                _state.update { s ->
                    if (s.isAppendingBatch) s.copy(isAppendingBatch = false, retryStatusNote = null) else s
                }
            }
        }
    }

    fun retryLastGeneration() {
        val req = lastAiRequest ?: return
        generateAiQuiz(
            classLevel = req.classLevel,
            academicGroup = req.academicGroup,
            subjectId = req.subjectId,
            subjectName = req.subjectName,
            chapterId = req.chapterId,
            chapterTitle = req.chapterTitle,
            count = req.count,
            difficulty = req.difficulty
        )
    }

    fun selectOption(optionIndex: Int) {
        _state.update { current ->
            if (current.isFinished) return@update current
            val updated = current.selectedAnswers.toMutableMap()
            updated[current.currentIndex] = optionIndex
            current.copy(selectedAnswers = updated)
        }
    }

    fun jumpToQuestion(index: Int) {
        _state.update { current ->
            if (index in current.questions.indices) {
                current.copy(currentIndex = index)
            } else {
                current
            }
        }
    }

    fun nextQuestion() {
        _state.update { current ->
            if (current.currentIndex < current.questions.lastIndex) {
                current.copy(currentIndex = current.currentIndex + 1)
            } else {
                current
            }
        }
    }

    fun previousQuestion() {
        _state.update { current ->
            if (current.currentIndex > 0) {
                current.copy(currentIndex = current.currentIndex - 1)
            } else {
                current
            }
        }
    }

    fun finishQuiz(onAttemptComplete: (McqSessionState) -> Unit) {
        timerJob?.cancel()
        val finishedState = _state.value.copy(isFinished = true)
        _state.value = finishedState
        if (finishedState.questions.isNotEmpty()) {
            onAttemptComplete(finishedState)
        }
    }

    fun resetError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _state.value
                if (current.isFinished || current.isLoading || current.questions.isEmpty()) break
                val nextSec = current.elapsedSeconds + 1
                val limit = current.timeLimitSeconds
                if (limit != null && nextSec >= limit) {
                    _state.update { it.copy(elapsedSeconds = limit, isFinished = true) }
                    break
                } else {
                    _state.update { it.copy(elapsedSeconds = nextSec) }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        generationJob?.cancel()
    }
}

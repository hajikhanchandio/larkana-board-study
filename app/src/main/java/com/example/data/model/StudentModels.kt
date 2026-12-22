package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light Mode"),
    DARK("Dark Mode");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class ClassLevel(val code: String, val title: String, val subtitle: String, val boardStage: String) {
    CLASS_9("9", "Class 9", "SSC Part I (Matric)", "BISE Larkana • Sindh Textbook Board"),
    CLASS_10("10", "Class 10", "SSC Part II (Matric)", "BISE Larkana • Sindh Textbook Board"),
    CLASS_11("11", "Class 11", "HSC Part I (Inter)", "BISE Larkana • Sindh Textbook Board"),
    CLASS_12("12", "Class 12", "HSC Part II (Inter)", "BISE Larkana • Sindh Textbook Board");

    companion object {
        fun fromCode(code: String?): ClassLevel =
            entries.firstOrNull { it.code == code } ?: CLASS_9
    }
}

enum class AcademicGroup(
    val code: String,
    val title: String,
    val description: String,
    val forMatric: Boolean,
    val forInter: Boolean
) {
    SCIENCE_BIO(
        code = "SCIENCE_BIO",
        title = "Science (Biology)",
        description = "Physics, Chemistry, Biology, Mathematics & Compulsory STBB subjects",
        forMatric = true,
        forInter = false
    ),
    SCIENCE_CS(
        code = "SCIENCE_CS",
        title = "Science (Computer)",
        description = "Physics, Chemistry, Computer Science, Mathematics & Compulsory subjects",
        forMatric = true,
        forInter = false
    ),
    GENERAL_ARTS(
        code = "GENERAL_ARTS",
        title = "General / Humanities",
        description = "General Science, General Mathematics, Civics, Economics & Languages",
        forMatric = true,
        forInter = true
    ),
    PRE_MEDICAL(
        code = "PRE_MEDICAL",
        title = "Pre-Medical",
        description = "Biology, Physics, Chemistry & Compulsory English, Urdu/Sindhi, Islamiat/Pak Studies",
        forMatric = false,
        forInter = true
    ),
    PRE_ENGINEERING(
        code = "PRE_ENGINEERING",
        title = "Pre-Engineering",
        description = "Mathematics, Physics, Chemistry & Compulsory English, Urdu/Sindhi, Islamiat/Pak Studies",
        forMatric = false,
        forInter = true
    ),
    ICS(
        code = "ICS",
        title = "Computer Science (ICS)",
        description = "Computer Science, Mathematics, Physics & Compulsory STBB subjects",
        forMatric = false,
        forInter = true
    ),
    COMMERCE(
        code = "COMMERCE",
        title = "Commerce",
        description = "Principles of Accounting, Economics, Business Math & Compulsory subjects",
        forMatric = false,
        forInter = true
    );

    companion object {
        fun fromCode(code: String?, classLevel: ClassLevel): AcademicGroup {
            val match = entries.firstOrNull { it.code == code }
            val isMatric = classLevel == ClassLevel.CLASS_9 || classLevel == ClassLevel.CLASS_10
            if (match != null && ((isMatric && match.forMatric) || (!isMatric && match.forInter))) {
                return match
            }
            return if (isMatric) SCIENCE_BIO else PRE_MEDICAL
        }

        fun availableFor(classLevel: ClassLevel): List<AcademicGroup> {
            val isMatric = classLevel == ClassLevel.CLASS_9 || classLevel == ClassLevel.CLASS_10
            return entries.filter { if (isMatric) it.forMatric else it.forInter }
        }
    }
}

enum class QuizMode(val label: String) {
    PRACTICE("Chapter Practice"),
    AI_GENERATED("AI Smart Quiz"),
    MONTHLY_TEST("Monthly Test"),
    PAST_PAPER("Past Paper MCQs");

    companion object {
        fun fromRaw(raw: String?): QuizMode =
            entries.firstOrNull { it.name == raw } ?: PRACTICE
    }
}

enum class BookmarkType(val label: String) {
    NOTE("Study Note"),
    PAST_PAPER("Past Paper"),
    AI_ANSWER("AI Tutor"),
    CHAPTER("Chapter");

    companion object {
        fun fromRaw(raw: String?): BookmarkType =
            entries.firstOrNull { it.name == raw } ?: NOTE
    }
}

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val selectedClass: String = ClassLevel.CLASS_9.code,
    val academicGroup: String = AcademicGroup.SCIENCE_BIO.code,
    val district: String? = "Larkana",
    val dailyGoalMcqs: Long = 20L,
    val streakDays: Long = 1L,
    val totalMcqsSolved: Long = 0L,
    val totalCorrectMcqs: Long = 0L,
    val totalTestsTaken: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectId: String = "",
    val subjectName: String = "",
    val chapterTitle: String = "",
    val classLevel: String = ClassLevel.CLASS_9.code,
    val mode: String = QuizMode.PRACTICE.name,
    val score: Long = 0L,
    val totalQuestions: Long = 1L,
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BookmarkItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemType: String = BookmarkType.NOTE.name,
    val title: String = "",
    val subtitle: String = "",
    val content: String = "",
    val subjectId: String = "",
    val classLevel: String = ClassLevel.CLASS_9.code,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExamPrepTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subjectName: String = "",
    val classLevel: String = ClassLevel.CLASS_9.code,
    val done: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class PreferredLanguage(
    val code: String,
    val label: String,
    val speechLocaleTag: String
) {
    ENGLISH("en", "English", "en-US"),
    URDU("ur", "Urdu", "ur-PK"),
    ROMAN_URDU("roman_ur", "Roman Urdu", "ur-PK");

    companion object {
        fun fromCode(code: String?): PreferredLanguage =
            entries.firstOrNull { it.code == code || it.name == code } ?: ENGLISH
    }
}

enum class DifficultyLevel(
    val label: String,
    val promptGuidance: String
) {
    EASY("Easy", "Foundational textbook concepts, direct definitions, and straightforward single-step calculations."),
    MEDIUM("Medium", "Standard BISE Larkana board-exam difficulty combining conceptual understanding and multi-step numericals."),
    HARD("Hard", "Challenging board-level analytical problems, multi-concept numericals, equations, and nuanced distractors.")
}

enum class EnglishLevel(
    val label: String,
    val description: String
) {
    BEGINNER("Beginner", "Simple everyday sentences, basic tenses & core vocabulary"),
    INTERMEDIATE("Intermediate", "Confident school & daily conversation, tenses & phrasing"),
    ADVANCED("Advanced", "Academic fluency, formal expression & complex grammar")
}

enum class EnglishTopicFocus(
    val label: String,
    val starterQuestion: String
) {
    DAILY_CONVERSATION("Daily Conversation", "How did your morning go before you started studying today?"),
    INTRODUCTIONS("Introductions", "Can you introduce yourself, your class, and your favorite subject?"),
    GRAMMAR("Grammar & Tenses", "What did you learn in school or at home yesterday?"),
    VOCABULARY("Vocabulary", "Describe a topic you like using three clear English adjectives."),
    SENTENCE_BUILDING("Sentence Formation", "Explain why studying regularly helps students succeed in exams."),
    SCHOOL_ENGLISH("School & Exams", "Which board subject do you enjoy most and why?")
}

data class ContinueLearningRecord(
    val subjectId: String,
    val subjectName: String,
    val chapterId: String,
    val chapterTitle: String,
    val classCode: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class EnglishLessonRecord(
    val id: String,
    val topic: String,
    val level: String,
    val classCode: String,
    val turnsCompleted: Int,
    val mistakesCorrected: Int,
    val lastFeedbackSummary: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class SavedQuestionItem(
    val id: String,
    val subjectId: String,
    val subjectName: String,
    val classCode: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val savedAtMs: Long = System.currentTimeMillis()
)

data class StudyToolsSnapshot(
    val preferredLanguage: PreferredLanguage = PreferredLanguage.ENGLISH,
    val preferredVoiceGender: VoiceGender = VoiceGender.FEMALE,
    val localPhotoPath: String? = null,
    val completedChapterIds: Set<String> = emptySet(),
    val recentSubjectIds: List<String> = emptyList(),
    val continueLearning: ContinueLearningRecord? = null,
    val englishLessons: List<EnglishLessonRecord> = emptyList(),
    val savedQuestions: List<SavedQuestionItem> = emptyList(),
    val savedAnalyses: List<ResultAnalysisRecord> = emptyList(),
    val completedCourseLessonIds: Set<String> = emptySet(),
    val unlockedBadgeDates: Map<String, Long> = emptyMap(),
    val issuedCertificates: List<CertificateRecord> = emptyList(),
    val downloadedTextbookPaths: Map<String, String> = emptyMap(),
    val academicExtras: StudentAcademicExtras = StudentAcademicExtras(),
    val classHistory: List<ClassHistoryEntry> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class TutorChatMessageRecord(
    val id: String = "",
    val role: String = "user",
    val text: String = "",
    val timestampMs: Long = 0L,
    val attachmentUri: String = ""
)

@Keep
@IgnoreExtraProperties
data class TutorChatSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Chat",
    val subjectId: String = "",
    val subjectName: String = "",
    val preferredLanguage: String = PreferredLanguage.ENGLISH.code,
    val preview: String = "",
    val messageCount: Long = 0L,
    val messages: List<TutorChatMessageRecord> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

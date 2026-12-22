package com.example.data.model

enum class BiseGradingScheme(
    val code: String,
    val title: String,
    val passingPercent: Double,
    val summaryNote: String
) {
    IBCC_40(
        code = "IBCC_40",
        title = "IBCC New Standard (40% Pass)",
        passingPercent = 40.0,
        summaryNote = "IBCC 10-point framework (A++ to D Pass; U below 40%)"
    ),
    LEGACY_33(
        code = "LEGACY_33",
        title = "Legacy BISE Standard (33% Pass)",
        passingPercent = 33.0,
        summaryNote = "Legacy 7-point framework (A-1 to E Pass; F below 33%)"
    );

    companion object {
        fun fromCode(code: String?): BiseGradingScheme =
            entries.firstOrNull { it.code == code || it.name == code } ?: IBCC_40
    }
}

enum class ResultInputSource(val label: String) {
    QUIZ_HISTORY("In-App Quiz History"),
    MANUAL_MARKSHEET("Manual Marksheet"),
    UPLOADED_DOCUMENT_ASSISTED("Uploaded PDF / Image Review");

    companion object {
        fun fromName(raw: String?): ResultInputSource =
            entries.firstOrNull { it.name == raw } ?: MANUAL_MARKSHEET
    }
}

data class SubjectMarkEntry(
    val id: String,
    val subjectName: String,
    val obtainedMarks: Double,
    val totalMarks: Double,
    val theoryObtained: Double? = null,
    val practicalObtained: Double? = null
)

data class SubjectDiagnostic(
    val subjectName: String,
    val obtainedMarks: Double,
    val totalMarks: Double,
    val percentage: Double,
    val grade: String,
    val passed: Boolean,
    val recommendation: String
)

data class ResultAnalysisRecord(
    val id: String,
    val title: String,
    val classCode: String,
    val academicGroupCode: String,
    val gradingSchemeCode: String,
    val inputSourceName: String,
    val subjects: List<SubjectMarkEntry>,
    val totalObtained: Double,
    val totalMaximum: Double,
    val overallPercentage: Double,
    val overallGrade: String,
    val overallPassed: Boolean,
    val weakSubjectsSummary: String,
    val uploadedDocName: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class TextbookMedium(val label: String) {
    ENGLISH("English Medium"),
    URDU("Urdu Medium"),
    SINDHI("Sindhi Medium")
}

data class TextbookResource(
    val id: String,
    val subjectId: String,
    val title: String,
    val textbookCode: String,
    val classLevel: ClassLevel,
    val applicableGroups: Set<AcademicGroup>,
    val medium: TextbookMedium,
    val chaptersCount: Int,
    val officialPortalUrl: String = OfficialSourceUrls.STBB_EBOOKS_PORTAL,
    val sourceAttribution: String = "Sindh Textbook Board (Official Portal)",
    val stbbBookId: Int? = null,
    val subjectName: String = "",
    val coverUrl: String? = null,
    val isPdfAvailable: Boolean = true,
    val availabilityNote: String = ""
)

enum class PaperSourceType(val badgeLabel: String) {
    IN_APP_MODEL_PRACTICE("In-App Model Practice"),
    OFFICIAL_BISE_PORTAL("Official BISE Portal")
}

enum class CourseLessonKind(val label: String) {
    CHAPTER_NOTES("Chapter Notes"),
    MCQ_PRACTICE("MCQ Practice"),
    ENGLISH_COACH("English Speaking"),
    PAST_PAPER("Past Paper Section A")
}

data class CourseLessonStep(
    val id: String,
    val title: String,
    val durationMinutes: Int,
    val kind: CourseLessonKind,
    val subjectId: String,
    val chapterId: String? = null,
    val chapterTitle: String? = null
)

enum class CourseProvider(val badgeLabel: String) {
    APP_MARFANI("Marfani Technologies"),
    GOOGLE_EXTERNAL("Google Official (Free)")
}

enum class VoiceGender(
    val code: String,
    val label: String,
    val liveVoiceName: String
) {
    FEMALE(code = "female", label = "Female", liveVoiceName = "Aoede"),
    MALE(code = "male", label = "Male", liveVoiceName = "Puck");

    companion object {
        fun fromCode(code: String?): VoiceGender =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) || it.name.equals(code, ignoreCase = true) }
                ?: FEMALE
    }
}

data class StudentAcademicExtras(
    val firstName: String = "",
    val lastName: String = "",
    val rollNumber: String = "",
    val formNumber: String = "",
    val institution: String = "",
    val onboardingCompleted: Boolean = false
)

data class ClassHistoryEntry(
    val fromClassCode: String,
    val toClassCode: String,
    val academicGroupCode: String,
    val promotedAtMs: Long = System.currentTimeMillis(),
    val confirmedByStudent: Boolean = true
)

data class ExtractedSubjectLine(
    val subjectName: String,
    val obtainedMarks: Double? = null,
    val maxMarks: Double? = null,
    val statusOrGrade: String? = null
)

data class AiResultAnalysisOutput(
    val extractedText: String,
    val studentName: String,
    val studentPhotoUrl: String? = null,
    val detectedRollNumber: String? = null,
    val detectedBoardName: String? = null,
    val detectedSession: String? = null,
    val detectedTotalObtained: Double? = null,
    val verifiedMaxMarks: Double? = null,
    val verifiedPercentage: Double? = null,
    val detectedGrade: String? = null,
    val detectedStatus: String? = null,
    val detectedSubjects: List<ExtractedSubjectLine> = emptyList(),
    val explanation: String = "",
    val strengths: List<String> = emptyList(),
    val areasToImprove: List<String> = emptyList(),
    val nextSteps: List<String> = emptyList(),
    val disclaimer: String = "Analysis is based only on the extracted result text shown above. Always verify official marks on results.biselrk.edu.pk.",
    val extractionFailed: Boolean = false,
    val usedAiSummary: Boolean = false
)

data class LearningCourse(
    val id: String,
    val title: String,
    val subtitle: String,
    val classLevel: ClassLevel,
    val applicableGroups: Set<AcademicGroup>,
    val subjectId: String,
    val estimatedHours: Int,
    val lessons: List<CourseLessonStep>,
    val provider: CourseProvider = CourseProvider.APP_MARFANI,
    val externalUrl: String? = null,
    val externalCertificateNote: String? = null
)

data class AchievementBadge(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val currentValue: Int,
    val targetValue: Int,
    val unlocked: Boolean,
    val unlockedAtMs: Long? = null
)

data class CertificateRecord(
    val id: String,
    val courseId: String,
    val courseTitle: String,
    val studentName: String,
    val classTitle: String,
    val academicGroupTitle: String,
    val completionPercent: Int,
    val averageScorePercent: Int,
    val issuedAtMs: Long = System.currentTimeMillis(),
    val verificationCode: String
)

object OfficialSourceUrls {
    const val STBB_EBOOKS_PORTAL = "https://portal.stbb.edu.pk/ebooks"
    const val STBB_MAIN_SITE = "https://stbb.edu.pk"
    const val BISE_LARKANA_SITE = "https://www.biselrk.edu.pk"
    const val GOOGLE_GEN_AI_COURSE = "https://www.cloudskillsboost.google/courses/584"
    const val GOOGLE_AI_TRAINING_HUB = "https://grow.google/ai-training/"
    const val GOOGLE_ML_CRASH_COURSE = "https://developers.google.com/machine-learning/crash-course"
    const val GOOGLE_AI_SKILLS_OVERVIEW = "https://grow.google/certificates/ai-skills/"
}

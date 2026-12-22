package com.example.data.model

data class SubjectInfo(
    val id: String,
    val name: String,
    val classLevel: ClassLevel,
    val textbookCode: String,
    val totalMarks: Int,
    val mcqMarks: Int,
    val shortMarks: Int,
    val longMarks: Int,
    val description: String,
    val isCompulsory: Boolean,
    val applicableGroups: Set<AcademicGroup>,
    val chapters: List<ChapterInfo>
)

data class ChapterInfo(
    val id: String,
    val number: Int,
    val title: String,
    val summary: String,
    val boardWeightagePercent: Int,
    val keyConcepts: List<String>,
    val formulasAndLaws: List<String>,
    val shortQuestions: List<BoardQuestion>,
    val longQuestions: List<String>,
    val examTip: String
)

data class BoardQuestion(
    val question: String,
    val conciseAnswer: String
)

data class McqQuestion(
    val id: String,
    val subjectId: String,
    val chapterId: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val isAiGenerated: Boolean = false
)

data class PastPaper(
    val id: String,
    val year: Int,
    val session: String, // "Annual" or "Supplementary"
    val groupShift: String, // "Morning" or "Evening"
    val classLevel: ClassLevel,
    val subjectId: String,
    val subjectName: String,
    val totalMarks: Int,
    val durationMinutes: Int,
    val sectionAMcqs: List<McqQuestion>,
    val sectionBShortQuestions: List<String>,
    val sectionCLongQuestions: List<String>,
    val sourceType: PaperSourceType = PaperSourceType.IN_APP_MODEL_PRACTICE,
    val sourceLabel: String = "In-App Model Practice (BISE Pattern)",
    val officialPortalUrl: String? = OfficialSourceUrls.BISE_LARKANA_SITE
)

data class MonthlyTestTemplate(
    val id: String,
    val monthLabel: String,
    val title: String,
    val classLevel: ClassLevel,
    val subjectId: String,
    val subjectName: String,
    val questionCount: Int,
    val durationMinutes: Int,
    val chaptersCovered: String
)

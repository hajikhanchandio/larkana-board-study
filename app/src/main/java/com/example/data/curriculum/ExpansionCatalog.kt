package com.example.data.curriculum

import com.example.data.model.AcademicGroup
import com.example.data.model.AchievementBadge
import com.example.data.model.CertificateRecord
import com.example.data.model.ClassLevel
import com.example.data.model.CourseLessonKind
import com.example.data.model.CourseLessonStep
import com.example.data.model.CourseProvider
import com.example.data.model.LearningCourse
import com.example.data.model.OfficialSourceUrls
import com.example.data.model.QuizAttempt
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.TextbookMedium
import com.example.data.model.TextbookResource

object ExpansionCatalog {

    val stbbTextbooks: List<TextbookResource> by lazy {
        StbbOfficialCatalog.allVerifiedBooks
    }

    fun textbookSubjectsFor(classLevel: ClassLevel, books: List<TextbookResource> = stbbTextbooks): List<String> =
        books
            .filter { it.classLevel == classLevel }
            .map { it.subjectName.ifBlank { it.title } }
            .distinct()
            .sorted()

    fun textbooksFor(
        classLevel: ClassLevel,
        medium: TextbookMedium? = null,
        query: String = "",
        subjectTitle: String? = null,
        sourceBooks: List<TextbookResource> = stbbTextbooks
    ): List<TextbookResource> {
        val q = query.trim().lowercase()
        return sourceBooks
            .filter { book ->
                val canonical = book.subjectName.ifBlank { book.title }
                book.classLevel == classLevel &&
                    (medium == null || book.medium == medium) &&
                    (subjectTitle.isNullOrBlank() ||
                        canonical.equals(subjectTitle, ignoreCase = true) ||
                        book.title.equals(subjectTitle, ignoreCase = true)) &&
                    (q.isBlank() ||
                        book.title.lowercase().contains(q) ||
                        canonical.lowercase().contains(q) ||
                        book.medium.label.lowercase().contains(q) ||
                        book.textbookCode.lowercase().contains(q) ||
                        book.stbbBookId?.toString()?.contains(q) == true)
            }
            .distinctBy { it.stbbBookId ?: it.id }
    }

    fun textbookMediumCountsFor(
        classLevel: ClassLevel,
        books: List<TextbookResource> = stbbTextbooks
    ): Map<TextbookMedium, Int> = books
        .filter { it.classLevel == classLevel }
        .groupingBy { it.medium }
        .eachCount()

    fun combinedTextbooksFor(
        classLevel: ClassLevel,
        medium: TextbookMedium? = null,
        query: String = "",
        subjectTitle: String? = null,
        sourceBooks: List<TextbookResource> = stbbTextbooks
    ): List<TextbookResource> {
        val q = query.trim().lowercase()
        return StbbOfficialCatalog.combinedEditionsFor(classLevel, sourceBooks)
            .filter { book ->
                val canonical = book.subjectName.ifBlank { book.title }
                (medium == null || book.medium == medium) &&
                    (subjectTitle.isNullOrBlank() ||
                        canonical.equals(subjectTitle, ignoreCase = true) ||
                        book.title.equals(subjectTitle, ignoreCase = true)) &&
                    (q.isBlank() ||
                        book.title.lowercase().contains(q) ||
                        canonical.lowercase().contains(q) ||
                        book.medium.label.lowercase().contains(q) ||
                        book.textbookCode.lowercase().contains(q) ||
                        book.stbbBookId?.toString()?.contains(q) == true)
            }
            .distinctBy { it.stbbBookId ?: it.id }
    }

    val freeCourses: List<LearningCourse> by lazy {
        val subjectCourses = CurriculumCatalog.allSubjects.map { subject ->
            val steps = buildList {
                subject.chapters.forEach { ch ->
                    add(
                        CourseLessonStep(
                            id = "lesson_${subject.id}_${ch.id}_notes",
                            title = "Ch ${ch.number}: ${ch.title} — Study Notes",
                            durationMinutes = 15,
                            kind = CourseLessonKind.CHAPTER_NOTES,
                            subjectId = subject.id,
                            chapterId = ch.id,
                            chapterTitle = ch.title
                        )
                    )
                }
                add(
                    CourseLessonStep(
                        id = "lesson_${subject.id}_mcq",
                        title = "${subject.name} STBB MCQ Assessment",
                        durationMinutes = 12,
                        kind = CourseLessonKind.MCQ_PRACTICE,
                        subjectId = subject.id,
                        chapterTitle = "${subject.name} Complete Track"
                    )
                )
                if (CurriculumPastPapers.papersFor(subject.classLevel, subject.id).isNotEmpty()) {
                    add(
                        CourseLessonStep(
                            id = "lesson_${subject.id}_pastpaper",
                            title = "${subject.name} Section A Model Paper Drill",
                            durationMinutes = 15,
                            kind = CourseLessonKind.PAST_PAPER,
                            subjectId = subject.id,
                            chapterTitle = "${subject.name} Model Practice"
                        )
                    )
                }
            }
            LearningCourse(
                id = "course_${subject.id}",
                title = "${subject.name} Mastery Track",
                subtitle = "${subject.classLevel.title} • ${subject.chapters.size} STBB Chapters + MCQ Assessment",
                classLevel = subject.classLevel,
                applicableGroups = subject.applicableGroups,
                subjectId = subject.id,
                estimatedHours = (steps.sumOf { it.durationMinutes } / 60.0).coerceAtLeast(1.0).toInt(),
                lessons = steps
            )
        }

        val englishTrack = ClassLevel.entries.map { cls ->
            LearningCourse(
                id = "course_spoken_english_${cls.code}",
                title = "Academic English & Essay Fluency (${cls.title})",
                subtitle = "Speaking Coach drills, board grammar & clear sentence formation",
                classLevel = cls,
                applicableGroups = AcademicGroup.entries.toSet(),
                subjectId = "eng_${cls.code}",
                estimatedHours = 2,
                lessons = listOf(
                    CourseLessonStep(
                        id = "lesson_eng_${cls.code}_speaking_1",
                        title = "English Speaking Coach — Daily Board Conversation",
                        durationMinutes = 10,
                        kind = CourseLessonKind.ENGLISH_COACH,
                        subjectId = "eng_${cls.code}"
                    ),
                    CourseLessonStep(
                        id = "lesson_eng_${cls.code}_mcq",
                        title = "Grammar, Comprehension & Vocabulary Quiz",
                        durationMinutes = 15,
                        kind = CourseLessonKind.MCQ_PRACTICE,
                        subjectId = "eng_${cls.code}",
                        chapterTitle = "Grammar & Board English"
                    )
                )
            )
        }

        subjectCourses + englishTrack
    }

    val verifiedGoogleAiCourses: List<LearningCourse> by lazy {
        listOf(
            LearningCourse(
                id = "google_intro_gen_ai",
                title = "Introduction to Generative AI",
                subtitle = "Google Cloud Skills Boost — microlearning overview of generative AI, LLMs, and responsible use.",
                classLevel = ClassLevel.CLASS_12,
                applicableGroups = AcademicGroup.entries.toSet(),
                subjectId = "ai_google",
                estimatedHours = 1,
                lessons = emptyList(),
                provider = CourseProvider.GOOGLE_EXTERNAL,
                externalUrl = OfficialSourceUrls.GOOGLE_GEN_AI_COURSE,
                externalCertificateNote = "External Google Cloud Skills Boost completion badge (issued by Google, not by this app)."
            ),
            LearningCourse(
                id = "google_ai_training_hub",
                title = "Grow with Google — AI Training",
                subtitle = "Official Google hub with free beginner-friendly AI training resources and practical guides.",
                classLevel = ClassLevel.CLASS_12,
                applicableGroups = AcademicGroup.entries.toSet(),
                subjectId = "ai_google",
                estimatedHours = 2,
                lessons = emptyList(),
                provider = CourseProvider.GOOGLE_EXTERNAL,
                externalUrl = OfficialSourceUrls.GOOGLE_AI_TRAINING_HUB,
                externalCertificateNote = "Official external Google resource. Any credentials are managed directly by Google."
            ),
            LearningCourse(
                id = "google_ml_crash_course",
                title = "Machine Learning Crash Course",
                subtitle = "Google Developers — self-study guide covering core ML concepts, neural networks, and interactive exercises.",
                classLevel = ClassLevel.CLASS_12,
                applicableGroups = AcademicGroup.entries.toSet(),
                subjectId = "ai_google",
                estimatedHours = 15,
                lessons = emptyList(),
                provider = CourseProvider.GOOGLE_EXTERNAL,
                externalUrl = OfficialSourceUrls.GOOGLE_ML_CRASH_COURSE,
                externalCertificateNote = "Free official self-study course on Google Developers (does not issue an official BISE certificate)."
            ),
            LearningCourse(
                id = "google_ai_skills_overview",
                title = "Grow with Google — AI Skills",
                subtitle = "Explore Google AI learning paths and career skills documentation.",
                classLevel = ClassLevel.CLASS_12,
                applicableGroups = AcademicGroup.entries.toSet(),
                subjectId = "ai_google",
                estimatedHours = 1,
                lessons = emptyList(),
                provider = CourseProvider.GOOGLE_EXTERNAL,
                externalUrl = OfficialSourceUrls.GOOGLE_AI_SKILLS_OVERVIEW,
                externalCertificateNote = "Official Google overview page. Some partner certificates may have separate terms."
            )
        )
    }

    fun coursesFor(classLevel: ClassLevel, group: AcademicGroup): List<LearningCourse> {
        return freeCourses.filter { course ->
            course.classLevel == classLevel && (group in course.applicableGroups || course.applicableGroups.size >= 4)
        }
    }

    fun evaluateBadges(
        profile: StudentProfile?,
        attempts: List<QuizAttempt>,
        studyTools: StudyToolsSnapshot
    ): List<AchievementBadge> {
        val mcqsSolved = (profile?.totalMcqsSolved ?: 0L).toInt()
        val testsTaken = maxOf(profile?.totalTestsTaken ?: 0L, attempts.size.toLong()).toInt()
        val chaptersDone = studyTools.completedChapterIds.size
        val englishSessions = studyTools.englishLessons.size
        val analysesCount = studyTools.savedAnalyses.size
        val completedCourses = freeCourses.count { course ->
            course.lessons.isNotEmpty() && course.lessons.all { it.id in studyTools.completedCourseLessonIds }
        }
        val bestAccuracy = attempts.maxOfOrNull {
            ((it.score.toDouble() / it.totalQuestions.coerceAtLeast(1L).toDouble()) * 100.0).toInt()
        } ?: 0

        return listOf(
            AchievementBadge(
                id = "badge_first_quiz",
                title = "First Board Drill",
                description = "Complete your first MCQ quiz or monthly test.",
                category = "Practice",
                currentValue = testsTaken.coerceAtMost(1),
                targetValue = 1,
                unlocked = testsTaken >= 1,
                unlockedAtMs = studyTools.unlockedBadgeDates["badge_first_quiz"]
            ),
            AchievementBadge(
                id = "badge_50_mcqs",
                title = "STBB Scholar (50 MCQs)",
                description = "Solve at least 50 practice or AI-generated MCQs.",
                category = "Practice",
                currentValue = mcqsSolved.coerceAtMost(50),
                targetValue = 50,
                unlocked = mcqsSolved >= 50,
                unlockedAtMs = studyTools.unlockedBadgeDates["badge_50_mcqs"]
            ),
            AchievementBadge(
                id = "badge_chapters_3",
                title = "Syllabus Explorer",
                description = "Mark 3 STBB textbook chapters as completed.",
                category = "Syllabus",
                currentValue = chaptersDone.coerceAtMost(3),
                targetValue = 3,
                unlocked = chaptersDone >= 3,
                unlockedAtMs = studyTools.unlockedBadgeDates["badge_chapters_3"]
            ),
            AchievementBadge(
                id = "badge_sharp_80",
                title = "Distinction Pace (80%+)",
                description = "Score 80% or higher on any recorded quiz.",
                category = "Mastery",
                currentValue = bestAccuracy.coerceAtMost(80),
                targetValue = 80,
                unlocked = bestAccuracy >= 80,
                unlockedAtMs = studyTools.unlockedBadgeDates["badge_sharp_80"]
            ),
            AchievementBadge(
                id = "badge_english_coach",
                title = "Confident Speaker",
                description = "Complete at least 1 English Speaking Coach session.",
                category = "Speaking",
                currentValue = englishSessions.coerceAtMost(1),
                targetValue = 1,
                unlocked = englishSessions >= 1,
                unlockedAtMs = studyTools.unlockedBadgeDates["badge_english_coach"]
            ),
            AchievementBadge(
                id = "badge_result_analyst",
                title = "Goal-Driven Planner",
                description = "Save your first Smart Result Analysis report.",
                category = "Analytics",
                currentValue = analysesCount.coerceAtMost(1),
                targetValue = 1,
                unlocked = analysesCount >= 1,
                unlockedAtMs = studyTools.unlockedBadgeDates["badge_result_analyst"]
            ),
            AchievementBadge(
                id = "badge_course_finisher",
                title = "Track Finisher",
                description = "Complete all lessons in any Free Learning Course.",
                category = "Courses",
                currentValue = completedCourses.coerceAtMost(1),
                targetValue = 1,
                unlocked = completedCourses >= 1,
                unlockedAtMs = studyTools.unlockedBadgeDates["badge_course_finisher"]
            )
        )
    }

    fun buildCertificateForCourse(
        course: LearningCourse,
        studentName: String,
        groupTitle: String,
        averageScorePercent: Int
    ): CertificateRecord {
        val cleanCode = "LBS-MT-${course.classLevel.code}-${course.subjectId.uppercase().take(6)}-${(System.currentTimeMillis() % 10000)}"
        return CertificateRecord(
            id = "cert_${course.id}",
            courseId = course.id,
            courseTitle = course.title,
            studentName = studentName.ifBlank { "BISE Student" },
            classTitle = course.classLevel.title,
            academicGroupTitle = groupTitle,
            completionPercent = 100,
            averageScorePercent = averageScorePercent.coerceIn(0, 100),
            verificationCode = cleanCode
        )
    }
}

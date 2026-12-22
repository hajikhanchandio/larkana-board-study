package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import java.io.File
import androidx.test.core.app.ApplicationProvider
import com.example.data.curriculum.CurriculumPastPapers
import com.example.data.curriculum.ExpansionCatalog
import com.example.data.model.AcademicGroup
import com.example.data.model.BiseGradingScheme
import com.example.data.model.ClassLevel
import com.example.data.model.OfficialSourceUrls
import com.example.data.model.PaperSourceType
import com.example.data.model.QuizAttempt
import com.example.data.model.ResultInputSource
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.SubjectMarkEntry
import com.example.data.model.TextbookMedium
import com.example.data.model.UiState
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.result.BiseGradingEngine
import com.example.ui.screens.StudentProfileScreen
import com.example.ui.theme.LarkanaBoardStudyTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExpansionFeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `bise grading engine distinguishes IBCC 40 percent pass and legacy 33 percent pass`() {
        val borderlineEntries = listOf(
            SubjectMarkEntry("s1", "Physics", 36.0, 100.0),
            SubjectMarkEntry("s2", "English", 82.0, 100.0)
        )

        val ibccReport = BiseGradingEngine.evaluate(borderlineEntries, BiseGradingScheme.IBCC_40)
        assertFalse("36% must not pass under IBCC 40% rule", ibccReport.overallPassed)
        assertEquals("U", ibccReport.overallGrade)
        assertFalse(ibccReport.subjectDiagnostics.first().passed)
        assertEquals("B++", ibccReport.subjectDiagnostics[1].grade)

        val legacyReport = BiseGradingEngine.evaluate(borderlineEntries, BiseGradingScheme.LEGACY_33)
        assertTrue("36% passes under legacy 33% rule", legacyReport.overallPassed)
        assertEquals("C", legacyReport.overallGrade)
        assertEquals("E", legacyReport.subjectDiagnostics.first().grade)
        assertEquals("A-1", legacyReport.subjectDiagnostics[1].grade)
    }

    @Test
    fun `bise grading engine validates invalid mark entries and converts quiz history`() {
        assertNotNull(BiseGradingEngine.validateEntries(emptyList()))
        assertNotNull(
            BiseGradingEngine.validateEntries(
                listOf(SubjectMarkEntry("s1", "Chemistry", 105.0, 100.0))
            )
        )
        assertNotNull(
            BiseGradingEngine.validateEntries(
                listOf(SubjectMarkEntry("s1", "", 50.0, 100.0))
            )
        )
        assertNull(
            BiseGradingEngine.validateEntries(
                listOf(SubjectMarkEntry("s1", "Biology", 88.0, 100.0))
            )
        )

        val quizAttempts = listOf(
            QuizAttempt(id = "a1", subjectName = "Physics", score = 8, totalQuestions = 10),
            QuizAttempt(id = "a2", subjectName = "Physics", score = 9, totalQuestions = 10),
            QuizAttempt(id = "a3", subjectName = "Chemistry", score = 5, totalQuestions = 10)
        )
        val entries = BiseGradingEngine.entriesFromQuizAttempts(quizAttempts)
        assertEquals(2, entries.size)
        val chemistry = entries.first { it.subjectName == "Chemistry" }
        val physics = entries.first { it.subjectName == "Physics" }
        assertEquals(5.0, chemistry.obtainedMarks, 0.01)
        assertEquals(17.0, physics.obtainedMarks, 0.01)
        assertEquals(20.0, physics.totalMarks, 0.01)
    }

    @Test
    fun `stbb textbook library spans classes 9 to 12 with verified official portals only`() {
        val all = com.example.data.curriculum.StbbOfficialCatalog.allVerifiedBooks
        assertEquals(56, all.size)
        assertEquals(23, ExpansionCatalog.textbooksFor(ClassLevel.CLASS_9).size)
        assertEquals(16, ExpansionCatalog.textbooksFor(ClassLevel.CLASS_10).size)
        assertEquals(9, ExpansionCatalog.textbooksFor(ClassLevel.CLASS_11).size)
        assertEquals(8, ExpansionCatalog.textbooksFor(ClassLevel.CLASS_12).size)
        assertEquals(all.size, all.map { it.id }.distinct().size)
        assertEquals(all.size, all.mapNotNull { it.stbbBookId }.distinct().size)

        ClassLevel.entries.forEach { cls ->
            val books = ExpansionCatalog.textbooksFor(cls)
            assertTrue("Expected STBB textbooks for ${cls.title}", books.isNotEmpty())
            assertTrue(
                "All textbook URLs must point to verified ebooks.stbb.edu.pk/book.php?id=",
                books.all { it.officialPortalUrl.startsWith("https://ebooks.stbb.edu.pk/book.php?id=") }
            )
            assertTrue(
                "Unavailable notes should explain missing portal books honestly",
                com.example.data.curriculum.StbbOfficialCatalog.unavailableOnPortalNotes(cls).isNotEmpty()
            )
        }
        assertTrue(ExpansionCatalog.textbooksFor(ClassLevel.CLASS_9, TextbookMedium.ENGLISH).isNotEmpty())
        assertTrue(ExpansionCatalog.textbooksFor(ClassLevel.CLASS_9, TextbookMedium.URDU).isNotEmpty())
        assertTrue(ExpansionCatalog.textbooksFor(ClassLevel.CLASS_9, TextbookMedium.SINDHI).isNotEmpty())

        // Verify live HTML parsers de-duplicate by stbbBookId and validate host strictly
        val sampleHtml = """
            <a href="https://ebooks.stbb.edu.pk/book.php?id=174"><img src="https://ebooks.stbb.edu.pk/uploads/books_images/p.jpg"><span>English</span><h3>Physics IX</h3><span>IX</span></a>
            <a href="https://ebooks.stbb.edu.pk/book.php?id=174"><img src="https://ebooks.stbb.edu.pk/uploads/books_images/p.jpg"><span>English</span><h3>Physics IX</h3><span>IX</span></a>
        """.trimIndent()
        val parsed = com.example.data.textbook.StbbPortalRepository.parseClassPageHtml(sampleHtml, ClassLevel.CLASS_9)
        assertEquals(1, parsed.size)
        assertEquals(174, parsed.first().stbbBookId)

        val validProxyHtml = """<a href="https://ebooks.stbb.edu.pk/pdf_proxy.php?id=174&amp;exp=9999&amp;token=abc&download=1">DL</a>"""
        assertEquals(
            "https://ebooks.stbb.edu.pk/pdf_proxy.php?id=174&exp=9999&token=abc&download=1",
            com.example.data.textbook.StbbPortalRepository.extractFreshPdfProxyUrl(validProxyHtml)
        )
        assertNull(
            com.example.data.textbook.StbbPortalRepository.extractFreshPdfProxyUrl(
                """<a href="https://evil.example.com/pdf_proxy.php?id=1&download=1">bad</a>"""
            )
        )
    }

    @Test
    fun `evaluateBadges counts recorded attempts accurately even when profile counter lags`() {
        val laggingProfile = StudentProfile(id = "u1", userId = "u1", totalTestsTaken = 0L, totalMcqsSolved = 10L)
        val attempts = listOf(QuizAttempt(id = "q1", subjectName = "Physics", score = 7, totalQuestions = 10))
        val badges = ExpansionCatalog.evaluateBadges(laggingProfile, attempts, StudyToolsSnapshot())
        assertTrue(badges.first { it.id == "badge_first_quiz" }.unlocked)
    }

    @Test
    fun `past papers have explicit verified provenance labels and official bise portal url`() {
        val papers = CurriculumPastPapers.pastPapers
        assertTrue(papers.isNotEmpty())
        assertTrue(papers.all { it.sourceType == PaperSourceType.IN_APP_MODEL_PRACTICE })
        assertTrue(papers.all { it.officialPortalUrl == OfficialSourceUrls.BISE_LARKANA_SITE })
        assertTrue(papers.all { it.sourceLabel.isNotBlank() })
    }

    @Test
    fun `badges and course completion certificates evaluate deterministically`() {
        val courses = ExpansionCatalog.coursesFor(ClassLevel.CLASS_10, AcademicGroup.SCIENCE_BIO)
        assertTrue(courses.isNotEmpty())
        val firstCourse = courses.first()
        val completedLessonIds = firstCourse.lessons.map { it.id }.toSet()

        val profile = StudentProfile(
            id = "u1",
            userId = "u1",
            displayName = "Areeba Shaikh",
            totalMcqsSolved = 55L,
            totalTestsTaken = 2L
        )
        val attempts = listOf(
            QuizAttempt(id = "q1", subjectName = "Physics", score = 9, totalQuestions = 10)
        )
        val snapshot = StudyToolsSnapshot(
            completedChapterIds = setOf("c1", "c2", "c3"),
            completedCourseLessonIds = completedLessonIds
        )

        val badges = ExpansionCatalog.evaluateBadges(profile, attempts, snapshot)
        assertTrue(badges.first { it.id == "badge_first_quiz" }.unlocked)
        assertTrue(badges.first { it.id == "badge_50_mcqs" }.unlocked)
        assertTrue(badges.first { it.id == "badge_chapters_3" }.unlocked)
        assertTrue(badges.first { it.id == "badge_sharp_80" }.unlocked)
        assertTrue(badges.first { it.id == "badge_course_finisher" }.unlocked)

        val cert = ExpansionCatalog.buildCertificateForCourse(
            course = firstCourse,
            studentName = "Areeba Shaikh",
            groupTitle = AcademicGroup.SCIENCE_BIO.title,
            averageScorePercent = 90
        )
        assertEquals("Areeba Shaikh", cert.studentName)
        assertEquals(100, cert.completionPercent)
        assertTrue(cert.verificationCode.startsWith("LBS-"))
    }

    @Test
    fun `user preferences repository persists analyses, course lessons, certificates, and textbook pdfs`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repo = UserPreferencesRepository(context)

            val record = BiseGradingEngine.buildRecord(
                title = "Pre-Board Diagnostic",
                classLevel = ClassLevel.CLASS_10,
                group = AcademicGroup.SCIENCE_BIO,
                scheme = BiseGradingScheme.IBCC_40,
                inputSource = ResultInputSource.MANUAL_MARKSHEET,
                entries = listOf(SubjectMarkEntry("s1", "Physics", 85.0, 100.0))
            )
            repo.saveResultAnalysis(record)
            val afterSave = repo.studyToolsSnapshot.first()
            assertTrue(afterSave.savedAnalyses.any { it.id == record.id })

            val lessonId = "test_lesson_1"
            val toggledOn = repo.toggleCourseLessonCompleted(lessonId)
            assertTrue(toggledOn)
            assertTrue(lessonId in repo.studyToolsSnapshot.first().completedCourseLessonIds)

            val course = ExpansionCatalog.coursesFor(ClassLevel.CLASS_10, AcademicGroup.SCIENCE_BIO).first()
            val cert = ExpansionCatalog.buildCertificateForCourse(course, "Test Student", "Science", 88)
            repo.saveCertificate(cert)
            assertTrue(repo.studyToolsSnapshot.first().issuedCertificates.any { it.courseId == course.id })

            val tempPdf = File(context.cacheDir, "stbb_sample_test.pdf").apply {
                writeText("%PDF-1.4\n")
            }
            repo.saveTextbookLocalPdfPath("tb_test", tempPdf.absolutePath)
            assertEquals(tempPdf.absolutePath, repo.studyToolsSnapshot.first().downloadedTextbookPaths["tb_test"])
            tempPdf.delete()

            repo.deleteResultAnalysis(record.id)
            assertFalse(repo.studyToolsSnapshot.first().savedAnalyses.any { it.id == record.id })
        }

    @Test
    fun `profile screen shows restore google photo action when google photo differs and opens achievements`() {
        var restoredClicked = false
        var achievementsClicked = false

        composeRule.setContent {
            LarkanaBoardStudyTheme {
                StudentProfileScreen(
                    profileState = UiState.Success(
                        StudentProfile(
                            id = "u_google",
                            userId = "u_google",
                            displayName = "Sanaullah",
                            email = "sana@example.com",
                            photoUrl = ""
                        )
                    ),
                    studyTools = StudyToolsSnapshot(),
                    isSignedIn = true,
                    onAuthSuccess = {},
                    onSaveDetails = { _, _, _ -> },
                    googleAccountPhotoUrl = "https://lh3.googleusercontent.com/test_avatar",
                    onRestoreGooglePhoto = { restoredClicked = true },
                    onOpenClassSelection = {},
                    onOpenAcademicGroups = {},
                    onOpenAchievements = { achievementsClicked = true },
                    onOpenSettings = {},
                    onSignOut = {}
                )
            }
        }

        composeRule.onNodeWithTag("profile_restore_google_photo_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(restoredClicked)

        composeRule.onAllNodes(hasScrollAction())[0]
            .performScrollToNode(hasTestTag("profile_achievements_card"))
        composeRule.onNodeWithTag("profile_achievements_card")
            .assertIsDisplayed()
            .performClick()
        assertTrue(achievementsClicked)
    }
}

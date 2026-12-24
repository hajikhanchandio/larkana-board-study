package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.curriculum.ExpansionCatalog
import com.example.data.curriculum.StbbOfficialCatalog
import com.example.data.export.DocumentExportHelper
import com.example.data.firebase.GeminiModelGateway
import com.example.data.firebase.GeminiTutorRepository
import com.example.data.model.AcademicGroup
import com.example.data.model.ClassLevel
import com.example.data.model.PreferredLanguage
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.TextbookMedium
import com.example.data.model.UiState
import com.example.data.textbook.StbbPortalRepository
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.theme.LarkanaBoardStudyTheme
import com.example.ui.viewmodel.VoiceCallStatus
import com.example.ui.viewmodel.VoiceTeacherViewModel
import com.google.firebase.ai.type.Content
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QualityAuditImprovementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `stbb textbooks organize editions strictly by language and cross-reference combined islamiyat editions`() {
        // English-medium Class 9 Science books must strictly be English medium
        val eng9 = ExpansionCatalog.textbooksFor(ClassLevel.CLASS_9, TextbookMedium.ENGLISH)
        assertTrue(eng9.all { it.medium == TextbookMedium.ENGLISH })
        assertTrue(eng9.any { it.subjectName == "Physics" })
        assertTrue(eng9.any { it.subjectName == "Chemistry" })
        assertTrue(eng9.any { it.subjectName == "Biology" })
        assertTrue(eng9.any { it.subjectName == "Mathematics" })
        assertTrue(eng9.any { it.subjectName == "Islamiyat" })

        // Urdu & Sindhi Class 9 filtering must never mix mediums
        val ur9 = ExpansionCatalog.textbooksFor(ClassLevel.CLASS_9, TextbookMedium.URDU)
        assertTrue(ur9.all { it.medium == TextbookMedium.URDU })
        assertTrue(ur9.any { it.subjectName == "Islamiyat" })

        val sd9 = ExpansionCatalog.textbooksFor(ClassLevel.CLASS_9, TextbookMedium.SINDHI)
        assertTrue(sd9.all { it.medium == TextbookMedium.SINDHI })
        assertTrue(sd9.any { it.subjectName == "Islamiyat" })

        // Class 10 must cross-reference verified combined IX-X Islamiyat in all 3 languages without duplicating IDs
        val combined10 = ExpansionCatalog.combinedTextbooksFor(ClassLevel.CLASS_10)
        assertTrue(combined10.any { it.subjectName == "Islamiyat" && it.medium == TextbookMedium.ENGLISH && it.stbbBookId == 267 })
        assertTrue(combined10.any { it.subjectName == "Islamiyat" && it.medium == TextbookMedium.URDU && it.stbbBookId == 265 })
        assertTrue(combined10.any { it.subjectName == "Islamiyat" && it.medium == TextbookMedium.SINDHI && it.stbbBookId == 264 })

        // Combined counts must stay strictly distinct from the 56 catalog books
        assertEquals(56, StbbOfficialCatalog.allVerifiedBooks.size)

        // Medium counts sum cleanly to total class books
        ClassLevel.entries.forEach { cls ->
            val counts = ExpansionCatalog.textbookMediumCountsFor(cls)
            val total = ExpansionCatalog.textbooksFor(cls).size
            assertEquals(total, counts.values.sum())
        }
    }

    @Test
    fun `stbb portal repository infers medium from keywords and script without mislabeling urdu or sindhi as english`() {
        assertEquals(TextbookMedium.URDU, StbbPortalRepository.inferMedium("", "Riazi Urdu X"))
        assertEquals(TextbookMedium.URDU, StbbPortalRepository.inferMedium("", "Mutala E Pakistan"))
        assertEquals(TextbookMedium.URDU, StbbPortalRepository.inferMedium("", "Asan Sindhi IX-X"))
        assertEquals(TextbookMedium.SINDHI, StbbPortalRepository.inferMedium("", "Sindhi Lazmi XI- XII"))
        assertEquals(TextbookMedium.SINDHI, StbbPortalRepository.inferMedium("", "Mazhabi Taleemat IX - X"))
        assertEquals(TextbookMedium.SINDHI, StbbPortalRepository.inferMedium("", "سنڌي لازمي"))
        assertEquals(TextbookMedium.URDU, StbbPortalRepository.inferMedium("", "اسلامیات"))
        assertEquals(TextbookMedium.ENGLISH, StbbPortalRepository.inferMedium("", "Physics IX"))
        assertEquals(TextbookMedium.URDU, StbbPortalRepository.inferMedium("Urdu", "Biology IX"))
        assertEquals(TextbookMedium.SINDHI, StbbPortalRepository.inferMedium("Sindhi", "Chemistry X"))
    }

    @Test
    fun `document export helper builds clean pdf filenames and saves valid pdf copies`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val name = DocumentExportHelper.buildTextbookPdfFileName(
                title = "Physics IX",
                classLabel = "Class 9",
                mediumLabel = "English",
                stbbBookId = 174
            )
            assertTrue(name.endsWith(".pdf"))
            assertTrue(name.contains("physics_ix"))
            assertTrue(name.contains("174"))

            val src = File(context.filesDir, "stbb_textbooks/stbb_174.pdf").apply {
                parentFile?.mkdirs()
                writeText("%PDF-1.4\n1 0 obj\n<<>>\nendobj\n")
            }
            val saved = DocumentExportHelper.savePdfToPublicDownloads(context, src, name)
            assertTrue(saved.isSuccess)
            val outcome = saved.getOrThrow()
            assertEquals(name, outcome.displayName)
            assertTrue(outcome.savedLocationLabel.contains("Downloads"))
            src.delete()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `voice teacher viewmodel streams fallback replies, supports instant interrupt, and toggles hands-free loop`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val fakeGateway = object : GeminiModelGateway {
                override fun streamTutorChat(
                    modelName: String,
                    history: List<Content>,
                    contextualPrompt: String
                ): Flow<String> = flow {
                    emit("Ohm's law states ")
                    delay(15)
                    emit("that voltage equals current times resistance.")
                }

                override suspend fun generateMcqJson(modelName: String, prompt: String): String = "{}"
                override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = "ok"
                override suspend fun generateResultAnalysisJson(modelName: String, prompt: String): String = "{}"
            }
            val repo = GeminiTutorRepository(appContext = null, gatewayOverride = fakeGateway)
            val vm = VoiceTeacherViewModel(geminiRepo = repo, liveVoiceEngine = null)
            vm.setLanguage(PreferredLanguage.ENGLISH)
            vm.startCall()

            assertEquals("Turn-Based Voice (Streaming Fallback)", vm.uiState.value.activeModeLabel)

            vm.submitSpokenOrTypedTurn("Explain Ohm's law", ClassLevel.CLASS_10, AcademicGroup.SCIENCE_BIO)
            advanceUntilIdle()

            assertEquals(VoiceCallStatus.SPEAKING, vm.uiState.value.status)
            assertEquals(2, vm.uiState.value.turns.size)
            assertTrue(vm.uiState.value.turns.last().text.contains("Ohm's law states"))
            assertFalse(vm.uiState.value.turns.last().isStreaming)

            // Interrupting immediately returns to LISTENING and clears pending speech
            vm.interruptAiTeacher()
            assertEquals(VoiceCallStatus.LISTENING, vm.uiState.value.status)
            assertNull(vm.uiState.value.pendingSpokenReply)

            // Hands-free loop triggers auto-restart tick when ON, and stays still when OFF
            val tickBefore = vm.uiState.value.autoRestartListeningTick
            vm.onTtsFinished()
            assertEquals(tickBefore + 1, vm.uiState.value.autoRestartListeningTick)

            vm.toggleHandsFreeLoop()
            vm.onTtsFinished()
            assertEquals(tickBefore + 1, vm.uiState.value.autoRestartListeningTick)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `home dashboard displays exact app name Larkana Board Study clearly`() {
        composeRule.setContent {
            LarkanaBoardStudyTheme {
                HomeDashboardScreen(
                    profileState = UiState.Success(
                        StudentProfile(
                            id = "u1",
                            userId = "u1",
                            displayName = "Haji Khan",
                            selectedClass = ClassLevel.CLASS_12.code,
                            academicGroup = AcademicGroup.PRE_ENGINEERING.code
                        )
                    ),
                    attemptsState = UiState.Success(emptyList()),
                    studyTools = StudyToolsSnapshot(),
                    isSignedIn = true,
                    onOpenProfile = {},
                    onOpenClassSelection = {},
                    onOpenAcademicGroups = {},
                    onOpenSubjects = {},
                    onOpenSubjectNotes = { _, _ -> },
                    onOpenMcqPractice = {},
                    onOpenExamPrep = {},
                    onOpenPastPapers = {},
                    onOpenMonthlyTests = {},
                    onOpenAiTutor = {},
                    onOpenVoiceTeacher = {},
                    onOpenEnglishTeacher = {},
                    onOpenBoardResults = {},
                    onOpenResultAnalysis = {},
                    onOpenTextbookLibrary = {},
                    onOpenFreeCourses = {},
                    onOpenAchievements = {},
                    onOpenStudyProgress = {},
                    onOpenBookmarks = {},
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNodeWithTag("home_app_logo").assertIsDisplayed()
        composeRule.onNodeWithTag("home_app_title").assertIsDisplayed()
        composeRule.onNodeWithText("Larkana Board Study").assertIsDisplayed()
    }
}

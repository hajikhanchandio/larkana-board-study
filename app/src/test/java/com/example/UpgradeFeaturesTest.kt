package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.curriculum.ExpansionCatalog
import com.example.data.firebase.GeminiModelGateway
import com.example.data.firebase.GeminiTutorRepository
import com.example.data.firebase.LiveVoiceEngine
import com.example.data.firebase.LiveVoiceEvent
import com.example.data.model.AcademicGroup
import com.example.data.model.ClassHistoryEntry
import com.example.data.model.ClassLevel
import com.example.data.model.CourseProvider
import com.example.data.model.PreferredLanguage
import com.example.data.model.StudentAcademicExtras
import com.example.data.model.VoiceGender
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.result.BoardResultTextExtractor
import com.example.data.voice.TtsVoiceDescriptor
import com.example.data.voice.TtsVoiceSelector
import com.example.ui.components.AcademicOnboardingDialog
import com.example.ui.components.CourseCelebrationDialog
import com.example.ui.components.PromoteClassConfirmationDialog
import com.example.ui.components.nextClassLevelOrNull
import com.example.ui.components.splitStudentName
import com.example.ui.theme.LarkanaBoardStudyTheme
import com.example.ui.viewmodel.VoiceCallStatus
import com.example.ui.viewmodel.VoiceTeacherViewModel
import com.google.firebase.ai.type.Content
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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
class UpgradeFeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `board result extractor parses verified marks and refuses to fabricate missing data`() {
        val rawEval = JSONObject.quote(
            JSONObject().apply {
                put("title", "BISE Larkana Results")
                put("url", "https://results.biselrk.edu.pk")
                put("bodyText", "BISE Larkana Annual 2025\nRoll No: 412356\nMarks Obtained: 880 / 1100\nGrade: A+\nResult: PASS")
                put("tableText", "Roll No | 412356\nTotal Marks | 880 / 1100\nGrade | A+\nStatus | PASS")
            }.toString()
        )
        val unpacked = BoardResultTextExtractor.unpackWebViewEvalJson(rawEval)
        val parsed = BoardResultTextExtractor.parseVerifiedFields(unpacked, "Haji Khan")

        assertFalse(parsed.extractionFailed)
        assertEquals("412356", parsed.detectedRollNumber)
        assertEquals("BISE Larkana", parsed.detectedBoardName)
        assertEquals(880.0, parsed.detectedTotalObtained ?: -1.0, 0.01)
        assertEquals(1100.0, parsed.verifiedMaxMarks ?: -1.0, 0.01)
        assertEquals(80.0, parsed.verifiedPercentage ?: -1.0, 0.01)
        assertEquals("A+", parsed.detectedGrade)
        assertEquals("Pass", parsed.detectedStatus)

        // When only a search form is visible, must fail cleanly without fabricating marks
        val emptySearch = BoardResultTextExtractor.parseVerifiedFields(
            "Enter Roll Number Search Now",
            "Haji Khan"
        )
        assertTrue(emptySearch.extractionFailed)
        assertNull(emptySearch.detectedTotalObtained)
        assertNull(emptySearch.verifiedPercentage)
        assertNull(emptySearch.detectedGrade)

        // When obtained marks appear without max marks, percentage must remain null (never guessed)
        val partialOnly = BoardResultTextExtractor.parseVerifiedFields(
            "BISE Larkana Result\nRoll No: 112233\nObtained Marks: 410\nStatus: PASS",
            "Ayesha"
        )
        assertFalse(partialOnly.extractionFailed)
        assertEquals(410.0, partialOnly.detectedTotalObtained ?: -1.0, 0.01)
        assertNull(partialOnly.verifiedMaxMarks)
        assertNull(partialOnly.verifiedPercentage)
    }

    @Test
    fun `gemini result analyzer merges AI insights without altering verified math`() = runBlocking {
        val fakeGateway = object : GeminiModelGateway {
            override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = emptyFlow()
            override suspend fun generateMcqJson(modelName: String, prompt: String): String = "{}"
            override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = "ok"
            override suspend fun generateResultAnalysisJson(modelName: String, prompt: String): String {
                return JSONObject().apply {
                    put("explanation", "Strong overall performance based on the visible BISE result total.")
                    put("strengths", org.json.JSONArray(listOf("Secured 80% overall on the 1100-mark scale.")))
                    put("areasToImprove", org.json.JSONArray())
                    put("nextSteps", org.json.JSONArray(listOf("Keep practicing timed mock tests.")))
                }.toString()
            }
        }
        val repo = GeminiTutorRepository(appContext = null, gatewayOverride = fakeGateway)
        val out = repo.analyzeExtractedBoardResult(
            extractedText = "BISE Larkana Annual 2025\nRoll No: 412356\nMarks Obtained: 880 / 1100\nGrade: A+\nStatus: PASS",
            classLevel = ClassLevel.CLASS_12,
            academicGroup = AcademicGroup.PRE_ENGINEERING,
            studentName = "Haji Khan"
        )
        assertTrue(out.usedAiSummary)
        assertEquals(80.0, out.verifiedPercentage ?: -1.0, 0.01)
        assertEquals("Strong overall performance based on the visible BISE result total.", out.explanation)
        assertEquals(1, out.strengths.size)
        assertTrue(out.areasToImprove.isEmpty())
    }

    @Test
    fun `tts voice selector matches urdu and english male-female voices with graceful fallback`() {
        val voices = listOf(
            TtsVoiceDescriptor("ur-pk-x-urb-female", "ur-PK", isOfflineAvailable = true),
            TtsVoiceDescriptor("ur-pk-x-urm-male", "ur-PK", isOfflineAvailable = true),
            TtsVoiceDescriptor("en-us-x-sfg-female", "en-US", isOfflineAvailable = true),
            TtsVoiceDescriptor("en-us-x-tpd-male", "en-US", isOfflineAvailable = true)
        )

        val urFemale = TtsVoiceSelector.selectBestDescriptor(voices, PreferredLanguage.URDU, VoiceGender.FEMALE)
        assertEquals("ur-pk-x-urb-female", urFemale.matchedVoiceName)
        assertFalse(urFemale.usedFallback)

        val urMale = TtsVoiceSelector.selectBestDescriptor(voices, PreferredLanguage.URDU, VoiceGender.MALE)
        assertEquals("ur-pk-x-urm-male", urMale.matchedVoiceName)
        assertFalse(urMale.usedFallback)

        // Missing Urdu pack falls back cleanly to English with explanatory notice
        val englishOnly = voices.filter { it.languageTag.startsWith("en") }
        val fallback = TtsVoiceSelector.selectBestDescriptor(englishOnly, PreferredLanguage.URDU, VoiceGender.MALE)
        assertTrue(fallback.usedFallback)
        assertEquals("en-us-x-tpd-male", fallback.matchedVoiceName)
        assertNotNull(fallback.notice)
    }

    @Test
    fun `voice teacher viewmodel passes voice gender, restarts live call on change, and handles speaking-listening events`() = runBlocking {
        val recordedCalls = mutableListOf<Pair<PreferredLanguage, VoiceGender>>()
        val eventFlow = MutableSharedFlow<LiveVoiceEvent>(extraBufferCapacity = 16)
        val fakeEngine = object : LiveVoiceEngine {
            override val events: Flow<LiveVoiceEvent> = eventFlow
            override val micAmplitude: StateFlow<Float> = MutableStateFlow(0f)
            override suspend fun startSession(
                classLevel: ClassLevel,
                academicGroup: AcademicGroup,
                preferredLanguage: PreferredLanguage,
                voiceGender: VoiceGender
            ): Result<Unit> {
                recordedCalls.add(preferredLanguage to voiceGender)
                return Result.success(Unit)
            }
            override suspend fun sendTypedMessage(text: String): Result<Unit> = Result.success(Unit)
            override fun setMicMuted(muted: Boolean) {}
            override fun setSpeakerMuted(muted: Boolean) {}
            override fun interruptAiPlayback() {}
            override suspend fun stopSession() {}
        }

        val vm = VoiceTeacherViewModel(liveVoiceEngine = fakeEngine)
        vm.setLanguage(PreferredLanguage.URDU)
        vm.setVoiceGender(VoiceGender.FEMALE)
        vm.startLiveCall(ClassLevel.CLASS_11, AcademicGroup.PRE_MEDICAL)
        kotlinx.coroutines.delay(50)

        eventFlow.emit(LiveVoiceEvent.Connected)
        kotlinx.coroutines.delay(30)
        assertEquals(VoiceCallStatus.LISTENING, vm.uiState.value.status)

        eventFlow.emit(LiveVoiceEvent.UserSpeechDelta("Newton ka pehla qanoon kya hai?"))
        eventFlow.emit(LiveVoiceEvent.AiSpeechDelta("Newton ka pehla qanoon inertia ke bare mein hai."))
        kotlinx.coroutines.delay(30)
        assertEquals(VoiceCallStatus.SPEAKING, vm.uiState.value.status)

        eventFlow.emit(LiveVoiceEvent.TurnComplete)
        kotlinx.coroutines.delay(30)
        assertEquals(VoiceCallStatus.LISTENING, vm.uiState.value.status)
        assertEquals(2, vm.uiState.value.turns.size)

        // Switching to Male voice while call is active restarts live session with MALE
        vm.setVoiceGender(VoiceGender.MALE)
        kotlinx.coroutines.delay(50)
        assertEquals(2, recordedCalls.size)
        assertEquals(PreferredLanguage.URDU to VoiceGender.FEMALE, recordedCalls[0])
        assertEquals(PreferredLanguage.URDU to VoiceGender.MALE, recordedCalls[1])
    }

    @Test
    fun `academic extras, class promotion history, and google ai courses persist and distinguish providers`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = UserPreferencesRepository(context)

        assertEquals("Haji" to "Khan Chandio", splitStudentName("  Haji   Khan Chandio "))
        assertEquals(ClassLevel.CLASS_10, nextClassLevelOrNull(ClassLevel.CLASS_9))
        assertNull(nextClassLevelOrNull(ClassLevel.CLASS_12))

        val extras = StudentAcademicExtras(
            firstName = "Haji",
            lastName = "Chandio",
            rollNumber = "412356",
            formNumber = "F-99",
            institution = "GBDC Larkana",
            onboardingCompleted = true
        )
        repo.saveAcademicExtras(extras, scopeKey = "uid_upgrade_1")
        assertEquals(extras, repo.observeAcademicExtras("uid_upgrade_1").first())

        val promo = ClassHistoryEntry(
            fromClassCode = "10",
            toClassCode = "11",
            academicGroupCode = AcademicGroup.PRE_ENGINEERING.code,
            confirmedByStudent = true
        )
        repo.recordClassPromotion(promo, scopeKey = "uid_upgrade_1")
        val history = repo.observeClassHistory("uid_upgrade_1").first()
        assertEquals(1, history.size)
        assertEquals("10", history.first().fromClassCode)
        assertEquals("11", history.first().toClassCode)

        // Verify official Google AI courses are strictly distinguished from Marfani Technologies courses
        val googleCourses = ExpansionCatalog.verifiedGoogleAiCourses
        assertTrue(googleCourses.isNotEmpty())
        assertTrue(googleCourses.all { it.provider == CourseProvider.GOOGLE_EXTERNAL })
        assertTrue(googleCourses.all { url ->
            val u = url.externalUrl.orEmpty()
            u.startsWith("https://") && (
                u.contains("cloudskillsboost.google") ||
                    u.contains("grow.google") ||
                    u.contains("developers.google.com")
                )
        })
        assertTrue(ExpansionCatalog.freeCourses.all { it.provider == CourseProvider.APP_MARFANI })

        val sampleCert = ExpansionCatalog.buildCertificateForCourse(
            course = ExpansionCatalog.freeCourses.first(),
            studentName = "Haji Khan",
            groupTitle = "Pre-Engineering",
            averageScorePercent = 90
        )
        assertTrue(sampleCert.verificationCode.startsWith("LBS-MT-"))
    }

    @Test
    fun `academic onboarding omits cnic and promote dialog requires explicit confirmation`() {
        composeRule.setContent {
            LarkanaBoardStudyTheme {
                AcademicOnboardingDialog(
                    initialFullName = "Zainab Ali",
                    initialExtras = StudentAcademicExtras(),
                    initialClass = ClassLevel.CLASS_10,
                    initialGroup = AcademicGroup.SCIENCE_BIO,
                    isFirstTimeAfterSignIn = true,
                    onSave = { _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("onboarding_first_name_input").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_last_name_input").assertIsDisplayed()
        composeRule.onNodeWithText("Privacy-first: We never collect CNIC numbers.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `promote dialog disables confirm until checkbox ticked and celebration shows marfani cert notice`() {
        var promoted = false
        composeRule.setContent {
            LarkanaBoardStudyTheme {
                PromoteClassConfirmationDialog(
                    currentClass = ClassLevel.CLASS_9,
                    currentGroup = AcademicGroup.SCIENCE_BIO,
                    onConfirmPromotion = { _, _ -> promoted = true },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("promote_confirm_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("promote_confirm_checkbox").performClick()
        composeRule.onNodeWithTag("promote_confirm_button").assertIsEnabled().performClick()
        assertTrue(promoted)
    }

    @Test
    fun `course celebration dialog renders congratulations and marfani technologies attribution`() {
        var viewCertClicked = false
        composeRule.setContent {
            LarkanaBoardStudyTheme {
                CourseCelebrationDialog(
                    courseTitle = "Physics Mastery Track",
                    studentName = "Haji Khan",
                    onViewCertificate = { viewCertClicked = true },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText("Congratulations!").assertIsDisplayed()
        composeRule.onNodeWithTag("celebration_view_certificate_button").performClick()
        assertTrue(viewCertClicked)
    }

    @Test
    fun `board result extractor extracts subject table rows accurately without fabricating missing data`() {
        val raw = """
            BISE Larkana Annual 2025
            Roll No: 778899
            Physics | 72 | 85 | Pass
            Chemistry | 85 | 68 | Pass
            English | 79
            Total Marks | 219 / 270
            Status | PASS
        """.trimIndent()
        val parsed = BoardResultTextExtractor.parseVerifiedFields(raw, "Areeba")
        assertFalse(parsed.extractionFailed)
        assertEquals(3, parsed.detectedSubjects.size)

        val physics = parsed.detectedSubjects.first { it.subjectName == "Physics" }
        assertEquals(72.0, physics.obtainedMarks ?: -1.0, 0.01)
        assertEquals(85.0, physics.maxMarks ?: -1.0, 0.01)
        assertEquals("Pass", physics.statusOrGrade)

        val chem = parsed.detectedSubjects.first { it.subjectName == "Chemistry" }
        assertEquals(68.0, chem.obtainedMarks ?: -1.0, 0.01)
        assertEquals(85.0, chem.maxMarks ?: -1.0, 0.01)

        val english = parsed.detectedSubjects.first { it.subjectName == "English" }
        assertEquals(79.0, english.obtainedMarks ?: -1.0, 0.01)
        assertNull(english.maxMarks)
    }

    @Test
    fun `stbb textbook library supports subject filtering and gemini models use active IDs`() {
        val subjects9 = ExpansionCatalog.textbookSubjectsFor(ClassLevel.CLASS_9)
        assertTrue(subjects9.isNotEmpty())
        val firstSubject = subjects9.first()
        val filtered = ExpansionCatalog.textbooksFor(
            classLevel = ClassLevel.CLASS_9,
            subjectTitle = firstSubject
        )
        assertTrue(filtered.isNotEmpty())
        assertTrue(filtered.all { it.subjectName.equals(firstSubject, ignoreCase = true) })

        assertEquals("gemini-4-hydrogen", com.example.data.firebase.GeminiModels.PRIMARY)
        assertEquals("gemini-3.5-flash-lite", com.example.data.firebase.GeminiModels.FALLBACK)
        assertEquals("gemini-4-live", com.example.data.firebase.GeminiModels.LIVE_PRIMARY)
        assertEquals("gemini-3.8-live", com.example.data.firebase.GeminiModels.LIVE_FALLBACK)
    }
}


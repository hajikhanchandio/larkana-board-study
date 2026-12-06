package com.example

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.GeminiModelGateway
import com.example.data.firebase.GeminiModels
import com.example.data.firebase.GeminiTutorRepository
import com.example.data.firebase.RetryBackoffConfig
import com.example.ui.viewmodel.AiTutorViewModel
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.getAppCheckStatusSnapshot
import com.example.data.firebase.resetAppCheckStateForTest
import com.example.data.model.AcademicGroup
import com.example.data.model.BookmarkType
import com.example.data.model.ClassLevel
import com.example.data.model.QuizMode
import com.example.data.model.UiState
import com.example.data.preferences.UserPreferencesRepository
import com.example.ui.viewmodel.GuestViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.type.Content
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import android.net.Uri
import com.example.data.model.DifficultyLevel
import com.example.data.model.EnglishLevel
import com.example.data.model.EnglishLessonRecord
import com.example.data.model.EnglishTopicFocus
import com.example.data.model.PreferredLanguage
import com.example.data.model.SavedQuestionItem
import com.example.data.model.ThemeMode
import com.example.data.model.TutorChatMessageRecord
import com.example.data.model.TutorChatSession
import com.example.ui.viewmodel.EnglishTeacherViewModel
import com.example.ui.viewmodel.GuestTutorChatStore
import com.example.ui.viewmodel.McqPracticeViewModel
import com.example.ui.viewmodel.TutorChatStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.io.File
import java.net.SocketTimeoutException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Before
    fun setUp() {
        resetAppCheckStateForTest()
    }

    @Test
    fun `app_name matches Larkana Board Study`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Larkana Board Study", appName)
    }

    @Test
    fun `standalone apk without intent extra uses recaptcha enterprise app check`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.getString(R.string.recaptcha_site_key).isNotBlank())

        // Simulate launching the installed APK directly from device home screen (no Intent extra).
        configureAppCheck(context, Intent())

        val snapshot = getAppCheckStatusSnapshot(context)
        assertTrue(snapshot.appCheckInstalled)
        assertTrue(snapshot.recaptchaSiteKeyConfigured)
        assertTrue(snapshot.usingRecaptcha)
        assertFalse(snapshot.debugTokenReceivedInIntent)
        assertNull(snapshot.lastInitError)
    }

    @Test
    fun `firebase resources and preview intent debug token initialize cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("1:603768370689:android:faa11618577e89f501b200", context.getString(R.string.google_app_id))
        assertNotNull(PlayIntegrityAppCheckProviderFactory.getInstance())

        val testIntent = Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", "11111111-1111-1111-1111-111111111111")
        configureAppCheck(context, testIntent)

        val app = FirebaseApp.getInstance()
        assertNotNull(app)
        assertEquals("1:603768370689:android:faa11618577e89f501b200", app.options.applicationId)
        assertEquals("gen-lang-client-0145738062", app.options.projectId)

        val prefs = context.getSharedPreferences(
            "com.google.firebase.appcheck.debug.store.${app.persistenceKey}",
            Context.MODE_PRIVATE
        )
        assertEquals(
            "11111111-1111-1111-1111-111111111111",
            prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null)
        )

        val snapshot = getAppCheckStatusSnapshot(context)
        assertTrue(snapshot.appCheckInstalled)
        assertTrue(snapshot.debugTokenReceivedInIntent)
        assertTrue(snapshot.debugSecretPersistedInPrefs)
        assertFalse(snapshot.usingRecaptcha)
        assertEquals("gen-lang-client-0145738062", snapshot.firebaseProjectId)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `guest mode preferences and view model work without authentication`() {
        Dispatchers.setMain(Dispatchers.Default)
        try {
            runBlocking(Dispatchers.IO) {
                val context = ApplicationProvider.getApplicationContext<Context>()
                val prefsRepo = UserPreferencesRepository(context)

                // Verify system default theme + StudyTools persistence before launching viewModelScope jobs
                assertEquals(ThemeMode.SYSTEM, prefsRepo.themeMode.first())

                prefsRepo.setPreferredLanguage(PreferredLanguage.URDU)
                assertTrue(prefsRepo.toggleChapterCompleted("phy_9_ch2"))
                prefsRepo.recordChapterStudy("phy_9", "Physics", "phy_9_ch2", "Kinematics", "9")
                prefsRepo.recordEnglishLesson(
                    EnglishLessonRecord(
                        id = "eng_test_1",
                        topic = EnglishTopicFocus.DAILY_CONVERSATION.label,
                        level = EnglishLevel.BEGINNER.label,
                        classCode = "9",
                        turnsCompleted = 3,
                        mistakesCorrected = 1,
                        lastFeedbackSummary = "Used present tense cleanly."
                    )
                )
                prefsRepo.saveQuestion(
                    SavedQuestionItem(
                        id = "sq_1",
                        subjectId = "phy_9",
                        subjectName = "Physics",
                        classCode = "9",
                        question = "What is the SI unit of velocity?",
                        options = listOf("m/s", "m/s²", "kg·m/s", "N"),
                        correctIndex = 0,
                        explanation = "Velocity is displacement divided by time in m/s."
                    )
                )

                val tempSource = File(context.cacheDir, "sample_avatar.jpg").apply {
                    writeBytes(byteArrayOf(1, 2, 3, 4, 5))
                }
                val savedAvatar = prefsRepo.savePickedProfilePhoto(Uri.fromFile(tempSource))
                assertTrue("Avatar save failed: ${savedAvatar.exceptionOrNull()?.message}", savedAvatar.isSuccess)
                val savedPath = savedAvatar.getOrThrow()
                assertTrue(File(savedPath).exists())

                val snapshot = prefsRepo.studyToolsSnapshot.first()
                assertEquals(PreferredLanguage.URDU, snapshot.preferredLanguage)
                assertEquals(savedPath, snapshot.localPhotoPath)
                assertTrue("phy_9_ch2" in snapshot.completedChapterIds)
                assertEquals("phy_9", snapshot.recentSubjectIds.firstOrNull())
                assertEquals("Kinematics", snapshot.continueLearning?.chapterTitle)
                assertEquals(1, snapshot.englishLessons.size)
                assertEquals(1, snapshot.savedQuestions.size)

                prefsRepo.removeSavedQuestion("sq_1")
                prefsRepo.clearLocalProfilePhoto()
                val updated = prefsRepo.studyToolsSnapshot.first()
                assertTrue(updated.savedQuestions.isEmpty())
                assertNull(updated.localPhotoPath)
                assertFalse(File(savedPath).exists())

                prefsRepo.updateGuestClassAndGroup(ClassLevel.CLASS_11, AcademicGroup.PRE_ENGINEERING)
                prefsRepo.updateGuestProfileDetails("Bilawal", "Larkana", 35)
                prefsRepo.recordGuestQuizTotals(score = 8, totalQuestions = 10)

                val guestProfile = prefsRepo.guestProfile.first()
                assertEquals("Bilawal", guestProfile.displayName)
                assertEquals(ClassLevel.CLASS_11.code, guestProfile.selectedClass)
                assertEquals(AcademicGroup.PRE_ENGINEERING.code, guestProfile.academicGroup)
                assertEquals(35L, guestProfile.dailyGoalMcqs)
                assertEquals(10L, guestProfile.totalMcqsSolved)
                assertEquals(8L, guestProfile.totalCorrectMcqs)
                assertEquals(1L, guestProfile.totalTestsTaken)

                val guestVm = GuestViewModel(prefsRepo)
                guestVm.addBookmark(
                    type = BookmarkType.AI_ANSWER,
                    title = "Newton's Second Law",
                    subtitle = "Class 11 Physics",
                    content = "F = ma",
                    subjectId = "phy_11",
                    classLevel = ClassLevel.CLASS_11
                )
                guestVm.recordQuizAttempt(
                    subjectId = "phy_11",
                    subjectName = "Physics",
                    chapterTitle = "Kinematics",
                    classLevel = ClassLevel.CLASS_11,
                    mode = QuizMode.AI_GENERATED,
                    score = 9,
                    totalQuestions = 10,
                    durationSeconds = 120
                )

                val bmState = guestVm.bookmarksState.first { it is UiState.Success && it.data.isNotEmpty() }
                assertTrue((bmState as UiState.Success).data.any { it.title == "Newton's Second Law" })

                val attemptsState = guestVm.attemptsState.first { it is UiState.Success && it.data.isNotEmpty() }
                assertEquals(1, (attemptsState as UiState.Success).data.size)

                // Verify original AI Tutor mascot drawable resource exists and GuestTutorChatStore persists chats + attachmentUri + clearAllChats
                assertTrue(R.drawable.img_ai_tutor_avatar != 0)
                val guestChatStore = GuestTutorChatStore(prefsRepo)
                val savedSession = guestChatStore.saveChat(
                    TutorChatSession(
                        id = "guest_chat_1",
                        title = "Quadratic Equations",
                        subjectId = "math_10",
                        subjectName = "Mathematics",
                        preferredLanguage = PreferredLanguage.ENGLISH.code,
                        preview = "x = (-b ± √(b² - 4ac)) / 2a",
                        messageCount = 2,
                        messages = listOf(
                            TutorChatMessageRecord(
                                id = "u1",
                                role = "user",
                                text = "Show quadratic formula",
                                timestampMs = 1000L,
                                attachmentUri = "/tmp/sample_eq.jpg"
                            ),
                            TutorChatMessageRecord(id = "a1", role = "assistant", text = "x = (-b ± √(b² - 4ac)) / 2a", timestampMs = 2000L)
                        )
                    )
                ).getOrThrow()
                assertEquals("Quadratic Equations", savedSession.title)
                val stored = guestChatStore.observeChats().first()
                assertEquals(1, stored.size)
                assertEquals("/tmp/sample_eq.jpg", stored.first().messages.first().attachmentUri)
                guestChatStore.renameChat("guest_chat_1", "Class 10 Quadratic Formula").getOrThrow()
                assertEquals("Class 10 Quadratic Formula", guestChatStore.observeChats().first().first().title)
                guestChatStore.deleteChat("guest_chat_1").getOrThrow()
                assertTrue(guestChatStore.observeChats().first().isEmpty())

                guestChatStore.saveChat(savedSession.copy(id = "guest_chat_2")).getOrThrow()
                assertEquals(1, guestChatStore.observeChats().first().size)
                guestChatStore.clearAllChats().getOrThrow()
                assertTrue(guestChatStore.observeChats().first().isEmpty())

                val repo = GeminiTutorRepository(context)
                assertNotNull(repo)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `mcq generator falls back to flash lite on primary timeout and parses stbb mcqs`() = runBlocking {
        val mcqModels = mutableListOf<String>()
        val fakeGateway = object : GeminiModelGateway {
            override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {}
            override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
            override suspend fun generateMcqJson(modelName: String, prompt: String): String {
                mcqModels.add(modelName)
                if (modelName == GeminiModels.PRIMARY) {
                    throw SocketTimeoutException("Read timed out")
                }
                return """
                    {
                      "questions": [
                        {
                          "question": "SI unit of electric current is:",
                          "options": ["Volt", "Ampere", "Ohm", "Watt"],
                          "correctIndex": 1,
                          "explanation": "Ampere is the SI unit of current."
                        },
                        {
                          "question": "Ohm's Law formula is:",
                          "options": ["V = IR", "P = VI", "F = ma", "E = mc2"],
                          "correctIndex": 0,
                          "explanation": "V = IR relates voltage, current, and resistance."
                        },
                        {
                          "question": "SI unit of resistance is:",
                          "options": ["Ohm", "Ampere", "Coulomb", "Joule"],
                          "correctIndex": 0,
                          "explanation": "Resistance is measured in Ohms."
                        },
                        {
                          "question": "SI unit of potential difference is:",
                          "options": ["Volt", "Watt", "Tesla", "Hertz"],
                          "correctIndex": 0,
                          "explanation": "Potential difference is measured in Volts."
                        },
                        {
                          "question": "1 Volt equals:",
                          "options": ["1 J/C", "1 C/s", "1 N/m", "1 W/A"],
                          "correctIndex": 0,
                          "explanation": "1 Volt is 1 Joule per Coulomb."
                        }
                      ]
                    }
                """.trimIndent()
            }
        }

        val repo = GeminiTutorRepository(
            appContext = null,
            retryConfig = RetryBackoffConfig(primaryMaxAttempts = 1, fallbackMaxAttempts = 2, initialDelayMs = 1L, maxDelayMs = 2L),
            gatewayOverride = fakeGateway
        )

        val mcqs = repo.generateDynamicMcqs(
            classLevel = ClassLevel.CLASS_10,
            academicGroup = AcademicGroup.SCIENCE_BIO,
            subjectId = "phy_10",
            subjectName = "Physics",
            chapterId = "phy_10_ch4",
            chapterTitle = "Current Electricity",
            count = 5
        )
        assertTrue("MCQs failed: ${mcqs.exceptionOrNull()?.message}", mcqs.isSuccess)
        assertEquals(5, mcqs.getOrNull()?.size)
        assertEquals(listOf(GeminiModels.PRIMARY, GeminiModels.FALLBACK), mcqModels)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `mcq practice appends non duplicate batch with difficulty`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            var callNumber = 0
            val capturedPrompts = mutableListOf<String>()
            val fakeGateway = object : GeminiModelGateway {
                override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {}
                override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
                override suspend fun generateMcqJson(modelName: String, prompt: String): String {
                    callNumber++
                    capturedPrompts.add(prompt)
                    return if (callNumber == 1) {
                        """
                        {
                          "questions": [
                            {"question": "What is SI unit of Force?", "options": ["Newton", "Joule", "Watt", "Pascal"], "correctIndex": 0, "explanation": "Force is measured in Newtons."},
                            {"question": "Momentum equals:", "options": ["mv", "ma", "mgh", "v/t"], "correctIndex": 0, "explanation": "P = mv."},
                            {"question": "Rate of change of momentum is:", "options": ["Force", "Energy", "Work", "Power"], "correctIndex": 0, "explanation": "F = dP/dt."},
                            {"question": "Action and reaction act on:", "options": ["Different bodies", "Same body", "Zero mass", "None"], "correctIndex": 0, "explanation": "Newton's 3rd Law."},
                            {"question": "Inertia depends directly on:", "options": ["Mass", "Color", "Volume", "Shape"], "correctIndex": 0, "explanation": "More mass means greater inertia."}
                          ]
                        }
                        """.trimIndent()
                    } else {
                        """
                        {
                          "questions": [
                            {"question": "What is SI unit of Force?", "options": ["Newton", "Joule", "Watt", "Pascal"], "correctIndex": 0, "explanation": "Duplicate should be filtered."},
                            {"question": "SI unit of torque is:", "options": ["N·m", "N/m", "kg·m", "J/s"], "correctIndex": 0, "explanation": "Torque = F × d in N·m."},
                            {"question": "Value of g on Earth surface is:", "options": ["9.8 m/s²", "6.67 m/s²", "1.6 m/s²", "12 m/s²"], "correctIndex": 0, "explanation": "Standard g = 9.8 m/s²."},
                            {"question": "Unit of Impulse is:", "options": ["N·s", "N·m", "Watt", "Volt"], "correctIndex": 0, "explanation": "Impulse = F·t in N·s."},
                            {"question": "Centripetal acceleration equals:", "options": ["v²/r", "vr", "v/r²", "r/v²"], "correctIndex": 0, "explanation": "ac = v²/r."},
                            {"question": "Kinetic energy of 2 kg mass at 3 m/s is:", "options": ["9 J", "6 J", "12 J", "18 J"], "correctIndex": 0, "explanation": "KE = 0.5 × 2 × 9 = 9 J."}
                          ]
                        }
                        """.trimIndent()
                    }
                }
            }

            val repo = GeminiTutorRepository(
                appContext = null,
                retryConfig = RetryBackoffConfig(primaryMaxAttempts = 1, fallbackMaxAttempts = 1, initialDelayMs = 1L, maxDelayMs = 2L),
                gatewayOverride = fakeGateway
            )
            val vm = McqPracticeViewModel(repo)
            vm.generateAiQuiz(
                classLevel = ClassLevel.CLASS_9,
                academicGroup = AcademicGroup.SCIENCE_BIO,
                subjectId = "phy_9",
                subjectName = "Physics",
                chapterId = "phy_9_ch3",
                chapterTitle = "Dynamics",
                count = 5,
                difficulty = DifficultyLevel.HARD
            )
            runCurrent()
            assertEquals(5, vm.state.value.questions.size)
            assertEquals(DifficultyLevel.HARD, vm.state.value.difficulty)

            vm.appendAiBatch(additionalCount = 5, difficultyOverride = DifficultyLevel.HARD)
            runCurrent()
            val merged = vm.state.value.questions
            assertEquals(10, merged.size)
            assertEquals(10, merged.map { it.question }.distinct().size)
            assertTrue(capturedPrompts.last().contains("What is SI unit of Force?"))
            assertTrue(capturedPrompts.last().contains("Hard"))
            vm.finishQuiz {}
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `english teacher view model evaluates grammar turn and asks one follow up question`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val fakeGateway = object : GeminiModelGateway {
                override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {}
                override suspend fun generateMcqJson(modelName: String, prompt: String): String = "{}"
                override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
                override suspend fun generateEnglishTeacherJson(modelName: String, prompt: String): String = """
                    {
                      "encouragement": "Good effort!",
                      "hasMistakes": true,
                      "correctedSentence": "I go to school every morning.",
                      "explanation": "Use the simple present verb 'go' for daily habits instead of 'goes' after 'I'.",
                      "examples": ["I study English every evening.", "We go to library on Fridays."],
                      "nextQuestion": "Which subject did you revise yesterday evening?",
                      "nextDifficultyHint": "Past simple practice"
                    }
                """.trimIndent()
            }

            val repo = GeminiTutorRepository(
                appContext = null,
                retryConfig = RetryBackoffConfig(primaryMaxAttempts = 1, fallbackMaxAttempts = 1, initialDelayMs = 1L, maxDelayMs = 2L),
                gatewayOverride = fakeGateway
            )

            val engVm = EnglishTeacherViewModel(repo, null)
            engVm.configureSetup(
                classLevel = ClassLevel.CLASS_10,
                level = EnglishLevel.INTERMEDIATE,
                topic = EnglishTopicFocus.GRAMMAR
            )
            engVm.startLesson()
            engVm.submitStudentResponse("I goes to school every morning")
            advanceUntilIdle()
            assertEquals(1, engVm.uiState.value.turnsCompleted)
            assertEquals(1, engVm.uiState.value.mistakesCorrected)
            assertEquals("I go to school every morning.", engVm.uiState.value.turns.first().correctedSentence)
            assertEquals("Which subject did you revise yesterday evening?", engVm.uiState.value.activeQuestion)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `tutor image attachment persists and regenerates cleanly in guest mode`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val sessionsFlow = MutableStateFlow<List<TutorChatSession>>(emptyList())
            val inMemoryStore = object : TutorChatStore {
                override fun observeChats(): Flow<List<TutorChatSession>> = sessionsFlow
                override suspend fun saveChat(session: TutorChatSession): Result<TutorChatSession> {
                    sessionsFlow.value = listOf(session) + sessionsFlow.value.filterNot { it.id == session.id }
                    return Result.success(session)
                }
                override suspend fun renameChat(chatId: String, newTitle: String): Result<Unit> {
                    sessionsFlow.value = sessionsFlow.value.map { if (it.id == chatId) it.copy(title = newTitle) else it }
                    return Result.success(Unit)
                }
                override suspend fun deleteChat(chatId: String): Result<Unit> {
                    sessionsFlow.value = sessionsFlow.value.filterNot { it.id == chatId }
                    return Result.success(Unit)
                }
                override suspend fun clearAllChats(): Result<Unit> {
                    sessionsFlow.value = emptyList()
                    return Result.success(Unit)
                }
            }
            val receivedBitmaps = mutableListOf<Bitmap?>()
            var version = 0

            val fakeGateway = object : GeminiModelGateway {
                override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> =
                    streamTutorChat(modelName, history, contextualPrompt, null)

                override fun streamTutorChat(
                    modelName: String,
                    history: List<Content>,
                    contextualPrompt: String,
                    attachedBitmap: Bitmap?
                ): Flow<String> = flow {
                    version++
                    receivedBitmaps.add(attachedBitmap)
                    emit("## Circuit Explanation v$version\nTotal resistance R = R₁ + R₂.")
                }

                override suspend fun generateMcqJson(modelName: String, prompt: String): String = "{}"
                override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
            }

            val repo = GeminiTutorRepository(appContext = null, gatewayOverride = fakeGateway)
            val vm = AiTutorViewModel(repo, inMemoryStore)

            val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
            val tempImg = File(context.filesDir, "test_circuit.jpg").apply {
                outputStream().use { fos -> bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos) }
            }

            vm.sendMessage(
                prompt = "Explain this circuit diagram",
                classLevel = ClassLevel.CLASS_10,
                academicGroup = AcademicGroup.SCIENCE_BIO,
                attachedBitmap = bitmap,
                attachmentUri = tempImg.absolutePath
            )
            advanceUntilIdle()

            assertEquals(1, receivedBitmaps.size)
            assertTrue(receivedBitmaps[0] != null)
            assertEquals(tempImg.absolutePath, vm.uiState.value.messages.first().attachmentUri)
            // Auto-saved into chatStore
            assertEquals(1, vm.uiState.value.savedChats.size)
            val savedChat = vm.uiState.value.savedChats.first()
            assertEquals(tempImg.absolutePath, savedChat.messages.first().attachmentUri)

            // Regenerate preserves attached bitmap without duplicating user message
            val assistantId = vm.uiState.value.messages.last().id
            vm.regenerateReply(assistantId, ClassLevel.CLASS_10, AcademicGroup.SCIENCE_BIO)
            advanceUntilIdle()
            assertEquals(2, receivedBitmaps.size)
            assertTrue(receivedBitmaps[1] != null)
            assertEquals(1, vm.uiState.value.messages.count { it.isUser })
            assertTrue(vm.uiState.value.messages.last().text.contains("v2"))

            // Clear all history deletes saved chats
            vm.clearAllHistory()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.savedChats.isEmpty())
            assertTrue(inMemoryStore.observeChats().first().isEmpty())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `all five bottom navigation colourful artworks resolve cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val navDrawables = listOf(
            R.drawable.ic_larkana_emblem,
            R.drawable.ic_nav_subjects_color,
            R.drawable.ic_nav_practice_color,
            R.drawable.img_ai_tutor_avatar,
            R.drawable.ic_nav_profile_color
        )
        navDrawables.forEach { resId ->
            assertNotNull("Missing bottom nav drawable $resId", androidx.core.content.ContextCompat.getDrawable(context, resId))
        }
    }

    @Test
    fun `recognition photos, launcher icons, and results portal config resolve cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val drawables = listOf(
            R.drawable.img_student_creator,
            R.drawable.img_college_principal,
            R.mipmap.ic_launcher,
            R.mipmap.ic_launcher_round
        )
        drawables.forEach { resId ->
            assertNotNull("Missing required drawable/mipmap $resId", androidx.core.content.ContextCompat.getDrawable(context, resId))
        }
        assertNotNull(context.resources.getXml(R.xml.network_security_config))
        assertEquals("https://results.biselrk.edu.pk", com.example.ui.screens.BiseResultsPortal.OFFICIAL_RESULTS_URL)
        assertEquals("https://www.biselrk.edu.pk", com.example.ui.screens.BiseResultsPortal.OFFICIAL_SITE_URL)
        assertTrue(com.example.ui.screens.BiseResultsPortal.DISCLAIMER_TEXT.contains("Officially Approved by BISE Larkana"))
    }
}

package com.example

import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.CurriculumMcqsAndTests
import com.example.data.curriculum.CurriculumPastPapers
import com.example.data.firebase.AiConnectionStatus
import com.example.data.firebase.AppCheckAttestationException
import com.example.data.firebase.GeminiModelGateway
import com.example.data.firebase.GeminiModels
import com.example.data.firebase.GeminiTutorRepository
import com.example.data.firebase.RetryBackoffConfig
import com.example.data.firebase.TutorChatMessage
import com.example.data.firebase.buildConversationHistory
import com.example.data.firebase.classifyAiThrowable
import com.example.data.firebase.sanitizeSensitiveDetails
import com.example.data.model.AcademicGroup
import com.example.data.model.ClassLevel
import com.example.data.model.PreferredLanguage
import com.example.ui.screens.TutorMarkdownBlock
import com.example.ui.screens.formatMathText
import com.example.ui.screens.parseTutorMarkdownBlocks
import com.example.ui.screens.stripMarkdownForSpeech
import com.example.ui.viewmodel.AiTutorViewModel
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.PermissionMissingException
import com.google.firebase.ai.type.TextPart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ExampleUnitTest {

    @Test
    fun curriculumCoversAllFourBoardClasses() {
        ClassLevel.entries.forEach { level ->
            val groups = AcademicGroup.availableFor(level)
            assertTrue("Expected groups for ${level.title}", groups.isNotEmpty())
            groups.forEach { group ->
                val subjects = CurriculumCatalog.subjectsFor(level, group)
                assertTrue("Expected subjects for ${level.title} ${group.title}", subjects.isNotEmpty())
                subjects.forEach { subject ->
                    assertTrue("Expected chapters for ${subject.name} (${level.title})", subject.chapters.isNotEmpty())
                }
            }
        }
    }

    @Test
    fun mcqsAndPastPapersExistForEveryClass() {
        ClassLevel.entries.forEach { level ->
            val mcqs = CurriculumMcqsAndTests.mcqsFor(level)
            assertTrue("Expected MCQs for ${level.title}", mcqs.isNotEmpty())
            val papers = CurriculumPastPapers.papersFor(level)
            assertTrue("Expected past papers for ${level.title}", papers.isNotEmpty())
        }
        assertEquals(AcademicGroup.PRE_MEDICAL, AcademicGroup.fromCode("SCIENCE_BIO", ClassLevel.CLASS_11))
    }

    @Test
    fun class12GeneralArtsIncludesCivicsAndEconomics() {
        val subjects = CurriculumCatalog.subjectsFor(ClassLevel.CLASS_12, AcademicGroup.GENERAL_ARTS)
        assertTrue(subjects.any { it.id == "arts_12" && it.name == "Civics & Economics" })
    }

    @Test
    fun classifyAiThrowableHandlesFirebaseAiLogicErrorsCorrectly() {
        val err503 = IllegalStateException("503 UNAVAILABLE: This model is currently experiencing high demand. Please try again later.")
        val res503 = classifyAiThrowable(err503, isDebugBuild = false)
        assertEquals(AiConnectionStatus.HTTP_503_HIGH_DEMAND, res503.status)
        assertTrue(res503.isRetryable503)
        assertTrue(res503.shouldFallbackModel)
        assertTrue(res503.isTransientRetryable)

        val err429 = IllegalStateException("429 RESOURCE_EXHAUSTED: Resource has been exhausted.")
        val res429 = classifyAiThrowable(err429, isDebugBuild = false)
        assertEquals(AiConnectionStatus.HTTP_429_QUOTA, res429.status)
        assertFalse(res429.isRetryable503)
        assertTrue(res429.shouldFallbackModel)
        assertFalse(res429.isTransientRetryable)

        val err403 = PermissionMissingException("HTTP 403 PERMISSION_DENIED: Firebase App Check token is invalid.", null)
        val res403 = classifyAiThrowable(err403, isDebugBuild = false)
        assertEquals(AiConnectionStatus.HTTP_401_403_AUTH_APPCHECK, res403.status)
        assertFalse(res403.isRetryable503)
        assertFalse(res403.shouldFallbackModel)
        assertFalse(res403.isTransientRetryable)

        val clientAppCheckRes = classifyAiThrowable(AppCheckAttestationException("Play Integrity failed"), isDebugBuild = false)
        assertEquals(AiConnectionStatus.HTTP_401_403_AUTH_APPCHECK, clientAppCheckRes.status)
        assertFalse(clientAppCheckRes.shouldFallbackModel)

        val err400 = IllegalStateException("400 INVALID_ARGUMENT: Invalid request payload.")
        val res400 = classifyAiThrowable(err400, isDebugBuild = false)
        assertEquals(AiConnectionStatus.HTTP_400_BAD_REQUEST, res400.status)
        assertFalse(res400.shouldFallbackModel)

        val errTimeout = SocketTimeoutException("Read timed out")
        val resTimeout = classifyAiThrowable(errTimeout, isDebugBuild = false)
        assertEquals(AiConnectionStatus.TIMEOUT, resTimeout.status)
        assertFalse(resTimeout.isRetryable503)
        assertTrue(resTimeout.shouldFallbackModel)
        assertTrue(resTimeout.isTransientRetryable)

        val errNet = UnknownHostException("Unable to resolve host firebasevertexai.googleapis.com")
        val resNet = classifyAiThrowable(errNet, isDebugBuild = false)
        assertEquals(AiConnectionStatus.NETWORK_ERROR, resNet.status)
        assertFalse(resNet.isRetryable503)
        assertFalse(resNet.shouldFallbackModel)
        assertTrue(resNet.isTransientRetryable)
    }

    @Test
    fun sanitizeSensitiveDetailsRedactsKeysUrlsAndTokens() {
        val fakeSample = "GET https://firebasevertexai.googleapis.com/v1beta?key=AIzaSyDemoFakeKeyValue1234567890123 and Bearer ya29.abcXYZ_123 X-Firebase-AppCheck: eyJhbGciOi"
        val sanitized = sanitizeSensitiveDetails(fakeSample)
        assertFalse(sanitized.contains("AIzaSy"))
        assertFalse(sanitized.contains("ya29."))
        assertFalse(sanitized.contains("eyJhbGciOi"))
        assertTrue(sanitized.contains("[REDACTED_API_KEY]"))
        assertTrue(sanitized.contains("[REDACTED_TOKEN]"))
        assertTrue(sanitized.contains("[REDACTED_APPCHECK_TOKEN]"))
    }

    @Test
    fun buildConversationHistoryNormalizesAlternatingUserAndModelRoles() {
        val history = listOf(
            TutorChatMessage(isUser = false, text = "Assalam-o-Alaikum! Welcome!"),
            TutorChatMessage(isUser = true, text = "Define Ohm's Law"),
            TutorChatMessage(isUser = false, text = "V = I * R"),
            TutorChatMessage(isUser = false, text = "Where R is resistance."),
            TutorChatMessage(isUser = true, text = "Give an example")
        )
        val contents = buildConversationHistory(history)
        assertEquals(2, contents.size)
        assertEquals("user", contents[0].role)
        assertEquals("model", contents[1].role)
        val firstText = contents[0].parts.filterIsInstance<TextPart>().joinToString("") { it.text }
        val secondText = contents[1].parts.filterIsInstance<TextPart>().joinToString("") { it.text }
        assertEquals("Define Ohm's Law", firstText)
        assertTrue(secondText.contains("V = I * R"))
        assertTrue(secondText.contains("Where R is resistance."))
    }

    @Test
    fun diagnosticRetries503AndFallsBackToFlashLite() = runTest {
        val calledModels = mutableListOf<String>()
        val fakeGateway = object : GeminiModelGateway {
            override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {}
            override suspend fun generateMcqJson(modelName: String, prompt: String): String = ""
            override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String {
                calledModels.add(modelName)
                if (modelName == GeminiModels.PRIMARY) {
                    throw IllegalStateException("503 UNAVAILABLE: This model is currently experiencing high demand.")
                }
                return "Hello! Connected via $modelName"
            }
        }

        val repo = GeminiTutorRepository(
            appContext = null,
            retryConfig = RetryBackoffConfig(primaryMaxAttempts = 3, fallbackMaxAttempts = 2, initialDelayMs = 1L, maxDelayMs = 2L),
            gatewayOverride = fakeGateway
        )

        val report = repo.runDiagnosticTest(modelName = GeminiModels.PRIMARY, allowFallback = true, prompt = "Hello")
        assertEquals(AiConnectionStatus.CONNECTED, report.connectionStatus)
        assertTrue(report.usedFallbackModel)
        assertEquals(GeminiModels.FALLBACK, report.fallbackModelName)
        assertEquals(listOf(GeminiModels.PRIMARY, GeminiModels.PRIMARY, GeminiModels.PRIMARY, GeminiModels.FALLBACK), calledModels)
        assertEquals("Hello! Connected via ${GeminiModels.FALLBACK}", report.responsePreview)
    }

    @Test
    fun tutorStreamDoesNotRetryAppCheck403Errors() = runTest {
        var calls = 0
        val fakeGateway = object : GeminiModelGateway {
            override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {
                calls++
                throw PermissionMissingException("HTTP 403 PERMISSION_DENIED: Firebase App Check token is invalid.", null)
            }
            override suspend fun generateMcqJson(modelName: String, prompt: String): String = ""
            override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
        }

        val repo = GeminiTutorRepository(
            appContext = null,
            retryConfig = RetryBackoffConfig(primaryMaxAttempts = 3, fallbackMaxAttempts = 2, initialDelayMs = 1L, maxDelayMs = 2L),
            gatewayOverride = fakeGateway
        )

        val thrown = runCatching {
            repo.streamTutorReply(emptyList(), "Explain Ohm's Law", ClassLevel.CLASS_10, AcademicGroup.SCIENCE_BIO).toList()
        }.exceptionOrNull()

        assertTrue(thrown is IllegalStateException)
        assertEquals(1, calls)
        assertEquals(AiConnectionStatus.HTTP_401_403_AUTH_APPCHECK, repo.lastDiagnostic.value?.connectionStatus)
    }

    @Test
    fun longStreamingResponseOver60SecondsSucceedsWithoutTimeout() = runTest {
        val fakeGateway = object : GeminiModelGateway {
            override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {
                delay(10_000L)
                emit("## Concept Overview\nOhm's Law states V = I * R. ")
                delay(35_000L)
                emit("\n\n## Step-by-Step Explanation\n1. Measure voltage across resistor. ")
                delay(35_000L)
                emit("\n\n## BISE Larkana Exam Tips\nAlways write SI units (Volt, Ampere, Ohm).")
            }
            override suspend fun generateMcqJson(modelName: String, prompt: String): String = ""
            override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
        }

        val repo = GeminiTutorRepository(
            appContext = null,
            retryConfig = RetryBackoffConfig(primaryMaxAttempts = 2, fallbackMaxAttempts = 2, initialDelayMs = 1L, maxDelayMs = 2L),
            gatewayOverride = fakeGateway
        )

        val emissions = repo.streamTutorReply(
            priorHistory = emptyList(),
            userPrompt = "Derive Ohm's Law in full detail with numericals and exam tips",
            classLevel = ClassLevel.CLASS_10,
            academicGroup = AcademicGroup.SCIENCE_BIO
        ).toList()

        assertEquals(3, emissions.size)
        val fullText = emissions.last()
        assertTrue(fullText.contains("## Concept Overview"))
        assertTrue(fullText.contains("## Step-by-Step Explanation"))
        assertTrue(fullText.contains("## BISE Larkana Exam Tips"))
        assertEquals(AiConnectionStatus.CONNECTED, repo.lastDiagnostic.value?.connectionStatus)
    }

    @Test
    fun stalledPrimaryFirstChunkOver35SecondsFallsBackToFlashLite() = runTest {
        val calledModels = mutableListOf<String>()
        val fakeGateway = object : GeminiModelGateway {
            override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {
                calledModels.add(modelName)
                if (modelName == GeminiModels.PRIMARY) {
                    delay(50_000L)
                }
                emit("## Concept Overview\nFallback answer for BISE Larkana Physics.")
            }
            override suspend fun generateMcqJson(modelName: String, prompt: String): String = ""
            override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
        }

        val repo = GeminiTutorRepository(
            appContext = null,
            retryConfig = RetryBackoffConfig(primaryMaxAttempts = 2, fallbackMaxAttempts = 2, initialDelayMs = 1L, maxDelayMs = 2L),
            gatewayOverride = fakeGateway
        )

        val emissions = repo.streamTutorReply(
            priorHistory = emptyList(),
            userPrompt = "Explain Faraday's Laws of Electromagnetic Induction",
            classLevel = ClassLevel.CLASS_12,
            academicGroup = AcademicGroup.PRE_ENGINEERING
        ).toList()

        assertEquals(listOf(GeminiModels.PRIMARY, GeminiModels.FALLBACK), calledModels)
        assertTrue(emissions.last().contains("Fallback answer"))
        assertEquals(GeminiModels.FALLBACK, repo.activeModelName.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun transientNetworkErrorRetriesAndMidStreamRetryDoesNotDuplicateUserMessage() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            var calls = 0
            val fakeGateway = object : GeminiModelGateway {
                override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {
                    calls++
                    when (calls) {
                        // First send: temporary network drop on attempt 1 -> auto-retries attempt 2 -> emits partial chunk then drops!
                        1 -> throw UnknownHostException("Temporary DNS failure")
                        2 -> {
                            emit("Partial start...")
                            throw SocketTimeoutException("Mid-stream connection drop")
                        }
                        // User taps Retry -> emits complete answer cleanly
                        else -> emit("## Concept Overview\nNewton's Second Law states F = ma.")
                    }
                }
                override suspend fun generateMcqJson(modelName: String, prompt: String): String = ""
                override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
            }

            val repo = GeminiTutorRepository(
                appContext = null,
                retryConfig = RetryBackoffConfig(primaryMaxAttempts = 2, fallbackMaxAttempts = 2, initialDelayMs = 1L, maxDelayMs = 2L),
                gatewayOverride = fakeGateway
            )
            val vm = AiTutorViewModel(repo)

            vm.sendMessage("Explain Newton's Second Law", ClassLevel.CLASS_9, AcademicGroup.SCIENCE_BIO)
            advanceUntilIdle()

            val failedState = vm.uiState.value
            assertFalse(failedState.isStreaming)
            assertEquals("Explain Newton's Second Law", failedState.failedPrompt)
            assertEquals(1, failedState.messages.count { it.isUser })
            assertEquals(2, failedState.messages.size) // User + Partial AI

            vm.retryLastMessage(ClassLevel.CLASS_9, AcademicGroup.SCIENCE_BIO)
            advanceUntilIdle()

            val successState = vm.uiState.value
            assertFalse(successState.isStreaming)
            assertNull(successState.failedPrompt)
            assertNull(successState.errorMessage)
            assertEquals(1, successState.messages.count { it.isUser })
            assertEquals(2, successState.messages.size) // User + Completed AI
            assertTrue(successState.messages.last().text.contains("F = ma"))
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun timeoutOnPrimaryFallsBackToFlashLiteAndActivatesCooldown() = runTest {
        val diagnosticModels = mutableListOf<String>()
        val tutorModels = mutableListOf<String>()
        val mcqModels = mutableListOf<String>()

        val fakeGateway = object : GeminiModelGateway {
            override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {
                tutorModels.add(modelName)
                if (modelName == GeminiModels.PRIMARY) {
                    throw SocketTimeoutException("Read timed out")
                }
                emit("## Concept Overview\nV = I * R")
            }

            override suspend fun generateMcqJson(modelName: String, prompt: String): String {
                mcqModels.add(modelName)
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

            override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String {
                diagnosticModels.add(modelName)
                if (modelName == GeminiModels.PRIMARY) {
                    throw SocketTimeoutException("Read timed out")
                }
                return "Hello from $modelName"
            }
        }

        val repo = GeminiTutorRepository(
            appContext = null,
            retryConfig = RetryBackoffConfig(primaryMaxAttempts = 2, fallbackMaxAttempts = 2, initialDelayMs = 1L, maxDelayMs = 2L),
            gatewayOverride = fakeGateway
        )

        val diag = repo.runDiagnosticTest(GeminiModels.PRIMARY, allowFallback = true, prompt = "Hello")
        assertEquals(AiConnectionStatus.CONNECTED, diag.connectionStatus)
        assertTrue(diag.usedFallbackModel)
        assertEquals(GeminiModels.FALLBACK, diag.activeModelAfterRun)
        assertEquals(listOf(GeminiModels.PRIMARY, GeminiModels.PRIMARY, GeminiModels.FALLBACK), diagnosticModels)

        val chunks = repo.streamTutorReply(emptyList(), "Explain Ohm's Law", ClassLevel.CLASS_10, AcademicGroup.SCIENCE_BIO).toList()
        assertTrue(chunks.last().contains("V = I * R"))
        assertEquals(listOf(GeminiModels.FALLBACK), tutorModels)
    }

    @Test
    fun sseFramingErrorFallsBackToUnaryChatCleanly() = runTest {
        var streamCalls = 0
        var unaryCalls = 0
        val fakeGateway = object : GeminiModelGateway {
            override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {
                streamCalls++
                throw IllegalStateException("Expected end of the object '}', but had 'EOF' instead at path: \$\nJSON input: {")
            }

            override suspend fun runTutorChatUnary(modelName: String, history: List<Content>, contextualPrompt: String): String {
                unaryCalls++
                return "## Concept Overview\nRecovered via unary chat fallback on $modelName."
            }

            override suspend fun generateMcqJson(modelName: String, prompt: String): String = ""
            override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
        }

        val repo = GeminiTutorRepository(
            appContext = null,
            retryConfig = RetryBackoffConfig(primaryMaxAttempts = 2, fallbackMaxAttempts = 2, initialDelayMs = 1L, maxDelayMs = 2L),
            gatewayOverride = fakeGateway
        )

        val chunks = repo.streamTutorReply(emptyList(), "Derive Ohm's Law", ClassLevel.CLASS_10, AcademicGroup.SCIENCE_BIO).toList()
        assertEquals(2, streamCalls)
        assertEquals(1, unaryCalls)
        assertTrue(chunks.last().contains("Recovered via unary chat fallback"))
        assertEquals(AiConnectionStatus.CONNECTED, repo.lastDiagnostic.value?.connectionStatus)
    }

    @Test
    fun expandedSyllabusAndTopicRecommendationsCoverClasses9To12() {
        val phy9 = CurriculumCatalog.findSubject("phy_9")!!
        val chem11 = CurriculumCatalog.findSubject("chem_11")!!
        val math12 = CurriculumCatalog.findSubject("math_12")!!
        assertTrue(phy9.chapters.size >= 6)
        assertTrue(chem11.chapters.size >= 4)
        assertTrue(math12.chapters.size >= 4)

        val recs = CurriculumCatalog.recommendedTopics(
            classLevel = ClassLevel.CLASS_9,
            group = AcademicGroup.SCIENCE_BIO,
            completedChapterIds = setOf("phy_9_ch1"),
            recentSubjectIds = listOf("phy_9"),
            limit = 5
        )
        assertTrue(recs.isNotEmpty())
        assertFalse(recs.any { it.chapterId == "phy_9_ch1" })

        val nextTopic = CurriculumCatalog.nextTopicSuggestion(
            subjectId = "phy_9",
            currentChapterTitle = phy9.chapters.first().title,
            classLevel = ClassLevel.CLASS_9,
            group = AcademicGroup.SCIENCE_BIO,
            completedChapterIds = setOf(phy9.chapters.first().id)
        )
        assertTrue(nextTopic != null && nextTopic.chapterId != phy9.chapters.first().id)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun voiceTeacherViewModelProcessesSpokenAndTypedTurnsCleanly() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val fakeGateway = object : GeminiModelGateway {
                override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {}
                override suspend fun generateMcqJson(modelName: String, prompt: String): String = "{}"
                override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
                override suspend fun runVoiceTeacherPrompt(modelName: String, prompt: String): String =
                    "F equals m times a, meaning force increases when mass or acceleration increases."
            }

            val repo = GeminiTutorRepository(
                appContext = null,
                retryConfig = RetryBackoffConfig(primaryMaxAttempts = 1, fallbackMaxAttempts = 1, initialDelayMs = 1L, maxDelayMs = 2L),
                gatewayOverride = fakeGateway
            )

            val voiceVm = com.example.ui.viewmodel.VoiceTeacherViewModel(repo)
            voiceVm.startCall()
            voiceVm.setLanguage(com.example.data.model.PreferredLanguage.ENGLISH)
            voiceVm.submitSpokenOrTypedTurn("What is Newton second law?", ClassLevel.CLASS_9, AcademicGroup.SCIENCE_BIO)
            advanceUntilIdle()
            assertEquals(2, voiceVm.uiState.value.turns.size)
            assertTrue(voiceVm.uiState.value.turns.last().text.contains("force", ignoreCase = true))
            voiceVm.endCall()
            assertFalse(voiceVm.uiState.value.isCallActive)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun tutorSuggestionsUpdateDynamicallyAndBoardUrlMatchesOfficialPortal() {
        val vm = AiTutorViewModel(
            GeminiTutorRepository(
                appContext = null,
                gatewayOverride = object : GeminiModelGateway {
                    override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {}
                    override suspend fun generateMcqJson(modelName: String, prompt: String): String = "{}"
                    override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
                }
            )
        )
        val physicsPrompts = vm.buildInitialSuggestions(
            ClassLevel.CLASS_9,
            AcademicGroup.SCIENCE_BIO,
            "Physics",
            "Kinematics",
            com.example.data.model.PreferredLanguage.ENGLISH
        )
        val romanPrompts = vm.buildInitialSuggestions(
            ClassLevel.CLASS_9,
            AcademicGroup.SCIENCE_BIO,
            "Physics",
            "Kinematics",
            com.example.data.model.PreferredLanguage.ROMAN_URDU
        )
        assertTrue(physicsPrompts.any { it.contains("Kinematics") })
        assertTrue(romanPrompts.any { it.contains("samjhao") })

        val followUps = vm.buildContextualFollowUps(
            lastPrompt = "Derive kinetic energy formula",
            lastReply = "KE = 1/2 mv^2 formula derives work done.",
            classLevel = ClassLevel.CLASS_9,
            academicGroup = AcademicGroup.SCIENCE_BIO,
            subjectName = "Physics",
            chapterTitle = "Work, Energy & Power",
            language = com.example.data.model.PreferredLanguage.ENGLISH
        )
        assertTrue(followUps.any { it.contains("numerical", ignoreCase = true) })

        assertEquals("https://results.biselrk.edu.pk", com.example.ui.screens.BiseResultsPortal.OFFICIAL_RESULTS_URL)
        assertTrue(com.example.ui.screens.BiseResultsPortal.DISCLAIMER_TEXT.contains("Officially Approved by BISE Larkana"))
    }

    @Test
    fun primaryModelIsFlashLiteAndStatusNeverLeaksModelNames() = runTest {
        assertEquals(GeminiModels.PRIMARY, "gemini-4-hydrogen")
        assertEquals(GeminiModels.FALLBACK, "gemini-3.5-flash-lite")

        val observedStatuses = mutableListOf<String>()
        val fakeGateway = object : GeminiModelGateway {
            override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {
                if (modelName == GeminiModels.PRIMARY) {
                    throw IllegalStateException("503 UNAVAILABLE: overloaded")
                }
                emit("Here is the answer.")
            }
            override suspend fun generateMcqJson(modelName: String, prompt: String): String = ""
            override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
        }

        val repo = GeminiTutorRepository(
            appContext = null,
            retryConfig = RetryBackoffConfig(primaryMaxAttempts = 1, fallbackMaxAttempts = 1, initialDelayMs = 1L, maxDelayMs = 2L),
            gatewayOverride = fakeGateway
        )
        val result = repo.streamTutorReply(emptyList(), "Hi", ClassLevel.CLASS_9, AcademicGroup.SCIENCE_BIO)
            .toList()
        assertEquals("Here is the answer.", result.last())
        repo.transientStatusMessage.value?.let { observedStatuses.add(it) }
        assertTrue(observedStatuses.none { it.contains("gemini-", ignoreCase = true) })
    }

    @Test
    fun intentPromptsAndFollowUpsHandleGreetingGeneralPhysicsAndMath() {
        assertTrue(GeminiTutorRepository.isCasualGreetingPrompt("Hi"))
        assertTrue(GeminiTutorRepository.isCasualGreetingPrompt("Hello!"))
        assertFalse(GeminiTutorRepository.isCasualGreetingPrompt("Explain Newton's second law"))

        val greetingPrompt = GeminiTutorRepository.buildTutorContextualPrompt(
            userPrompt = "Hi",
            classLevel = ClassLevel.CLASS_10,
            academicGroup = AcademicGroup.SCIENCE_BIO,
            preferredLanguage = PreferredLanguage.ENGLISH,
            subjectContext = "Physics — Kinematics"
        )
        assertFalse(greetingPrompt.contains("Physics — Kinematics"))

        val physicsPrompt = GeminiTutorRepository.buildTutorContextualPrompt(
            userPrompt = "What is Newton's second law?",
            classLevel = ClassLevel.CLASS_9,
            academicGroup = AcademicGroup.SCIENCE_BIO,
            preferredLanguage = PreferredLanguage.ENGLISH,
            subjectContext = "Physics — Dynamics"
        )
        assertTrue(physicsPrompt.contains("Silent Student Context"))

        val vm = AiTutorViewModel(
            GeminiTutorRepository(
                appContext = null,
                gatewayOverride = object : GeminiModelGateway {
                    override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {}
                    override suspend fun generateMcqJson(modelName: String, prompt: String): String = "{}"
                    override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
                }
            )
        )

        val greetingFollowUps = vm.buildContextualFollowUps(
            lastPrompt = "Hi",
            lastReply = "Hello! How can I help you today?",
            classLevel = ClassLevel.CLASS_9,
            academicGroup = AcademicGroup.SCIENCE_BIO,
            subjectName = "Physics",
            chapterTitle = "Kinematics",
            language = PreferredLanguage.ENGLISH
        )
        assertTrue(greetingFollowUps.isEmpty())

        val mathFollowUps = vm.buildContextualFollowUps(
            lastPrompt = "Solve x^2 - 5x + 6 = 0",
            lastReply = "Factoring gives (x - 2)(x - 3) = 0, so x = 2 or x = 3.",
            classLevel = ClassLevel.CLASS_10,
            academicGroup = AcademicGroup.SCIENCE_BIO,
            subjectName = "Mathematics",
            chapterTitle = "Quadratic Equations",
            language = PreferredLanguage.ENGLISH
        )
        assertEquals(3, mathFollowUps.size)
        assertTrue(mathFollowUps.any { it.contains("example", ignoreCase = true) })
        assertTrue(mathFollowUps.any { it.contains("Roman Urdu", ignoreCase = true) })

        val generalFollowUps = vm.buildContextualFollowUps(
            lastPrompt = "How does photosynthesis help trees grow?",
            lastReply = "Trees convert sunlight, water, and CO2 into glucose.",
            classLevel = ClassLevel.CLASS_9,
            academicGroup = AcademicGroup.SCIENCE_BIO,
            subjectName = "Biology",
            chapterTitle = "Bioenergetics",
            language = PreferredLanguage.ENGLISH
        )
        assertEquals(3, generalFollowUps.size)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun tutorChatManagementSaveNewRenameRestoreAndDeleteWorks() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val fakeGateway = object : GeminiModelGateway {
                override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {
                    emit("## Newton's Second Law\nForce equals mass times acceleration: F = ma.")
                }
                override suspend fun generateMcqJson(modelName: String, prompt: String): String = "{}"
                override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
            }
            val vm = AiTutorViewModel(
                GeminiTutorRepository(appContext = null, gatewayOverride = fakeGateway)
            )

            vm.sendMessage("Explain Newton's 2nd law", ClassLevel.CLASS_9, AcademicGroup.SCIENCE_BIO)
            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.messages.size)

            vm.saveCurrentChat("Dynamics Notes")
            advanceUntilIdle()
            val savedId = vm.uiState.value.currentChatId!!
            assertEquals("Dynamics Notes", vm.uiState.value.currentChatTitle)
            assertEquals(1, vm.uiState.value.savedChats.size)

            vm.startNewChat()
            assertTrue(vm.uiState.value.messages.isEmpty())
            assertNull(vm.uiState.value.currentChatId)

            vm.renameChat(savedId, "Physics Chapter 3")
            advanceUntilIdle()
            assertEquals("Physics Chapter 3", vm.uiState.value.savedChats.first().title)

            vm.loadChat(vm.uiState.value.savedChats.first())
            assertEquals(2, vm.uiState.value.messages.size)
            assertEquals("Physics Chapter 3", vm.uiState.value.currentChatTitle)

            vm.deleteChat(savedId)
            advanceUntilIdle()
            assertTrue(vm.uiState.value.savedChats.isEmpty())
            assertNull(vm.uiState.value.currentChatId)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun markdownParserHandlesTablesEquationsHeadingsAndNumberedLists() {
        val sample = """
            ## Ohm's Law Summary
            1. Keep temperature constant.
            2. Measure current and voltage.

            $$ V = I \times R $$

            | Quantity | Symbol | SI Unit |
            | --- | --- | --- |
            | Voltage | V | Volt |
            | Current | I | Ampere |

            - Resistance opposes current flow.
        """.trimIndent()

        val blocks = parseTutorMarkdownBlocks(sample)
        assertTrue(blocks.any { it is TutorMarkdownBlock.Heading && it.level == 2 })
        assertTrue(blocks.count { it is TutorMarkdownBlock.NumberedItem } == 2)
        val eq = blocks.filterIsInstance<TutorMarkdownBlock.EquationBlock>().single()
        assertTrue(eq.formula.contains("×"))
        val table = blocks.filterIsInstance<TutorMarkdownBlock.TableBlock>().single()
        assertEquals(listOf("Quantity", "Symbol", "SI Unit"), table.headers)
        assertEquals(2, table.rows.size)
        assertTrue(blocks.any { it is TutorMarkdownBlock.BulletItem })
        assertEquals("KE = 1 / 2mv²", formatMathText("\\frac{1}{2}mv^2").let { "KE = $it" })
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun tutorViewModelRegenerateSubjectChipAndClearHistoryWork() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            var replyVersion = 0
            val receivedPrompts = mutableListOf<String>()
            val fakeGateway = object : GeminiModelGateway {
                override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {
                    replyVersion++
                    receivedPrompts.add(contextualPrompt)
                    emit("## Solved Step-by-Step (v$replyVersion)\n1. Apply V = I × R.")
                }

                override suspend fun generateMcqJson(modelName: String, prompt: String): String = "{}"
                override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
            }

            val repo = GeminiTutorRepository(appContext = null, gatewayOverride = fakeGateway)
            val vm = AiTutorViewModel(repo)

            // Sync curriculum context without explicit subject -> should not force a subject chip
            vm.syncCurriculumContext(
                classLevel = ClassLevel.CLASS_12,
                academicGroup = AcademicGroup.PRE_ENGINEERING,
                preferredLanguage = PreferredLanguage.ENGLISH
            )
            assertNull(vm.uiState.value.selectedSubjectName)

            // Select topic context then clear via X button action
            vm.selectTopicContext("phy_12", "Current Electricity", ClassLevel.CLASS_12, AcademicGroup.PRE_ENGINEERING)
            assertEquals("Physics", vm.uiState.value.selectedSubjectName)
            vm.clearSubjectChip()
            assertNull(vm.uiState.value.selectedSubjectName)

            vm.sendMessage(
                prompt = "Solve V = IR for I = 2A and R = 5 ohm",
                classLevel = ClassLevel.CLASS_12,
                academicGroup = AcademicGroup.PRE_ENGINEERING
            )
            advanceUntilIdle()

            assertEquals(1, receivedPrompts.size)
            assertEquals(2, vm.uiState.value.messages.size)
            val firstAssistantId = vm.uiState.value.messages.last().id

            // Regenerate response without duplicating user message
            vm.regenerateReply(firstAssistantId, ClassLevel.CLASS_12, AcademicGroup.PRE_ENGINEERING)
            advanceUntilIdle()

            assertEquals(2, receivedPrompts.size)
            assertEquals(1, vm.uiState.value.messages.count { it.isUser })
            assertEquals(2, vm.uiState.value.messages.size)
            assertTrue(vm.uiState.value.messages.last().text.contains("v2"))

            // Save and Clear History
            vm.saveCurrentChat("Ohm Law Practice")
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.savedChats.size)
            vm.clearAllHistory()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.savedChats.isEmpty())
            assertTrue(vm.uiState.value.messages.isEmpty())
            assertNull(vm.uiState.value.currentChatId)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun shortAnswerHintAndSpeechMarkdownStrippingWorkCleanly() {
        val shortPrompt = GeminiTutorRepository.buildTutorContextualPrompt(
            userPrompt = "Explain Ohm's Law in short",
            classLevel = ClassLevel.CLASS_10,
            academicGroup = AcademicGroup.SCIENCE_BIO,
            preferredLanguage = PreferredLanguage.ENGLISH,
            subjectContext = null
        )
        assertTrue(shortPrompt.contains("Keep answer brief and concise"))

        val spoken = stripMarkdownForSpeech(
            "## Newton's Law\n**Force** equals `m * a`.\n$$ F = ma $$\n```kotlin\nprintln(1)\n```"
        )
        assertFalse(spoken.contains("##"))
        assertFalse(spoken.contains("**"))
        assertFalse(spoken.contains("$$"))
        assertTrue(spoken.contains("Force equals"))
    }

    @Test
    fun sanitizeErrorForStudentNeverExposesFirebaseModelsApisOrHttpCodes() {
        val technicalSamples = listOf(
            IllegalStateException("HTTP 403 PERMISSION_DENIED: Firebase App Check token is invalid for firebasevertexai.googleapis.com"),
            IllegalStateException("503 UNAVAILABLE on gemini-3.5-flash-lite with key=AIzaSyDemoKey1234567890"),
            IllegalStateException("LiveSession closed for gemini-3.1-flash-live-preview via PlayIntegrity attestation"),
            IllegalStateException("JsonDecodingException at vertexai endpoint: 429 RESOURCE_EXHAUSTED")
        )
        technicalSamples.forEach { ex ->
            val clean = com.example.data.firebase.sanitizeErrorForStudent(
                ex,
                "Could not connect right now. Please try again."
            )
            assertFalse("Leaked 'firebase' in: $clean", clean.contains("firebase", ignoreCase = true))
            assertFalse("Leaked 'gemini' in: $clean", clean.contains("gemini", ignoreCase = true))
            assertFalse("Leaked 'app check' in: $clean", clean.contains("app check", ignoreCase = true))
            assertFalse("Leaked 'http' in: $clean", clean.contains("http", ignoreCase = true))
            assertFalse("Leaked '403' in: $clean", clean.contains("403"))
            assertFalse("Leaked '503' in: $clean", clean.contains("503"))
            assertFalse("Leaked 'AIza' in: $clean", clean.contains("AIza"))
            assertTrue(clean.isNotBlank())
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun realtimeLiveVoiceCallSupportsStreamingAndBargeInInterruption() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val eventsFlow = kotlinx.coroutines.flow.MutableSharedFlow<com.example.data.firebase.LiveVoiceEvent>(extraBufferCapacity = 16)
            val amplitudeFlow = kotlinx.coroutines.flow.MutableStateFlow(0f)
            var startedCount = 0
            var stoppedCount = 0
            var interruptedCount = 0
            var lastMicMuted = false

            val fakeEngine = object : com.example.data.firebase.LiveVoiceEngine {
                override val events: Flow<com.example.data.firebase.LiveVoiceEvent> = eventsFlow
                override val micAmplitude: kotlinx.coroutines.flow.StateFlow<Float> = amplitudeFlow
                override suspend fun startSession(
                    classLevel: ClassLevel,
                    academicGroup: AcademicGroup,
                    preferredLanguage: PreferredLanguage,
                    voiceGender: com.example.data.model.VoiceGender
                ): Result<Unit> {
                    startedCount++
                    eventsFlow.emit(com.example.data.firebase.LiveVoiceEvent.Connected)
                    return Result.success(Unit)
                }

                override fun setMicMuted(muted: Boolean) {
                    lastMicMuted = muted
                }

                override fun setSpeakerMuted(muted: Boolean) = Unit

                override fun interruptAiPlayback() {
                    interruptedCount++
                    eventsFlow.tryEmit(com.example.data.firebase.LiveVoiceEvent.Interrupted)
                }

                override suspend fun sendTypedMessage(text: String): Result<Unit> = Result.success(Unit)

                override suspend fun stopSession() {
                    stoppedCount++
                }
            }

            val repo = GeminiTutorRepository(
                appContext = null,
                gatewayOverride = object : GeminiModelGateway {
                    override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {}
                    override suspend fun generateMcqJson(modelName: String, prompt: String): String = "{}"
                    override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
                }
            )

            val vm = com.example.ui.viewmodel.VoiceTeacherViewModel(repo, fakeEngine)
            assertTrue(vm.supportsRealtimeVoiceCall)

            vm.startLiveCall(ClassLevel.CLASS_10, AcademicGroup.SCIENCE_BIO)
            advanceUntilIdle()
            assertEquals(1, startedCount)
            assertTrue(vm.uiState.value.isCallActive)
            assertTrue(vm.uiState.value.isLiveVoiceMode)
            assertEquals(com.example.ui.viewmodel.VoiceCallStatus.LISTENING, vm.uiState.value.status)

            // Student speaks live
            eventsFlow.emit(com.example.data.firebase.LiveVoiceEvent.UserSpeechDelta("What is Ohm's "))
            eventsFlow.emit(com.example.data.firebase.LiveVoiceEvent.UserSpeechDelta("Law?"))
            advanceUntilIdle()
            assertEquals("What is Ohm's Law?", vm.uiState.value.partialTranscript)

            // AI replies with voice audio + streaming transcript
            eventsFlow.emit(com.example.data.firebase.LiveVoiceEvent.AiAudioActivity)
            eventsFlow.emit(com.example.data.firebase.LiveVoiceEvent.AiSpeechDelta("Ohm's law states that "))
            eventsFlow.emit(com.example.data.firebase.LiveVoiceEvent.AiSpeechDelta("current is proportional to voltage."))
            advanceUntilIdle()

            assertEquals(2, vm.uiState.value.turns.size)
            assertEquals("What is Ohm's Law?", vm.uiState.value.turns[0].text)
            assertTrue(vm.uiState.value.turns[1].isStreaming)
            assertEquals(com.example.ui.viewmodel.VoiceCallStatus.SPEAKING, vm.uiState.value.status)

            // Student interrupts (barge-in) while AI is speaking
            vm.interruptAiTeacher()
            advanceUntilIdle()
            assertEquals(1, interruptedCount)
            assertFalse(vm.uiState.value.turns[1].isStreaming)
            assertEquals(com.example.ui.viewmodel.VoiceCallStatus.LISTENING, vm.uiState.value.status)

            // Mute mic and then end call
            vm.toggleMicMute()
            assertTrue(lastMicMuted)
            assertTrue(vm.uiState.value.isMicMuted)

            vm.endCall()
            advanceUntilIdle()
            assertEquals(1, stoppedCount)
            assertFalse(vm.uiState.value.isCallActive)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun tutorViewModelMasksTechnicalErrorsFromStudents() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val fakeGateway = object : GeminiModelGateway {
                override fun streamTutorChat(modelName: String, history: List<Content>, contextualPrompt: String): Flow<String> = flow {
                    throw IllegalStateException("HTTP 403 Firebase App Check failed on gemini-3.5-flash-lite firebasevertexai.googleapis.com")
                }
                override suspend fun generateMcqJson(modelName: String, prompt: String): String = "{}"
                override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String = ""
            }
            val vm = AiTutorViewModel(
                GeminiTutorRepository(
                    appContext = null,
                    retryConfig = RetryBackoffConfig(primaryMaxAttempts = 1, fallbackMaxAttempts = 1, initialDelayMs = 1L, maxDelayMs = 2L),
                    gatewayOverride = fakeGateway
                )
            )
            vm.sendMessage("Explain photosynthesis", ClassLevel.CLASS_9, AcademicGroup.SCIENCE_BIO)
            advanceUntilIdle()

            val err = vm.uiState.value.errorMessage ?: ""
            assertTrue(err.isNotBlank())
            assertFalse("Error leaked 'Firebase': $err", err.contains("firebase", ignoreCase = true))
            assertFalse("Error leaked 'App Check': $err", err.contains("app check", ignoreCase = true))
            assertFalse("Error leaked 'gemini-': $err", err.contains("gemini-", ignoreCase = true))
            assertFalse("Error leaked '403': $err", err.contains("403"))
        } finally {
            Dispatchers.resetMain()
        }
    }
}

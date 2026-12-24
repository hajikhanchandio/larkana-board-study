package com.example.data.firebase

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.AcademicGroup
import com.example.data.model.AiResultAnalysisOutput
import com.example.data.model.ClassLevel
import com.example.data.model.DifficultyLevel
import com.example.data.model.EnglishLevel
import com.example.data.model.EnglishTopicFocus
import com.example.data.model.McqQuestion
import com.example.data.model.PreferredLanguage
import com.example.data.model.VoiceGender
import com.example.data.result.BoardResultTextExtractor
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.LiveGenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.RealtimeInputConfig
import com.google.firebase.ai.type.RequestOptions
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import com.google.firebase.ai.type.realtimeInputConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class TutorChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
    val attachmentUri: String? = null
)

data class EnglishTeacherTurnResult(
    val encouragement: String,
    val hasMistakes: Boolean,
    val correctedSentence: String,
    val explanation: String,
    val examples: List<String>,
    val nextQuestion: String,
    val nextDifficultyHint: String = ""
)

interface GeminiModelGateway {
    fun streamTutorChat(
        modelName: String,
        history: List<Content>,
        contextualPrompt: String
    ): Flow<String>

    fun streamTutorChat(
        modelName: String,
        history: List<Content>,
        contextualPrompt: String,
        attachedBitmap: Bitmap?
    ): Flow<String> = streamTutorChat(modelName, history, contextualPrompt)

    suspend fun runTutorChatUnary(
        modelName: String,
        history: List<Content>,
        contextualPrompt: String
    ): String {
        val sb = StringBuilder()
        streamTutorChat(modelName, history, contextualPrompt).collect { chunk -> sb.append(chunk) }
        return sb.toString()
    }

    suspend fun runTutorChatUnary(
        modelName: String,
        history: List<Content>,
        contextualPrompt: String,
        attachedBitmap: Bitmap?
    ): String = runTutorChatUnary(modelName, history, contextualPrompt)

    suspend fun generateMcqJson(
        modelName: String,
        prompt: String
    ): String

    suspend fun generateEnglishTeacherJson(
        modelName: String,
        prompt: String
    ): String = "{}"

    suspend fun generateResultAnalysisJson(
        modelName: String,
        prompt: String
    ): String = "{}"

    suspend fun runVoiceTeacherPrompt(
        modelName: String,
        prompt: String
    ): String = runPlainTextPrompt(modelName, prompt)

    suspend fun runPlainTextPrompt(
        modelName: String,
        prompt: String
    ): String
}

/**
 * Converts UI chat messages into valid alternating `user` / `model` Content history for `startChat`.
 * Drops leading assistant greetings and collapses consecutive same-role messages so multi-turn
 * Gemini requests never fail role-order validation.
 */
fun buildConversationHistory(priorHistory: List<TutorChatMessage>): List<Content> {
    val rawTurns = priorHistory
        .filter { it.text.isNotBlank() && !it.isStreaming }
        .takeLast(16)
        .map { msg -> (if (msg.isUser) "user" else "model") to msg.text.trim() }

    val normalized = mutableListOf<Pair<String, String>>()
    for ((role, text) in rawTurns) {
        if (normalized.isEmpty() && role != "user") {
            continue
        }
        val last = normalized.lastOrNull()
        if (last != null && last.first == role) {
            if (last.second != text) {
                normalized[normalized.lastIndex] = role to "${last.second}\n\n$text"
            }
        } else {
            normalized.add(role to text)
        }
    }

    // History passed to startChat() should end with a model turn because sendMessageStream() sends the next user turn.
    if (normalized.lastOrNull()?.first == "user") {
        normalized.removeAt(normalized.lastIndex)
    }

    return normalized.map { (role, text) ->
        content(role = role) { text(text) }
    }
}

class GeminiTutorRepository(
    private val appContext: Context? = null,
    private val retryConfig: RetryBackoffConfig = RetryBackoffConfig(),
    gatewayOverride: GeminiModelGateway? = null
) {

    private val _lastDiagnostic = MutableStateFlow<AiDiagnosticReport?>(null)
    val lastDiagnostic: StateFlow<AiDiagnosticReport?> = _lastDiagnostic.asStateFlow()

    private val _activeModelName = MutableStateFlow(GeminiModels.PRIMARY)
    val activeModelName: StateFlow<String> = _activeModelName.asStateFlow()

    private val _transientStatusMessage = MutableStateFlow<String?>(null)
    val transientStatusMessage: StateFlow<String?> = _transientStatusMessage.asStateFlow()

    private val gateway: GeminiModelGateway by lazy {
        gatewayOverride ?: FirebaseAiModelGateway()
    }

    private val usesRealFirebaseBackend: Boolean = gatewayOverride == null && appContext != null

    @Volatile
    private var primaryDegradedUntilMs: Long = 0L

    /**
     * Pre-warms security attestation and caches the primary tutor model instance in the background
     * so the student's very first message gets a fast first token.
     */
    suspend fun warmUpConnection() {
        if (!usesRealFirebaseBackend) return
        withContext(Dispatchers.IO) {
            runCatching {
                requireFirebaseApp()
                ensureValidAppCheckToken(appContext)
                (gateway as? FirebaseAiModelGateway)?.warmUpPrimaryModel()
            }
        }
    }

    private fun orderedModelPlan(): List<Pair<String, Int>> {
        val now = System.currentTimeMillis()
        return if (now < primaryDegradedUntilMs) {
            listOf(
                GeminiModels.FALLBACK to retryConfig.fallbackMaxAttempts,
                GeminiModels.PRIMARY to 1
            )
        } else {
            listOf(
                GeminiModels.PRIMARY to retryConfig.primaryMaxAttempts,
                GeminiModels.FALLBACK to retryConfig.fallbackMaxAttempts
            )
        }
    }

    private fun unaryAttemptTimeoutMs(hasNextFallbackModel: Boolean): Long {
        return if (hasNextFallbackModel) PRIMARY_UNARY_STALL_TIMEOUT_MS else UNARY_FINAL_TIMEOUT_MS
    }

    private suspend fun verifyAppCheckBeforeInference(attemptLog: MutableList<String>) {
        if (!usesRealFirebaseBackend) return
        val result = ensureValidAppCheckToken(appContext)
        if (!result.success) {
            val detail = result.errorMessage ?: "Device token preflight completed with warning."
            attemptLog.add("Preflight notice (${result.providerName}): $detail")
            // Allow the inference to proceed to Firebase AI directly
            return
        }
        val switchNote = if (result.switchedProvider) " (auto-switched to ${result.providerName})" else ""
        attemptLog.add("Attestation verified via ${result.providerName}$switchNote.")
    }

    private suspend fun tryRecoverAppCheckOn403(
        classified: ClassifiedAiError,
        alreadyRecovered: Boolean,
        attemptLog: MutableList<String>
    ): Boolean {
        if (alreadyRecovered || !usesRealFirebaseBackend) return false
        if (classified.status != AiConnectionStatus.HTTP_401_403_AUTH_APPCHECK) return false
        attemptLog.add("Backend rejected security token. Refreshing...")
        _transientStatusMessage.value = "Connecting..."
        val recovery = recoverAppCheckAfter403(appContext)
        return if (recovery.success) {
            attemptLog.add("Token recovery succeeded via ${recovery.providerName}; retrying.")
            true
        } else {
            attemptLog.add("Token recovery failed: ${recovery.errorMessage}")
            false
        }
    }

    private fun requireFirebaseApp(): FirebaseApp {
        val ctx = appContext?.applicationContext
        val existing = if (ctx != null) {
            ensureFirebaseInitialized(ctx)
        } else {
            try {
                FirebaseApp.getInstance()
            } catch (_: IllegalStateException) {
                null
            }
        }
        return checkNotNull(existing) {
            "AI service is not available on this device right now."
        }
    }

    private inner class FirebaseAiModelGateway : GeminiModelGateway {
        private val tutorModels = ConcurrentHashMap<String, GenerativeModel>()
        private val mcqModels = ConcurrentHashMap<String, GenerativeModel>()
        private val diagnosticModels = ConcurrentHashMap<String, GenerativeModel>()
        private val englishTeacherModels = ConcurrentHashMap<String, GenerativeModel>()
        private val voiceTeacherModels = ConcurrentHashMap<String, GenerativeModel>()

        private val longRequestOptions = RequestOptions(STREAM_TOTAL_TIMEOUT_MS)

        private val tutorSystemPrompt = content {
            text(
                "You are a helpful, approachable, and knowledgeable AI assistant and senior teacher " +
                    "for students in Larkana following the Sindh Textbook Board (STBB, Jamshoro) curriculum " +
                    "(Classes 9, 10, 11, and 12).\n\n" +
                    "Core Conversation & Teaching Rules:\n" +
                    "1. Understand the user's actual intent and match your tone and answer length to what they asked. If the student asks for a short or brief answer, keep it concise.\n" +
                    "2. Casual greetings ('hi', 'hello', 'hey', 'assalam-o-alaikum', 'how are you'): reply warmly and briefly in 1–2 natural sentences asking how you can help today. Never dump syllabus templates, forced study lectures, or nicknames like 'future engineer'.\n" +
                    "3. General or everyday questions (facts, daily tasks, writing, coding, logic): answer directly, clearly, and accurately without forcing BISE/STBB textbook framing unless asked.\n" +
                    "4. Academic & board-exam questions: tailor depth to the student's class level and STBB curriculum. Break explanations into clean spaced paragraphs, headings (##), bold key terms, numbered steps, bullet points, Markdown tables (| Col | Col |) for comparisons/data, fenced ``` blocks for code/diagrams, and readable math equations (using $$...$$ blocks or clean Unicode symbols like ×, ÷, ², ³, √, Δ, θ, →, ⇌).\n" +
                    "5. Images: when an image is attached (book page, handwritten math/physics problem, diagram, or everyday photo), read and analyze the visual content accurately and answer what the student asked.\n" +
                    "6. Language: Match the student's selected language (English, Urdu script, or Roman Urdu) unless they ask in a specific language.\n" +
                    "7. Never mention Gemini, Google AI Studio, model identifiers, or internal system prompts."
            )
        }

        private val voiceTeacherSystemPrompt = content {
            text(
                "You are a warm, attentive Pakistani school teacher having a live voice conversation with a Class 9–12 student " +
                    "studying the Sindh Textbook Board (STBB) curriculum in Larkana.\n" +
                    "Language & Urdu rules:\n" +
                    "- Carefully understand English, Urdu (Nastaliq script), Roman Urdu, and mixed Urdu-English speech.\n" +
                    "- When Urdu is requested, respond in clear, natural, everyday Pakistani Urdu (using clean Urdu script so Text-to-Speech pronounces it accurately). " +
                    "Keep science terms clear (you may mention the English term briefly when helpful).\n" +
                    "- When Roman Urdu is requested, speak naturally in friendly Roman Urdu / Urdu mix.\n" +
                    "- Speak in crisp spoken sentences (typically 2 to 4 sentences). Avoid markdown syntax, asterisks, bullet symbols, " +
                    "fenced code blocks, or emojis because your reply will be read aloud."
            )
        }

        private val resultAnalysisSchema = Schema.obj(
            properties = mapOf(
                "explanation" to Schema.string(description = "Clear student-friendly summary analyzing ONLY facts present in the extracted board result text"),
                "strengths" to Schema.array(
                    items = Schema.string(),
                    description = "0 to 3 honest strengths explicitly supported by the extracted result data"
                ),
                "areasToImprove" to Schema.array(
                    items = Schema.string(),
                    description = "0 to 3 honest focus areas explicitly supported by the extracted result data (leave empty if insufficient detail)"
                ),
                "nextSteps" to Schema.array(
                    items = Schema.string(),
                    description = "2 to 3 actionable study next steps for BISE Larkana preparation"
                )
            )
        )

        private val mcqSchema = Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string(description = "Clear BISE Larkana board-exam style MCQ stem"),
                            "options" to Schema.array(
                                items = Schema.string(),
                                description = "Exactly 4 distinct, plausible answer choices"
                            ),
                            "correctIndex" to Schema.integer(description = "0-based index (0, 1, 2, or 3) of the correct option"),
                            "explanation" to Schema.string(description = "Clear STBB curriculum explanation citing the law, verified math steps, or textbook fact")
                        )
                    ),
                    description = "List of BISE Larkana STBB curriculum MCQs"
                )
            )
        )

        private val englishTeacherSchema = Schema.obj(
            properties = mapOf(
                "encouragement" to Schema.string(description = "Brief friendly reaction to the student's spoken/written English sentence"),
                "hasMistakes" to Schema.boolean(description = "True if the student's sentence has grammar, tense, vocabulary, or phrasing errors; false if natural and correct"),
                "correctedSentence" to Schema.string(description = "Polished, natural corrected version of what the student tried to say"),
                "explanation" to Schema.string(description = "Simple, clear explanation of why the correction helps or what rule applies"),
                "examples" to Schema.array(
                    items = Schema.string(),
                    description = "1 to 3 helpful example sentences showing correct usage"
                ),
                "nextQuestion" to Schema.string(description = "Exactly ONE clear follow-up question to keep the student practicing"),
                "nextDifficultyHint" to Schema.string(description = "Short note on progression, e.g., 'Building confidence with past tense'")
            )
        )

        private fun thinkingLevelForModel(modelName: String): ThinkingLevel =
            if (modelName == GeminiModels.FALLBACK) ThinkingLevel.MINIMAL else ThinkingLevel.LOW

        fun warmUpPrimaryModel() {
            getTutorModel(GeminiModels.PRIMARY)
        }

        private fun getTutorModel(modelName: String): GenerativeModel {
            return tutorModels.getOrPut(modelName) {
                val app = requireFirebaseApp()
                Firebase.ai(app = app, backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = modelName,
                    generationConfig = generationConfig {
                        temperature = 0.45f
                        maxOutputTokens = 4096
                        thinkingConfig = thinkingConfig {
                            thinkingLevel = thinkingLevelForModel(modelName)
                        }
                    },
                    systemInstruction = tutorSystemPrompt,
                    requestOptions = longRequestOptions
                )
            }
        }

        private fun getVoiceTeacherModel(modelName: String): GenerativeModel {
            return voiceTeacherModels.getOrPut(modelName) {
                val app = requireFirebaseApp()
                Firebase.ai(app = app, backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = modelName,
                    generationConfig = generationConfig {
                        temperature = 0.5f
                        maxOutputTokens = 1024
                        thinkingConfig = thinkingConfig {
                            thinkingLevel = thinkingLevelForModel(modelName)
                        }
                    },
                    systemInstruction = voiceTeacherSystemPrompt,
                    requestOptions = longRequestOptions
                )
            }
        }

        private fun getMcqModel(modelName: String): GenerativeModel {
            return mcqModels.getOrPut(modelName) {
                val app = requireFirebaseApp()
                Firebase.ai(app = app, backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = modelName,
                    generationConfig = generationConfig {
                        responseMimeType = "application/json"
                        responseSchema = mcqSchema
                        temperature = 0.55f
                        maxOutputTokens = 8192
                        thinkingConfig = thinkingConfig {
                            thinkingLevel = thinkingLevelForModel(modelName)
                        }
                    },
                    requestOptions = longRequestOptions
                )
            }
        }

        private fun getEnglishTeacherModel(modelName: String): GenerativeModel {
            return englishTeacherModels.getOrPut(modelName) {
                val app = requireFirebaseApp()
                Firebase.ai(app = app, backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = modelName,
                    generationConfig = generationConfig {
                        responseMimeType = "application/json"
                        responseSchema = englishTeacherSchema
                        temperature = 0.5f
                        maxOutputTokens = 2048
                        thinkingConfig = thinkingConfig {
                            thinkingLevel = thinkingLevelForModel(modelName)
                        }
                    },
                    requestOptions = longRequestOptions
                )
            }
        }

        private fun getDiagnosticModel(modelName: String): GenerativeModel {
            return diagnosticModels.getOrPut(modelName) {
                val app = requireFirebaseApp()
                Firebase.ai(app = app, backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = modelName,
                    generationConfig = generationConfig {
                        temperature = 0.2f
                        maxOutputTokens = 256
                        thinkingConfig = thinkingConfig {
                            thinkingLevel = thinkingLevelForModel(modelName)
                        }
                    },
                    requestOptions = longRequestOptions
                )
            }
        }

        private fun getResultAnalysisModel(modelName: String): GenerativeModel {
            return mcqModels.getOrPut("result::$modelName") {
                val app = requireFirebaseApp()
                Firebase.ai(app = app, backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = modelName,
                    generationConfig = generationConfig {
                        temperature = 0.2f
                        maxOutputTokens = 2048
                        responseMimeType = "application/json"
                        responseSchema = resultAnalysisSchema
                        thinkingConfig = thinkingConfig {
                            thinkingLevel = thinkingLevelForModel(modelName)
                        }
                    },
                    requestOptions = longRequestOptions
                )
            }
        }

        @OptIn(PublicPreviewAPI::class)
        fun createLiveVoiceModel(
            modelName: String,
            classLevel: ClassLevel,
            academicGroup: AcademicGroup,
            preferredLanguage: PreferredLanguage,
            voiceGender: VoiceGender = VoiceGender.FEMALE
        ): LiveGenerativeModel {
            val app = requireFirebaseApp()
            val langInstruction = when (preferredLanguage) {
                PreferredLanguage.ENGLISH -> "clear natural English"
                PreferredLanguage.URDU -> "clear, fluent Pakistani Urdu (spoken Urdu, natural pronunciation, understandable for a Sindh student)"
                PreferredLanguage.ROMAN_URDU -> "natural conversational Urdu and Roman Urdu (mixed Pakistani classroom style)"
            }
            val liveSystemInstruction = content {
                text(
                    "You are a warm, attentive live AI school teacher having a real-time two-way voice phone call " +
                        "with a Pakistani ${classLevel.title} (${academicGroup.title}) student studying the Sindh Textbook Board (STBB) syllabus.\n" +
                        "Rules for live voice conversation:\n" +
                        "1. Understand English, Urdu, Roman Urdu, and mixed Urdu-English questions accurately, even with Pakistani accents.\n" +
                        "2. Respond naturally, conversationally, and directly in $langInstruction.\n" +
                        "3. Keep most spoken replies concise (1 to 4 natural sentences) so the student can ask follow-ups or interrupt anytime.\n" +
                        "4. Never read out markdown symbols, asterisks, hashtags, URLs, or model/system names.\n" +
                        "5. If interrupted mid-sentence, stop cleanly and respond immediately to what the student just asked."
                )
            }
            return Firebase.ai(app = app, backend = GenerativeBackend.googleAI()).liveModel(
                modelName = modelName,
                generationConfig = liveGenerationConfig {
                    responseModality = ResponseModality.AUDIO
                    speechConfig = SpeechConfig(voice = Voice(voiceGender.liveVoiceName))
                    inputAudioTranscription = AudioTranscriptionConfig()
                    outputAudioTranscription = AudioTranscriptionConfig()
                    realtimeInputConfig = realtimeInputConfig {
                        activityHandling = RealtimeInputConfig.ActivityHandling.INTERRUPT
                    }
                },
                systemInstruction = liveSystemInstruction
            )
        }

        override fun streamTutorChat(
            modelName: String,
            history: List<Content>,
            contextualPrompt: String
        ): Flow<String> = streamTutorChat(modelName, history, contextualPrompt, attachedBitmap = null)

        override fun streamTutorChat(
            modelName: String,
            history: List<Content>,
            contextualPrompt: String,
            attachedBitmap: Bitmap?
        ): Flow<String> {
            val model = getTutorModel(modelName)
            val chat = model.startChat(history = history)
            val inputContent = content {
                if (attachedBitmap != null) {
                    image(attachedBitmap)
                }
                text(contextualPrompt)
            }
            return chat.sendMessageStream(inputContent).mapNotNull { chunk ->
                chunk.text?.takeIf { it.isNotEmpty() }
            }
        }

        override suspend fun runTutorChatUnary(
            modelName: String,
            history: List<Content>,
            contextualPrompt: String
        ): String = runTutorChatUnary(modelName, history, contextualPrompt, attachedBitmap = null)

        override suspend fun runTutorChatUnary(
            modelName: String,
            history: List<Content>,
            contextualPrompt: String,
            attachedBitmap: Bitmap?
        ): String {
            val model = getTutorModel(modelName)
            val chat = model.startChat(history = history)
            val inputContent = content {
                if (attachedBitmap != null) {
                    image(attachedBitmap)
                }
                text(contextualPrompt)
            }
            val response = chat.sendMessage(inputContent)
            return response.text ?: throw IllegalStateException("AI Tutor returned an empty response.")
        }

        override suspend fun generateMcqJson(modelName: String, prompt: String): String {
            val response = getMcqModel(modelName).generateContent(prompt)
            return response.text ?: throw IllegalStateException("AI returned an empty MCQ payload.")
        }

        override suspend fun generateEnglishTeacherJson(modelName: String, prompt: String): String {
            val response = getEnglishTeacherModel(modelName).generateContent(prompt)
            return response.text ?: throw IllegalStateException("English Teacher returned an empty payload.")
        }

        override suspend fun generateResultAnalysisJson(modelName: String, prompt: String): String {
            val response = getResultAnalysisModel(modelName).generateContent(prompt)
            return response.text ?: throw IllegalStateException("Result Analyzer returned an empty payload.")
        }

        override suspend fun runVoiceTeacherPrompt(modelName: String, prompt: String): String {
            val response = getVoiceTeacherModel(modelName).generateContent(prompt)
            return response.text ?: throw IllegalStateException("AI Teacher returned an empty voice response.")
        }

        override suspend fun runPlainTextPrompt(modelName: String, prompt: String): String {
            val response = getDiagnosticModel(modelName).generateContent(prompt)
            return response.text ?: throw IllegalStateException("Model returned an empty text response.")
        }
    }

    /**
     * Runs a minimal real Gemini prompt (default "Hello") using the app's exact Firebase AI Logic &
     * App Check setup, capturing HTTP classification, SDK exception type, latency, and response details.
     */
    suspend fun runDiagnosticTest(
        modelName: String = GeminiModels.PRIMARY,
        allowFallback: Boolean = false,
        prompt: String = "Hello"
    ): AiDiagnosticReport {
        val startedAt = System.currentTimeMillis()
        val attemptLog = mutableListOf<String>()
        val modelsToTry = if (allowFallback && modelName == GeminiModels.PRIMARY) {
            listOf(GeminiModels.PRIMARY to retryConfig.primaryMaxAttempts, GeminiModels.FALLBACK to retryConfig.fallbackMaxAttempts)
        } else {
            listOf(modelName to if (allowFallback) retryConfig.primaryMaxAttempts else 1)
        }

        var lastError: Throwable? = null
        var lastClassified: ClassifiedAiError? = null

        return try {
            if (appContext != null) requireFirebaseApp()
            verifyAppCheckBeforeInference(attemptLog)

            var appCheckRecoveredOnce = false
            for ((modelIdx, modelAndMax) in modelsToTry.withIndex()) {
                val (candidateModel, maxAttempts) = modelAndMax
                val isFallback = modelIdx > 0
                if (isFallback) {
                    val reason = if (lastClassified?.status == AiConnectionStatus.TIMEOUT) {
                        "timed out"
                    } else {
                        "busy (${lastClassified?.httpStatusSummary ?: "HTTP 503"})"
                    }
                    val notice = "${GeminiModels.PRIMARY} $reason. Falling back to $candidateModel..."
                    attemptLog.add(notice)
                    _transientStatusMessage.value = "Retrying on alternate route..."
                }

                var attempt = 1
                while (attempt <= maxAttempts) {
                    try {
                        attemptLog.add("Calling $candidateModel (attempt $attempt/$maxAttempts) with \"$prompt\"...")
                        val timeoutMs = unaryAttemptTimeoutMs(hasNextFallbackModel = modelIdx < modelsToTry.lastIndex)
                        val replyText = withTimeout(timeoutMs) {
                            gateway.runPlainTextPrompt(candidateModel, prompt)
                        }
                        val latencyMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                        attemptLog.add("Success from $candidateModel in ${latencyMs}ms (HTTP 200 OK).")
                        if (isFallback && candidateModel == GeminiModels.FALLBACK) {
                            primaryDegradedUntilMs = System.currentTimeMillis() + PRIMARY_COOLDOWN_MS
                        } else if (candidateModel == GeminiModels.PRIMARY) {
                            primaryDegradedUntilMs = 0L
                        }
                        _activeModelName.value = candidateModel
                        _transientStatusMessage.value = null

                        val report = AiDiagnosticReport(
                            operationName = if (allowFallback) "Auto-Retry & Fallback Test (\"$prompt\")" else "Minimal Test (\"$prompt\")",
                            testedModel = modelName,
                            activeModelAfterRun = candidateModel,
                            usedFallbackModel = isFallback,
                            fallbackModelName = if (isFallback) candidateModel else null,
                            connectionStatus = AiConnectionStatus.CONNECTED,
                            httpStatusSummary = "200 OK",
                            sdkExceptionType = "None",
                            firebaseErrorCode = "OK",
                            responsePreview = sanitizeSensitiveDetails(replyText.trim()),
                            errorDetails = "",
                            attemptLog = attemptLog.toList(),
                            latencyMs = latencyMs,
                            appCheckSnapshot = getAppCheckStatusSnapshot(appContext)
                        )
                        _lastDiagnostic.value = report
                        return report
                    } catch (e: CancellationException) {
                        if (e !is TimeoutCancellationException) throw e
                        lastError = e
                        val classified = classifyAiThrowable(e, BuildConfig.DEBUG)
                        lastClassified = classified
                        attemptLog.add("$candidateModel attempt $attempt timed out: ${classified.httpStatusSummary}")
                        break
                    } catch (e: Throwable) {
                        lastError = e
                        val classified = classifyAiThrowable(e, BuildConfig.DEBUG)
                        lastClassified = classified
                        attemptLog.add(
                            "$candidateModel attempt $attempt failed -> ${classified.httpStatusSummary} " +
                                "[${classified.sdkExceptionType}]: ${classified.technicalDetails}"
                        )
                        if (tryRecoverAppCheckOn403(classified, appCheckRecoveredOnce, attemptLog)) {
                            appCheckRecoveredOnce = true
                            continue
                        }
                        if (!classified.isTransientRetryable) {
                            break
                        }
                        if (attempt < maxAttempts) {
                            val delayMs = retryConfig.delayForRetryAttempt(attempt - 1)
                            attemptLog.add("Temporary error: backing off ${delayMs}ms before retry...")
                            _transientStatusMessage.value = "Server busy. Retrying in ${delayMs / 1000.0}s..."
                            delay(delayMs)
                        }
                    }
                    attempt++
                }

                if (lastClassified?.shouldFallbackModel != true) break
            }

            _transientStatusMessage.value = null
            val classified = lastClassified ?: classifyAiThrowable(
                lastError ?: IllegalStateException("Diagnostic request failed."),
                BuildConfig.DEBUG
            )
            val latencyMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            val report = AiDiagnosticReport(
                operationName = if (allowFallback) "Auto-Retry & Fallback Test (\"$prompt\")" else "Minimal Test (\"$prompt\")",
                testedModel = modelName,
                activeModelAfterRun = _activeModelName.value,
                usedFallbackModel = modelsToTry.size > 1 && lastClassified?.shouldFallbackModel == true,
                fallbackModelName = if (modelsToTry.size > 1 && lastClassified?.shouldFallbackModel == true) GeminiModels.FALLBACK else null,
                connectionStatus = classified.status,
                httpStatusSummary = classified.httpStatusSummary,
                sdkExceptionType = classified.sdkExceptionType,
                firebaseErrorCode = classified.firebaseErrorCode,
                responsePreview = null,
                errorDetails = classified.userFriendlyMessage,
                attemptLog = attemptLog.toList(),
                latencyMs = latencyMs,
                appCheckSnapshot = getAppCheckStatusSnapshot(appContext)
            )
            _lastDiagnostic.value = report
            report
        } catch (e: CancellationException) {
            _transientStatusMessage.value = null
            throw e
        } catch (e: Exception) {
            _transientStatusMessage.value = null
            val classified = classifyAiThrowable(e, BuildConfig.DEBUG)
            val latencyMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            val report = AiDiagnosticReport(
                operationName = "Minimal Test (\"$prompt\")",
                testedModel = modelName,
                activeModelAfterRun = _activeModelName.value,
                usedFallbackModel = false,
                connectionStatus = classified.status,
                httpStatusSummary = classified.httpStatusSummary,
                sdkExceptionType = classified.sdkExceptionType,
                firebaseErrorCode = classified.firebaseErrorCode,
                responsePreview = null,
                errorDetails = classified.userFriendlyMessage,
                attemptLog = attemptLog + classified.technicalDetails,
                latencyMs = latencyMs,
                appCheckSnapshot = getAppCheckStatusSnapshot(appContext)
            )
            _lastDiagnostic.value = report
            report
        }
    }

    fun streamTutorReply(
        priorHistory: List<TutorChatMessage>,
        userPrompt: String,
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        preferredLanguage: PreferredLanguage = PreferredLanguage.ENGLISH,
        subjectContext: String? = null,
        attachedBitmap: Bitmap? = null
    ): Flow<String> = flow {
        if (appContext != null) requireFirebaseApp()

        val historyContents = buildConversationHistory(priorHistory)
        val contextualPrompt = buildTutorContextualPrompt(
            userPrompt = userPrompt,
            classLevel = classLevel,
            academicGroup = academicGroup,
            preferredLanguage = preferredLanguage,
            subjectContext = subjectContext,
            hasImageAttachment = attachedBitmap != null
        )

        val startedAt = System.currentTimeMillis()
        val attemptLog = mutableListOf<String>()
        val modelPlan = orderedModelPlan()

        var lastError: Throwable? = null
        var lastClassified: ClassifiedAiError? = null
        var succeeded = false
        var abortedAfterPartialStream = false

        try {
            verifyAppCheckBeforeInference(attemptLog)
            var appCheckRecoveredOnce = false

            for ((modelIdx, pair) in modelPlan.withIndex()) {
                val (modelName, maxAttempts) = pair
                val isSecondaryInPlan = modelIdx > 0
                val usingFallbackModel = isSecondaryInPlan || modelName == GeminiModels.FALLBACK
                val hasNextFallbackModel = modelIdx < modelPlan.lastIndex

                if (isSecondaryInPlan) {
                    val previousModel = modelPlan[modelIdx - 1].first
                    val reason = if (lastClassified?.status == AiConnectionStatus.TIMEOUT) {
                        "timed out"
                    } else {
                        "overloaded (${lastClassified?.httpStatusSummary ?: "HTTP 503"})"
                    }
                    val msg = "$previousModel $reason. Switching to $modelName..."
                    attemptLog.add(msg)
                    _transientStatusMessage.value = "Thinking..."
                }

                var attempt = 1
                while (attempt <= maxAttempts) {
                    val buffer = StringBuilder()
                    var emittedAnyChunk = false
                    try {
                        attemptLog.add("Tutor stream via $modelName (attempt $attempt/$maxAttempts)")
                        withTimeout(STREAM_TOTAL_TIMEOUT_MS) {
                            coroutineScope {
                                val chunkChannel = Channel<String>(Channel.BUFFERED)
                                val producerJob = launch {
                                    try {
                                        gateway.streamTutorChat(
                                            modelName = modelName,
                                            history = historyContents,
                                            contextualPrompt = contextualPrompt,
                                            attachedBitmap = attachedBitmap
                                        ).collect { chunkText ->
                                            chunkChannel.send(chunkText)
                                        }
                                        chunkChannel.close()
                                    } catch (t: Throwable) {
                                        chunkChannel.close(t)
                                    }
                                }
                                try {
                                    var lastEmitAtMs = 0L
                                    var lastEmittedLen = 0
                                    while (true) {
                                        val waitLimitMs = if (!emittedAnyChunk) {
                                            if (hasNextFallbackModel) PRIMARY_FIRST_CHUNK_TIMEOUT_MS else FINAL_FIRST_CHUNK_TIMEOUT_MS
                                        } else {
                                            STREAM_CHUNK_IDLE_TIMEOUT_MS
                                        }
                                        val chunkResult = withTimeout(waitLimitMs) {
                                            chunkChannel.receiveCatching()
                                        }
                                        if (chunkResult.isClosed) {
                                            chunkResult.exceptionOrNull()?.let { throw it }
                                            if (buffer.isNotEmpty() && buffer.length != lastEmittedLen) {
                                                emit(buffer.toString())
                                            }
                                            break
                                        }
                                        val chunkText = chunkResult.getOrThrow()
                                        buffer.append(chunkText)
                                        val nowMs = System.currentTimeMillis()
                                        // Always emit the first chunk with 0ms delay, then coalesce rapid micro-chunks (~30fps)
                                        val shouldEmitNow = !emittedAnyChunk ||
                                            (nowMs - lastEmitAtMs >= STREAM_COALESCE_INTERVAL_MS) ||
                                            chunkChannel.isEmpty
                                        emittedAnyChunk = true
                                        _transientStatusMessage.value = null
                                        if (shouldEmitNow && buffer.length != lastEmittedLen) {
                                            emit(buffer.toString())
                                            lastEmitAtMs = nowMs
                                            lastEmittedLen = buffer.length
                                        }
                                    }
                                } finally {
                                    producerJob.cancel()
                                }
                            }
                        }

                        if (buffer.isBlank()) {
                            throw IllegalStateException("AI Tutor returned an empty response.")
                        }

                        val latencyMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                        if (isSecondaryInPlan && modelName == GeminiModels.FALLBACK) {
                            primaryDegradedUntilMs = System.currentTimeMillis() + PRIMARY_COOLDOWN_MS
                        } else if (modelName == GeminiModels.PRIMARY) {
                            primaryDegradedUntilMs = 0L
                        }
                        _activeModelName.value = modelName
                        _transientStatusMessage.value = null
                        _lastDiagnostic.value = AiDiagnosticReport(
                            operationName = "AI Personal Tutor",
                            testedModel = modelPlan.first().first,
                            activeModelAfterRun = modelName,
                            usedFallbackModel = usingFallbackModel,
                            fallbackModelName = if (usingFallbackModel) modelName else null,
                            connectionStatus = AiConnectionStatus.CONNECTED,
                            httpStatusSummary = "200 OK",
                            sdkExceptionType = "None",
                            firebaseErrorCode = "OK",
                            responsePreview = sanitizeSensitiveDetails(buffer.toString().take(240)),
                            attemptLog = attemptLog.toList(),
                            latencyMs = latencyMs,
                            appCheckSnapshot = getAppCheckStatusSnapshot(appContext)
                        )
                        succeeded = true
                        break
                    } catch (e: CancellationException) {
                        if (e !is TimeoutCancellationException) {
                            _transientStatusMessage.value = null
                            throw e
                        }
                        lastError = e
                        lastClassified = classifyAiThrowable(e, BuildConfig.DEBUG)
                        attemptLog.add("$modelName attempt $attempt timed out (emittedAny=$emittedAnyChunk).")
                        if (emittedAnyChunk) {
                            abortedAfterPartialStream = true
                        }
                        break
                    } catch (e: Throwable) {
                        lastError = e
                        val classified = classifyAiThrowable(e, BuildConfig.DEBUG)
                        lastClassified = classified
                        attemptLog.add(
                            "$modelName attempt $attempt failed -> ${classified.httpStatusSummary} " +
                                "[${classified.sdkExceptionType}]: ${classified.technicalDetails}"
                        )
                        safeLogError("AI Tutor attempt failed on $modelName ($attempt/$maxAttempts)", e)

                        if (!emittedAnyChunk && tryRecoverAppCheckOn403(classified, appCheckRecoveredOnce, attemptLog)) {
                            appCheckRecoveredOnce = true
                            continue
                        }

                        if (emittedAnyChunk) {
                            abortedAfterPartialStream = true
                            break
                        }
                        if (!classified.isTransientRetryable) {
                            break
                        }
                        if (attempt < maxAttempts) {
                            val delayMs = retryConfig.delayForRetryAttempt(attempt - 1)
                            attemptLog.add("Temporary failure (${classified.httpStatusSummary}): retrying in ${delayMs}ms...")
                            _transientStatusMessage.value = "Retrying..."
                            delay(delayMs)
                        }
                    }
                    attempt++
                }

                // If streaming failed on SSE framing (e.g., JsonDecodingException / UnknownException) without emitting chunks,
                // try unary chat.sendMessage() on the responsive model before giving up.
                if (!succeeded && !abortedAfterPartialStream &&
                    lastClassified?.status == AiConnectionStatus.OTHER_ERROR &&
                    lastClassified.isTransientRetryable
                ) {
                    try {
                        attemptLog.add("Retrying $modelName via unary chat fallback due to stream framing error...")
                        _transientStatusMessage.value = "Thinking..."
                        val unaryText = withTimeout(STREAM_TOTAL_TIMEOUT_MS) {
                            gateway.runTutorChatUnary(
                                modelName = modelName,
                                history = historyContents,
                                contextualPrompt = contextualPrompt,
                                attachedBitmap = attachedBitmap
                            )
                        }
                        if (unaryText.isNotBlank()) {
                            emit(unaryText)
                            val latencyMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                            if (isSecondaryInPlan && modelName == GeminiModels.FALLBACK) {
                                primaryDegradedUntilMs = System.currentTimeMillis() + PRIMARY_COOLDOWN_MS
                            } else if (modelName == GeminiModels.PRIMARY) {
                                primaryDegradedUntilMs = 0L
                            }
                            _activeModelName.value = modelName
                            _transientStatusMessage.value = null
                            _lastDiagnostic.value = AiDiagnosticReport(
                                operationName = "AI Personal Tutor",
                                testedModel = modelPlan.first().first,
                                activeModelAfterRun = modelName,
                                usedFallbackModel = usingFallbackModel,
                                fallbackModelName = if (usingFallbackModel) modelName else null,
                                connectionStatus = AiConnectionStatus.CONNECTED,
                                httpStatusSummary = "200 OK",
                                sdkExceptionType = "None",
                                firebaseErrorCode = "OK",
                                responsePreview = sanitizeSensitiveDetails(unaryText.take(240)),
                                attemptLog = attemptLog.toList(),
                                latencyMs = latencyMs,
                                appCheckSnapshot = getAppCheckStatusSnapshot(appContext)
                            )
                            succeeded = true
                        }
                    } catch (unaryErr: CancellationException) {
                        if (unaryErr !is TimeoutCancellationException) throw unaryErr
                        lastError = unaryErr
                        lastClassified = classifyAiThrowable(unaryErr, BuildConfig.DEBUG)
                    } catch (unaryErr: Throwable) {
                        lastError = unaryErr
                        val unaryClassified = classifyAiThrowable(unaryErr, BuildConfig.DEBUG)
                        lastClassified = unaryClassified
                        attemptLog.add("Unary chat fallback on $modelName failed: ${unaryClassified.httpStatusSummary}")
                    }
                }

                if (succeeded || abortedAfterPartialStream || lastClassified?.shouldFallbackModel != true) break
            }
        } catch (e: CancellationException) {
            _transientStatusMessage.value = null
            throw e
        } catch (e: Throwable) {
            lastError = e
            lastClassified = classifyAiThrowable(e, BuildConfig.DEBUG)
            safeLogError("AI Tutor preflight failed", e)
        } finally {
            _transientStatusMessage.value = null
        }

        if (!succeeded) {
            val classified = lastClassified ?: classifyAiThrowable(
                lastError ?: IllegalStateException("AI Tutor request failed."),
                BuildConfig.DEBUG
            )
            val latencyMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            _lastDiagnostic.value = AiDiagnosticReport(
                operationName = "AI Personal Tutor",
                testedModel = modelPlan.first().first,
                activeModelAfterRun = _activeModelName.value,
                usedFallbackModel = attemptLog.any { it.contains(GeminiModels.FALLBACK) },
                fallbackModelName = if (attemptLog.any { it.contains(GeminiModels.FALLBACK) }) GeminiModels.FALLBACK else null,
                connectionStatus = classified.status,
                httpStatusSummary = classified.httpStatusSummary,
                sdkExceptionType = classified.sdkExceptionType,
                firebaseErrorCode = classified.firebaseErrorCode,
                responsePreview = null,
                errorDetails = classified.userFriendlyMessage,
                attemptLog = attemptLog.toList(),
                latencyMs = latencyMs,
                appCheckSnapshot = getAppCheckStatusSnapshot(appContext)
            )
            val cause = lastError
            if (cause is TimeoutCancellationException) {
                throw cause
            }
            throw IllegalStateException(friendlyTutorErrorMessage(classified), cause)
        }
    }

    suspend fun generateDynamicMcqs(
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        subjectId: String,
        subjectName: String,
        chapterId: String,
        chapterTitle: String,
        count: Int = 10,
        difficulty: DifficultyLevel = DifficultyLevel.MEDIUM,
        excludeQuestions: List<String> = emptyList(),
        onProgress: (generatedCount: Int, targetCount: Int) -> Unit = { _, _ -> }
    ): Result<List<McqQuestion>> {
        val startedAt = System.currentTimeMillis()
        val attemptLog = mutableListOf<String>()

        return try {
            if (appContext != null) requireFirebaseApp()
            verifyAppCheckBeforeInference(attemptLog)

            val targetCount = count.coerceIn(5, 50)
            val collected = mutableListOf<McqQuestion>()
            val seenStems = mutableSetOf<String>()
            excludeQuestions.forEach { stem ->
                val norm = stem.lowercase().replace(Regex("[^a-z0-9]"), "")
                if (norm.isNotBlank()) seenStems.add(norm)
            }
            val maxBatches = ((targetCount + BATCH_SIZE - 1) / BATCH_SIZE) + 2
            var batchNum = 0
            var usedModel = GeminiModels.PRIMARY
            var usedFallback = false

            while (collected.size < targetCount && batchNum < maxBatches) {
                batchNum++
                val remaining = targetCount - collected.size
                val requestCount = minOf(BATCH_SIZE, remaining)
                val allExistingStems = (excludeQuestions + collected.map { it.question }).takeLast(25)
                val avoidSection = if (allExistingStems.isNotEmpty()) {
                    val recentStems = allExistingStems.joinToString("\n") { "- $it" }
                    "\nDo NOT repeat or rephrase any of these previously asked questions:\n$recentStems"
                } else {
                    ""
                }

                val prompt = """
                    Generate $requestCount fresh, non-overlapping BISE Larkana & Sindh Textbook Board (STBB) Multiple Choice Questions (MCQs).
                    Class: ${classLevel.title} (${classLevel.subtitle})
                    Academic Group: ${academicGroup.title}
                    Subject: $subjectName
                    Chapter/Topic: $chapterTitle
                    Difficulty Level: ${difficulty.label} — ${difficulty.promptGuidance}

                    Strict Accuracy & Formatting Requirements:
                    - Align strictly with the official STBB syllabus for ${classLevel.title} $subjectName.
                    - Mix conceptual, formula/numerical, equation, and board Section A style questions matching the ${difficulty.label} difficulty level.
                    - Verify every numerical calculation, sign, SI unit, and balanced chemical/math equation twice BEFORE choosing correctIndex.
                    - Every question MUST have exactly 4 distinct options (no duplicate choices, no blank choices).
                    - correctIndex MUST be the exact 0-based index (0, 1, 2, or 3) matching the single mathematically/scientifically right option.
                    - Include a clear 1–3 sentence explanation showing the verified rule, calculation, or textbook principle.
                    $avoidSection
                """.trimIndent()

                val batchResult = executeUnaryWithRetryAndFallback(
                    operationLabel = "MCQ Batch #$batchNum",
                    attemptLog = attemptLog
                ) { modelName ->
                    gateway.generateMcqJson(modelName, prompt)
                }

                usedModel = batchResult.modelUsed
                if (batchResult.usedFallback) usedFallback = true

                val parsed = parseMcqBatch(
                    jsonText = batchResult.value,
                    subjectId = subjectId,
                    chapterId = chapterId,
                    batchSeed = batchNum
                )

                for (q in parsed) {
                    val normalized = q.question.lowercase().replace(Regex("[^a-z0-9]"), "")
                    if (normalized.isNotBlank() && seenStems.add(normalized)) {
                        collected.add(q)
                        if (collected.size >= targetCount) break
                    }
                }
                onProgress(collected.size.coerceAtMost(targetCount), targetCount)
            }

            if (collected.isEmpty()) {
                Result.failure(IllegalStateException("No valid MCQs were parsed from AI response."))
            } else {
                _activeModelName.value = usedModel
                _lastDiagnostic.value = AiDiagnosticReport(
                    operationName = "AI MCQ Generator",
                    testedModel = GeminiModels.PRIMARY,
                    activeModelAfterRun = usedModel,
                    usedFallbackModel = usedFallback || usedModel == GeminiModels.FALLBACK,
                    fallbackModelName = if (usedFallback || usedModel == GeminiModels.FALLBACK) GeminiModels.FALLBACK else null,
                    connectionStatus = AiConnectionStatus.CONNECTED,
                    httpStatusSummary = "200 OK",
                    sdkExceptionType = "None",
                    firebaseErrorCode = "OK",
                    responsePreview = "Generated ${collected.take(targetCount).size} STBB MCQs for $subjectName",
                    attemptLog = attemptLog.toList(),
                    latencyMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L),
                    appCheckSnapshot = getAppCheckStatusSnapshot(appContext)
                )
                Result.success(collected.take(targetCount))
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            val classified = classifyAiThrowable(e, BuildConfig.DEBUG)
            _lastDiagnostic.value = AiDiagnosticReport(
                operationName = "AI MCQ Generator",
                testedModel = GeminiModels.PRIMARY,
                activeModelAfterRun = _activeModelName.value,
                usedFallbackModel = false,
                connectionStatus = classified.status,
                httpStatusSummary = classified.httpStatusSummary,
                sdkExceptionType = classified.sdkExceptionType,
                firebaseErrorCode = classified.firebaseErrorCode,
                errorDetails = classified.userFriendlyMessage,
                attemptLog = attemptLog.toList(),
                latencyMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L),
                appCheckSnapshot = getAppCheckStatusSnapshot(appContext)
            )
            safeLogError("AI MCQ generation timed out", e)
            Result.failure(IllegalStateException(classified.userFriendlyMessage, e))
        } catch (e: Exception) {
            val classified = classifyAiThrowable(e, BuildConfig.DEBUG)
            _lastDiagnostic.value = AiDiagnosticReport(
                operationName = "AI MCQ Generator",
                testedModel = GeminiModels.PRIMARY,
                activeModelAfterRun = _activeModelName.value,
                usedFallbackModel = attemptLog.any { it.contains(GeminiModels.FALLBACK) },
                fallbackModelName = if (attemptLog.any { it.contains(GeminiModels.FALLBACK) }) GeminiModels.FALLBACK else null,
                connectionStatus = classified.status,
                httpStatusSummary = classified.httpStatusSummary,
                sdkExceptionType = classified.sdkExceptionType,
                firebaseErrorCode = classified.firebaseErrorCode,
                errorDetails = classified.userFriendlyMessage,
                attemptLog = attemptLog.toList(),
                latencyMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L),
                appCheckSnapshot = getAppCheckStatusSnapshot(appContext)
            )
            safeLogError("AI MCQ generation failed", e)
            Result.failure(IllegalStateException(classified.userFriendlyMessage, e))
        } finally {
            _transientStatusMessage.value = null
        }
    }

    /**
     * Opens a genuine real-time bidirectional audio WebSocket session with the AI Voice Teacher,
     * falling back cleanly between live-capable routes if needed.
     */
    @OptIn(PublicPreviewAPI::class)
    suspend fun openLiveVoiceSession(
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        preferredLanguage: PreferredLanguage,
        voiceGender: VoiceGender = VoiceGender.FEMALE
    ): Result<LiveSession> {
        val attemptLog = mutableListOf<String>()
        return try {
            if (appContext != null) requireFirebaseApp()
            verifyAppCheckBeforeInference(attemptLog)

            val liveGateway = gateway as? FirebaseAiModelGateway
                ?: return Result.failure(IllegalStateException("Real-time voice call is not available in this mode."))

            var lastError: Throwable? = null
            var appCheckRecoveredOnce = false

            for (liveModelName in GeminiModels.supportedLiveModels) {
                var attemptsRemaining = 2
                while (attemptsRemaining > 0) {
                    attemptsRemaining--
                    try {
                        val liveModel = liveGateway.createLiveVoiceModel(
                            modelName = liveModelName,
                            classLevel = classLevel,
                            academicGroup = academicGroup,
                            preferredLanguage = preferredLanguage,
                            voiceGender = voiceGender
                        )
                        val session = withTimeout(LIVE_CONNECT_TIMEOUT_MS) {
                            liveModel.connect()
                        }
                        return Result.success(session)
                    } catch (e: CancellationException) {
                        if (e !is TimeoutCancellationException) throw e
                        lastError = e
                        break
                    } catch (e: Throwable) {
                        lastError = e
                        val classified = classifyAiThrowable(e, BuildConfig.DEBUG)
                        safeLogError("Live voice connect attempt failed on $liveModelName", e)
                        if (tryRecoverAppCheckOn403(classified, appCheckRecoveredOnce, attemptLog)) {
                            appCheckRecoveredOnce = true
                            continue
                        }
                        break
                    }
                }
            }

            Result.failure(
                IllegalStateException(
                    sanitizeErrorForStudent(lastError, "Unable to connect live voice call. Please try again."),
                    lastError
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            safeLogError("Live voice setup failed", e)
            Result.failure(
                IllegalStateException(
                    sanitizeErrorForStudent(e, "Unable to connect live voice call. Please check your internet."),
                    e
                )
            )
        }
    }

    fun streamVoiceTeacherReply(
        priorHistory: List<TutorChatMessage>,
        userSpeechText: String,
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        preferredLanguage: PreferredLanguage
    ): Flow<String> {
        val voicePrompt = buildString {
            append("Respond warmly and naturally in 2–4 crisp spoken sentences suitable for voice playback (no markdown bullets, headings, bold markers, or emojis). ")
            append("Student said: \"")
            append(userSpeechText.trim())
            append("\"")
        }
        return streamTutorReply(
            priorHistory = priorHistory,
            userPrompt = voicePrompt,
            classLevel = classLevel,
            academicGroup = academicGroup,
            preferredLanguage = preferredLanguage
        )
    }

    suspend fun generateVoiceTeacherReply(
        priorHistory: List<TutorChatMessage>,
        userSpeechText: String,
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        preferredLanguage: PreferredLanguage
    ): Result<String> {
        val attemptLog = mutableListOf<String>()
        return try {
            if (appContext != null) requireFirebaseApp()
            verifyAppCheckBeforeInference(attemptLog)

            val recentDialogue = priorHistory
                .filter { it.text.isNotBlank() && !it.isStreaming }
                .takeLast(8)
                .joinToString("\n") { msg ->
                    "${if (msg.isUser) "Student" else "Teacher"}: ${msg.text.trim()}"
                }
            val langLabel = when (preferredLanguage) {
                PreferredLanguage.ENGLISH -> "English"
                PreferredLanguage.URDU -> "Urdu"
                PreferredLanguage.ROMAN_URDU -> "Roman Urdu"
            }
            val prompt = buildString {
                appendLine("Student Profile: ${classLevel.title}, ${academicGroup.title}, Preferred spoken language: $langLabel.")
                appendLine("Respond warmly and naturally in 2–4 crisp spoken sentences suitable for voice playback (no markdown bullets, headings, or emojis).")
                if (recentDialogue.isNotBlank()) {
                    appendLine("\nRecent conversation:\n$recentDialogue")
                }
                appendLine("\nStudent just said: \"$userSpeechText\"")
            }
            val exec = executeUnaryWithRetryAndFallback(
                operationLabel = "Talk to AI Teacher",
                attemptLog = attemptLog
            ) { modelName ->
                gateway.runVoiceTeacherPrompt(modelName, prompt)
            }
            _activeModelName.value = exec.modelUsed
            val cleaned = exec.value
                .replace(Regex("[*#`_]"), "")
                .trim()
            if (cleaned.isBlank()) {
                Result.failure(IllegalStateException("AI Teacher returned an empty voice reply."))
            } else {
                Result.success(cleaned)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val classified = classifyAiThrowable(e, BuildConfig.DEBUG)
            safeLogError("Voice teacher reply failed", e)
            Result.failure(IllegalStateException(classified.userFriendlyMessage, e))
        } finally {
            _transientStatusMessage.value = null
        }
    }

    /**
     * Sends strictly extracted board result text (never invented data) to Firebase AI Logic
     * to produce student-friendly explanation, strengths, areas to improve, and next steps.
     * Falls back cleanly to deterministic verified parsing if offline or AI call fails.
     */
    suspend fun analyzeExtractedBoardResult(
        extractedText: String,
        classLevel: ClassLevel,
        academicGroup: AcademicGroup,
        studentName: String,
        studentPhotoUrl: String? = null
    ): AiResultAnalysisOutput {
        val parsed = BoardResultTextExtractor.parseVerifiedFields(
            rawText = extractedText,
            studentName = studentName,
            studentPhotoUrl = studentPhotoUrl
        )
        if (parsed.extractionFailed) return parsed

        val attemptLog = mutableListOf<String>()
        return try {
            if (appContext != null) requireFirebaseApp()
            verifyAppCheckBeforeInference(attemptLog)
            val prompt = BoardResultTextExtractor.buildVerifiedPromptContext(
                parsed = parsed,
                classLevel = classLevel,
                academicGroup = academicGroup
            )
            val exec = executeUnaryWithRetryAndFallback(
                operationLabel = "Smart Result Analyzer",
                attemptLog = attemptLog
            ) { modelName ->
                gateway.generateResultAnalysisJson(modelName, prompt)
            }
            _activeModelName.value = exec.modelUsed
            val root = JSONObject(exec.value)
            val explanation = root.optString("explanation", "").trim().ifBlank { parsed.explanation }
            val strengths = buildList {
                val arr = root.optJSONArray("strengths")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optString(i, "").trim().takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }.take(3)
            val areas = buildList {
                val arr = root.optJSONArray("areasToImprove")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optString(i, "").trim().takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }.take(3)
            val nextSteps = buildList {
                val arr = root.optJSONArray("nextSteps")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optString(i, "").trim().takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }.take(3).ifEmpty { parsed.nextSteps }

            parsed.copy(
                explanation = explanation,
                strengths = strengths,
                areasToImprove = areas,
                nextSteps = nextSteps,
                usedAiSummary = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            safeLogError("AI result analysis fallback to verified summary", e)
            parsed.copy(usedAiSummary = false)
        } finally {
            _transientStatusMessage.value = null
        }
    }

    suspend fun evaluateEnglishTeacherTurn(
        recentTurnsSummary: String,
        studentReply: String,
        classLevel: ClassLevel,
        englishLevel: EnglishLevel,
        topicFocus: EnglishTopicFocus,
        turnNumber: Int
    ): Result<EnglishTeacherTurnResult> {
        val attemptLog = mutableListOf<String>()
        return try {
            if (appContext != null) requireFirebaseApp()
            verifyAppCheckBeforeInference(attemptLog)

            val prompt = """
                You are an encouraging English Speaking & Grammar Teacher for a ${classLevel.title} Pakistani student.
                Student English Level: ${englishLevel.label} (${englishLevel.description})
                Topic Focus: ${topicFocus.label}
                Conversation Turn Number: $turnNumber (gradually increase sentence complexity as turnNumber grows)

                Previous dialogue summary:
                ${recentTurnsSummary.ifBlank { "Starting first lesson turn." }}

                Student's latest sentence/reply:
                "$studentReply"

                Instructions:
                1. Praise effort genuinely in `encouragement` (1 short sentence).
                2. Check grammar, verb tense, subject-verb agreement, prepositions, articles, and natural phrasing.
                3. Set `hasMistakes` accurately: false if grammatically correct and natural; true if any error exists.
                4. Provide `correctedSentence` (clean corrected version or polished phrasing).
                5. Provide `explanation` explaining simply why the correction is right (or why their sentence worked well).
                6. Provide 2 short relatable `examples` appropriate for a Pakistani student.
                7. Ask EXACTLY ONE clear engaging `nextQuestion` matching ${topicFocus.label} and slightly increasing challenge from turn $turnNumber.
            """.trimIndent()

            val exec = executeUnaryWithRetryAndFallback(
                operationLabel = "English Teacher Turn",
                attemptLog = attemptLog
            ) { modelName ->
                gateway.generateEnglishTeacherJson(modelName, prompt)
            }
            _activeModelName.value = exec.modelUsed
            Result.success(parseEnglishTeacherTurn(exec.value, topicFocus))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val classified = classifyAiThrowable(e, BuildConfig.DEBUG)
            safeLogError("English teacher evaluation failed", e)
            Result.failure(IllegalStateException(classified.userFriendlyMessage, e))
        } finally {
            _transientStatusMessage.value = null
        }
    }

    internal fun parseEnglishTeacherTurn(
        jsonText: String,
        topicFocus: EnglishTopicFocus
    ): EnglishTeacherTurnResult {
        val obj = JSONObject(jsonText)
        val examplesArr = obj.optJSONArray("examples")
        val examples = if (examplesArr != null) {
            (0 until examplesArr.length()).mapNotNull { idx ->
                examplesArr.optString(idx, "").trim().takeIf { it.isNotBlank() }
            }.take(3)
        } else {
            emptyList()
        }
        return EnglishTeacherTurnResult(
            encouragement = obj.optString("encouragement", "").trim()
                .ifBlank { "Good effort!" },
            hasMistakes = obj.optBoolean("hasMistakes", false),
            correctedSentence = obj.optString("correctedSentence", "").trim(),
            explanation = obj.optString("explanation", "").trim()
                .ifBlank { "Keep practicing complete sentences step by step." },
            examples = examples,
            nextQuestion = obj.optString("nextQuestion", "").trim()
                .ifBlank { topicFocus.starterQuestion },
            nextDifficultyHint = obj.optString("nextDifficultyHint", "").trim()
        )
    }

    private data class RetryExecutionSuccess<T>(
        val value: T,
        val modelUsed: String,
        val usedFallback: Boolean
    )

    private suspend fun <T> executeUnaryWithRetryAndFallback(
        operationLabel: String,
        attemptLog: MutableList<String>,
        block: suspend (modelName: String) -> T
    ): RetryExecutionSuccess<T> {
        val modelPlan = orderedModelPlan()
        var lastError: Throwable? = null
        var lastClassified: ClassifiedAiError? = null
        var appCheckRecoveredOnce = false

        for ((modelIdx, pair) in modelPlan.withIndex()) {
            val (modelName, maxAttempts) = pair
            val isSecondaryInPlan = modelIdx > 0
            val usingFallbackModel = isSecondaryInPlan || modelName == GeminiModels.FALLBACK
            if (isSecondaryInPlan) {
                val previousModel = modelPlan[modelIdx - 1].first
                val reason = if (lastClassified?.status == AiConnectionStatus.TIMEOUT) {
                    "timed out"
                } else {
                    "busy (${lastClassified?.httpStatusSummary ?: "HTTP 503"})"
                }
                val notice = "$previousModel $reason. Switching $operationLabel to $modelName..."
                attemptLog.add(notice)
                _transientStatusMessage.value = "Retrying request..."
            }

            var attempt = 1
            while (attempt <= maxAttempts) {
                try {
                    attemptLog.add("$operationLabel via $modelName (attempt $attempt/$maxAttempts)")
                    val timeoutMs = unaryAttemptTimeoutMs(hasNextFallbackModel = modelIdx < modelPlan.lastIndex)
                    val result = withTimeout(timeoutMs) {
                        block(modelName)
                    }
                    if (isSecondaryInPlan && modelName == GeminiModels.FALLBACK) {
                        primaryDegradedUntilMs = System.currentTimeMillis() + PRIMARY_COOLDOWN_MS
                    } else if (modelName == GeminiModels.PRIMARY) {
                        primaryDegradedUntilMs = 0L
                    }
                    _transientStatusMessage.value = null
                    return RetryExecutionSuccess(result, modelName, usingFallbackModel)
                } catch (e: CancellationException) {
                    if (e !is TimeoutCancellationException) throw e
                    lastError = e
                    lastClassified = classifyAiThrowable(e, BuildConfig.DEBUG)
                    attemptLog.add("$operationLabel on $modelName timed out.")
                    break
                } catch (e: Throwable) {
                    lastError = e
                    val classified = classifyAiThrowable(e, BuildConfig.DEBUG)
                    lastClassified = classified
                    attemptLog.add(
                        "$operationLabel on $modelName attempt $attempt failed -> ${classified.httpStatusSummary} " +
                            "[${classified.sdkExceptionType}]: ${classified.technicalDetails}"
                    )
                    if (tryRecoverAppCheckOn403(classified, appCheckRecoveredOnce, attemptLog)) {
                        appCheckRecoveredOnce = true
                        continue
                    }
                    if (!classified.isTransientRetryable && !classified.shouldFallbackModel) {
                        throw e
                    }
                    if (!classified.isTransientRetryable) {
                        break
                    }
                    if (attempt < maxAttempts) {
                        val delayMs = retryConfig.delayForRetryAttempt(attempt - 1)
                        attemptLog.add("Temporary overload: backing off ${delayMs}ms before retry...")
                        _transientStatusMessage.value = "High demand right now. Retrying (${attempt + 1}/$maxAttempts)..."
                        delay(delayMs)
                    }
                }
                attempt++
            }

            if (lastClassified?.shouldFallbackModel != true) break
        }

        throw (lastError ?: IllegalStateException("$operationLabel failed."))
    }

    private fun parseMcqBatch(
        jsonText: String,
        subjectId: String,
        chapterId: String,
        batchSeed: Int
    ): List<McqQuestion> {
        val root = JSONObject(jsonText)
        val arr = root.getJSONArray("questions")
        val list = mutableListOf<McqQuestion>()
        val timestamp = System.currentTimeMillis()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val stem = obj.optString("question", "").trim()
            val optionsArr = obj.optJSONArray("options") ?: continue
            val rawOptions = (0 until optionsArr.length())
                .map { optionsArr.optString(it, "").trim() }
                .filter { it.isNotBlank() }

            if (stem.isNotBlank() && rawOptions.size >= 4) {
                val options = rawOptions.take(4)
                val correctIdx = obj.optInt("correctIndex", 0).coerceIn(0, 3)
                val explanation = obj.optString("explanation", "").trim()
                    .ifBlank { "Aligned with STBB BISE Larkana curriculum." }

                list.add(
                    McqQuestion(
                        id = "ai_${timestamp}_${batchSeed}_$i",
                        subjectId = subjectId,
                        chapterId = chapterId,
                        question = stem,
                        options = options,
                        correctIndex = correctIdx,
                        explanation = explanation,
                        isAiGenerated = true
                    )
                )
            }
        }
        return list
    }

    private fun safeLogError(message: String, tr: Throwable? = null) {
        runCatching { Log.e(TAG, message, tr) }
    }

    companion object {
        private const val TAG = "GeminiTutorRepo"
        private const val BATCH_SIZE = 10
        private const val PRIMARY_FIRST_CHUNK_TIMEOUT_MS = 15_000L
        private const val FINAL_FIRST_CHUNK_TIMEOUT_MS = 60_000L
        private const val STREAM_CHUNK_IDLE_TIMEOUT_MS = 60_000L
        private const val STREAM_TOTAL_TIMEOUT_MS = 180_000L
        private const val PRIMARY_UNARY_STALL_TIMEOUT_MS = 20_000L
        private const val UNARY_FINAL_TIMEOUT_MS = 90_000L
        private const val LIVE_CONNECT_TIMEOUT_MS = 15_000L
        private const val STREAM_COALESCE_INTERVAL_MS = 33L
        private const val PRIMARY_COOLDOWN_MS = 15 * 60_000L

        private val GREETING_REGEX = Regex(
            "^(hi+|hello+|hey+|aoa|assalam[\\s-]?o[\\s-]?alaikum|salam|good morning|good afternoon|good evening|how are you|kya haal hai|kia hal hai)[!.,?\\s]*$",
            RegexOption.IGNORE_CASE
        )

        private fun friendlyTutorErrorMessage(classified: ClassifiedAiError): String {
            return when (classified.status) {
                AiConnectionStatus.TIMEOUT ->
                    "The response took too long. Please tap Retry."
                AiConnectionStatus.NETWORK_ERROR ->
                    "No internet connection or unstable network. Please check your connection and tap Retry."
                AiConnectionStatus.HTTP_429_QUOTA ->
                    "The AI tutor is receiving many requests right now. Please wait a moment and tap Retry."
                AiConnectionStatus.HTTP_503_HIGH_DEMAND ->
                    "The AI service is busy right now. Please tap Retry in a few seconds."
                AiConnectionStatus.HTTP_401_403_AUTH_APPCHECK ->
                    "Unable to connect to the AI Tutor right now. Please check your internet connection and tap Retry."
                AiConnectionStatus.HTTP_400_BAD_REQUEST ->
                    "Could not process this message. Try rephrasing your question or removing the attachment."
                else ->
                    "Something went wrong while generating a reply. Please tap Retry."
            }
        }

        fun isCasualGreetingPrompt(prompt: String): Boolean {
            val trimmed = prompt.trim()
            return trimmed.length <= 40 && GREETING_REGEX.matches(trimmed)
        }

        fun buildTutorContextualPrompt(
            userPrompt: String,
            classLevel: ClassLevel,
            academicGroup: AcademicGroup,
            preferredLanguage: PreferredLanguage,
            subjectContext: String?,
            hasImageAttachment: Boolean = false
        ): String {
            val languageInstruction = when (preferredLanguage) {
                PreferredLanguage.ENGLISH -> "English"
                PreferredLanguage.URDU -> "Urdu (Nastaliq script, unless user wrote English)"
                PreferredLanguage.ROMAN_URDU -> "Roman Urdu (clear Latin script, unless user asks in English)"
            }
            if (!hasImageAttachment && isCasualGreetingPrompt(userPrompt)) {
                return "[Language: $languageInstruction. Keep reply natural, friendly, and brief (1-2 sentences).]\n$userPrompt"
            }
            val lower = userPrompt.lowercase()
            val wantsShort = listOf("short", "brief", "briefly", "concise", "1 line", "2 lines", "quick answer", "mukhtasar")
                .any { it in lower }
            val lengthHint = if (wantsShort) ", Keep answer brief and concise." else ""
            val subjectNote = subjectContext?.takeIf { it.isNotBlank() }?.let { ", Optional Subject Focus: $it" } ?: ""
            val imageNote = if (hasImageAttachment) ", Image attached: inspect the image carefully and answer clearly." else ""
            return "[Silent Student Context — apply class/curriculum only if the question is academic: ${classLevel.title} (${classLevel.subtitle}), " +
                "Group: ${academicGroup.title}, Language: $languageInstruction$subjectNote$imageNote$lengthHint]\n\n$userPrompt"
        }
    }
}

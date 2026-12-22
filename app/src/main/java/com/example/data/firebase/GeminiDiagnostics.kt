package com.example.data.firebase

import com.example.BuildConfig
import com.google.firebase.ai.type.APINotConfiguredException
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.InvalidLocationException
import com.google.firebase.ai.type.PermissionMissingException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.ai.type.UnsupportedUserLocationException
import kotlinx.coroutines.TimeoutCancellationException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

object GeminiModels {
    const val PRIMARY = "gemini-4-hydrogen"
    const val FALLBACK = "gemini-3.5-flash-lite"
    const val LIVE_PRIMARY = "gemini-4-live"
    const val LIVE_FALLBACK = "gemini-3.8-live"

    val supportedModels: List<String> = listOf(PRIMARY, FALLBACK)
    val supportedLiveModels: List<String> = listOf(LIVE_PRIMARY, LIVE_FALLBACK)
}

enum class AiConnectionStatus(val label: String) {
    UNTESTED("Not Tested Yet"),
    CONNECTED("Connected (HTTP 200 OK)"),
    HTTP_503_HIGH_DEMAND("HTTP 503 • Model High Demand"),
    HTTP_429_QUOTA("HTTP 429 • Quota / Rate Limit"),
    HTTP_400_BAD_REQUEST("HTTP 400 • Invalid Model or Request"),
    HTTP_401_403_AUTH_APPCHECK("HTTP 401/403 • Auth, Permissions, or App Check"),
    TIMEOUT("Request Timed Out"),
    NETWORK_ERROR("Network Connection Error"),
    OTHER_ERROR("AI Service Error")
}

data class RetryBackoffConfig(
    val primaryMaxAttempts: Int = 2,
    val fallbackMaxAttempts: Int = 2,
    val initialDelayMs: Long = 1_000L,
    val backoffMultiplier: Double = 2.0,
    val maxDelayMs: Long = 4_000L
) {
    fun delayForRetryAttempt(retryIndex: Int): Long {
        if (initialDelayMs <= 0L) return 0L
        var delay = initialDelayMs.toDouble()
        repeat(retryIndex.coerceAtLeast(0)) {
            delay *= backoffMultiplier
        }
        return delay.toLong().coerceAtMost(maxDelayMs)
    }
}

data class ClassifiedAiError(
    val status: AiConnectionStatus,
    val httpStatusSummary: String,
    val sdkExceptionType: String,
    val firebaseErrorCode: String,
    val userFriendlyMessage: String,
    val technicalDetails: String,
    val isRetryable503: Boolean,
    val shouldFallbackModel: Boolean = isRetryable503,
    val isTransientRetryable: Boolean = isRetryable503
)

data class AiDiagnosticReport(
    val timestampMs: Long = System.currentTimeMillis(),
    val operationName: String,
    val testedModel: String,
    val activeModelAfterRun: String,
    val usedFallbackModel: Boolean,
    val fallbackModelName: String? = null,
    val connectionStatus: AiConnectionStatus,
    val httpStatusSummary: String,
    val sdkExceptionType: String,
    val firebaseErrorCode: String,
    val responsePreview: String? = null,
    val errorDetails: String = "",
    val attemptLog: List<String> = emptyList(),
    val latencyMs: Long = 0L,
    val appCheckSnapshot: AppCheckStatusSnapshot? = null
)

private val GOOGLE_API_KEY_REGEX = Regex("AIza[0-9A-Za-z_\\-]{20,}")
private val QUERY_KEY_PARAM_REGEX = Regex("([?&]key=)[^&\\s\"']+", RegexOption.IGNORE_CASE)
private val BEARER_TOKEN_REGEX = Regex("(?i)(bearer\\s+|ya29\\.)[0-9A-Za-z.\\-_]+")
private val APPCHECK_HEADER_REGEX = Regex("(?i)(X-Firebase-AppCheck\\s*[:=]\\s*)\\S+")

/**
 * Strips any accidental API keys or auth/App Check tokens from diagnostic output before logging or displaying.
 */
fun sanitizeSensitiveDetails(raw: String): String {
    return raw
        .replace(GOOGLE_API_KEY_REGEX, "[REDACTED_API_KEY]")
        .replace(QUERY_KEY_PARAM_REGEX, "$1[REDACTED_API_KEY]")
        .replace(BEARER_TOKEN_REGEX, "[REDACTED_TOKEN]")
        .replace(APPCHECK_HEADER_REGEX, "$1[REDACTED_APPCHECK_TOKEN]")
}

private val TECHNICAL_LEAK_REGEX = Regex(
    "(?i)(firebase|firestore|app\\s*check|appcheck|api[\\s_]?key|vertex|googleapis|google-services|" +
        "gemini-[0-9a-z.\\-]+|http\\s*\\d{3}|\\b(?:400|401|403|404|408|429|500|502|503|504)\\b|" +
        "grpc|permission_denied|unauthenticated|resource_exhausted|deadline_exceeded|" +
        "unavailable|invalid_argument|attestation|playintegrity|recaptcha|ktor|websocket|" +
        "jsondecoding|exception|com\\.example\\.|com\\.google\\.)"
)

/**
 * Guarantees student-facing error strings never expose Firebase, API keys, model IDs,
 * HTTP status codes, App Check, or developer stack diagnostics.
 */
fun sanitizeErrorForStudent(error: Throwable?, fallbackMessage: String): String {
    if (error == null) return fallbackMessage

    val chain = generateSequence(error) { it.cause }.take(8).toList()
    val rawMessage = error.localizedMessage?.trim().orEmpty()
    val isGenericNet = chain.any {
        it is UnknownHostException || it is ConnectException || it is IOException
    }
    val isTimeout = chain.any {
        it is TimeoutCancellationException || it is RequestTimeoutException || it is SocketTimeoutException
    }

    if (isTimeout) {
        return "The connection took too long. Please check your internet and try again."
    }
    if (isGenericNet) {
        return "No internet connection or unstable network. Please check your Wi-Fi or mobile data and try again."
    }

    if (chain.any { it is FirebaseAIException || it is AppCheckAttestationException }) {
        return classifyAiThrowable(error, isDebugBuild = false).userFriendlyMessage
    }

    if (rawMessage.isBlank() || TECHNICAL_LEAK_REGEX.containsMatchIn(rawMessage)) {
        return if (TECHNICAL_LEAK_REGEX.containsMatchIn(fallbackMessage)) {
            "Unable to complete request right now. Please try again."
        } else {
            fallbackMessage
        }
    }

    return sanitizeSensitiveDetails(rawMessage)
}

fun classifyAiThrowable(
    error: Throwable,
    isDebugBuild: Boolean = BuildConfig.DEBUG
): ClassifiedAiError {
    val chain = generateSequence(error) { it.cause }.take(10).toList()
    val rawDetails = chain
        .mapNotNull { t ->
            val msg = t.localizedMessage ?: t.message
            msg?.trim()?.takeIf { it.isNotBlank() }
        }
        .distinct()
        .joinToString(" | ")
        .ifBlank { error::class.simpleName ?: "Unknown AI failure" }

    val safeDetails = sanitizeSensitiveDetails(rawDetails)
    val typeNames = chain.mapNotNull { it::class.simpleName }.joinToString(" -> ")
    val primaryAiException = chain.filterIsInstance<FirebaseAIException>().firstOrNull() ?: error
    val sdkType = primaryAiException::class.simpleName ?: error::class.simpleName ?: "Exception"

    val hasTimeout = chain.any {
        it is TimeoutCancellationException ||
            it is RequestTimeoutException ||
            it is SocketTimeoutException
    }
    val hasNetwork = chain.any {
        it is UnknownHostException || it is ConnectException || (it is IOException && !hasTimeout)
    } || safeDetails.contains("Unable to resolve host", ignoreCase = true) ||
        safeDetails.contains("Failed to connect", ignoreCase = true) ||
        safeDetails.contains("Network is unreachable", ignoreCase = true)

    val mentions503Overload = safeDetails.contains("experiencing high demand", ignoreCase = true) ||
        safeDetails.contains("503", ignoreCase = true) ||
        safeDetails.contains("UNAVAILABLE", ignoreCase = true) ||
        safeDetails.contains("overloaded", ignoreCase = true) ||
        safeDetails.contains("try again later", ignoreCase = true) ||
        safeDetails.contains("Service Unavailable", ignoreCase = true)

    val mentions429Quota = primaryAiException is QuotaExceededException ||
        safeDetails.contains("429", ignoreCase = true) ||
        safeDetails.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
        safeDetails.contains("quota", ignoreCase = true) ||
        safeDetails.contains("rate limit", ignoreCase = true)

    val mentionsAuthOrAppCheck = primaryAiException is InvalidAPIKeyException ||
        primaryAiException is PermissionMissingException ||
        primaryAiException is ServiceDisabledException ||
        primaryAiException is APINotConfiguredException ||
        chain.any { it is AppCheckAttestationException } ||
        safeDetails.contains("App Check", ignoreCase = true) ||
        safeDetails.contains("AppCheck", ignoreCase = true) ||
        safeDetails.contains("attestation", ignoreCase = true) ||
        safeDetails.contains("403", ignoreCase = true) ||
        safeDetails.contains("401", ignoreCase = true) ||
        safeDetails.contains("PERMISSION_DENIED", ignoreCase = true) ||
        safeDetails.contains("UNAUTHENTICATED", ignoreCase = true) ||
        safeDetails.contains("API_KEY", ignoreCase = true) ||
        safeDetails.contains("API key", ignoreCase = true) ||
        safeDetails.contains("firebasevertexai", ignoreCase = true) ||
        safeDetails.contains("genai config not found", ignoreCase = true)

    val mentions400BadRequest = primaryAiException is PromptBlockedException ||
        primaryAiException is ContentBlockedException ||
        primaryAiException is ResponseStoppedException ||
        primaryAiException is SerializationException ||
        primaryAiException is UnsupportedUserLocationException ||
        primaryAiException is InvalidLocationException ||
        safeDetails.contains("400", ignoreCase = true) ||
        safeDetails.contains("INVALID_ARGUMENT", ignoreCase = true) ||
        safeDetails.contains("is not found for API version", ignoreCase = true) ||
        safeDetails.contains("not supported for generateContent", ignoreCase = true) ||
        safeDetails.contains("404", ignoreCase = true)

    return when {
        hasTimeout -> ClassifiedAiError(
            status = AiConnectionStatus.TIMEOUT,
            httpStatusSummary = "408 / Client Timeout",
            sdkExceptionType = sdkType,
            firebaseErrorCode = "DEADLINE_EXCEEDED / TIMEOUT",
            userFriendlyMessage = "The response took too long. Please check your internet connection and tap Retry.",
            technicalDetails = "$typeNames: $safeDetails",
            isRetryable503 = false,
            shouldFallbackModel = true,
            isTransientRetryable = true
        )
        hasNetwork -> ClassifiedAiError(
            status = AiConnectionStatus.NETWORK_ERROR,
            httpStatusSummary = "No HTTP Response (Network Error)",
            sdkExceptionType = sdkType,
            firebaseErrorCode = "NETWORK_UNREACHABLE",
            userFriendlyMessage = "No internet connection or unstable network. Please check your Wi-Fi or mobile data and tap Retry.",
            technicalDetails = "$typeNames: $safeDetails",
            isRetryable503 = false,
            shouldFallbackModel = false,
            isTransientRetryable = true
        )
        mentionsAuthOrAppCheck -> {
            val isClientTokenFailure = chain.any { it is AppCheckAttestationException }
            val code = when {
                isClientTokenFailure -> "APP_CHECK_TOKEN_FAILED (Client)"
                primaryAiException is InvalidAPIKeyException -> "API_KEY_INVALID (400/403)"
                primaryAiException is ServiceDisabledException -> "SERVICE_DISABLED (403)"
                primaryAiException is APINotConfiguredException -> "API_NOT_CONFIGURED (403/404)"
                primaryAiException is PermissionMissingException -> "PERMISSION_DENIED (403)"
                else -> "UNAUTHENTICATED / PERMISSION_DENIED (401/403)"
            }
            val httpSummary = when {
                isClientTokenFailure -> "App Check Client Error (Before HTTP)"
                safeDetails.contains("401") || safeDetails.contains("UNAUTHENTICATED", ignoreCase = true) -> "401 Unauthorized"
                else -> "403 Forbidden"
            }
            ClassifiedAiError(
                status = AiConnectionStatus.HTTP_401_403_AUTH_APPCHECK,
                httpStatusSummary = httpSummary,
                sdkExceptionType = sdkType,
                firebaseErrorCode = code,
                userFriendlyMessage = "Unable to connect to the AI service right now. Please check your internet connection and tap Retry.",
                technicalDetails = "$typeNames: $safeDetails",
                isRetryable503 = false,
                shouldFallbackModel = false,
                isTransientRetryable = false
            )
        }
        mentions429Quota -> ClassifiedAiError(
            status = AiConnectionStatus.HTTP_429_QUOTA,
            httpStatusSummary = "429 Too Many Requests",
            sdkExceptionType = sdkType,
            firebaseErrorCode = "RESOURCE_EXHAUSTED (429)",
            userFriendlyMessage = "Too many requests right now. Please wait a few seconds and tap Retry.",
            technicalDetails = "$typeNames: $safeDetails",
            isRetryable503 = false,
            shouldFallbackModel = true,
            isTransientRetryable = false
        )
        mentions400BadRequest -> ClassifiedAiError(
            status = AiConnectionStatus.HTTP_400_BAD_REQUEST,
            httpStatusSummary = if (safeDetails.contains("404")) "404 Not Found (Model/Endpoint)" else "400 Bad Request",
            sdkExceptionType = sdkType,
            firebaseErrorCode = when (primaryAiException) {
                is PromptBlockedException -> "PROMPT_BLOCKED"
                is ContentBlockedException -> "CONTENT_BLOCKED"
                is ResponseStoppedException -> "RESPONSE_STOPPED"
                is UnsupportedUserLocationException -> "UNSUPPORTED_LOCATION"
                is InvalidLocationException -> "INVALID_LOCATION"
                else -> "INVALID_ARGUMENT (400)"
            },
            userFriendlyMessage = "Could not process this request. Please try rephrasing your question or removing any attachment.",
            technicalDetails = "$typeNames: $safeDetails",
            isRetryable503 = false,
            shouldFallbackModel = false,
            isTransientRetryable = false
        )
        mentions503Overload || primaryAiException is ServerException -> ClassifiedAiError(
            status = AiConnectionStatus.HTTP_503_HIGH_DEMAND,
            httpStatusSummary = "503 Service Unavailable (Backend Model Capacity)",
            sdkExceptionType = sdkType,
            firebaseErrorCode = "UNAVAILABLE / 503 (ServerException)",
            userFriendlyMessage = "The AI service is temporarily busy. Please wait a moment and tap Retry.",
            technicalDetails = "$typeNames: $safeDetails",
            isRetryable503 = true,
            shouldFallbackModel = true,
            isTransientRetryable = true
        )
        else -> {
            val isTransientStreamFramingError =
                safeDetails.contains("JsonDecodingException", ignoreCase = true) ||
                    safeDetails.contains("JSON input:", ignoreCase = true) ||
                    safeDetails.contains("had 'EOF' instead", ignoreCase = true) ||
                    sdkType == "UnknownException"
            ClassifiedAiError(
                status = AiConnectionStatus.OTHER_ERROR,
                httpStatusSummary = if (isTransientStreamFramingError) "Stream Framing Error (Retryable)" else "Unhandled AI Error",
                sdkExceptionType = sdkType,
                firebaseErrorCode = sdkType,
                userFriendlyMessage = "Something went wrong while connecting to the AI Tutor. Please tap Retry.",
                technicalDetails = "$typeNames: $safeDetails",
                isRetryable503 = false,
                shouldFallbackModel = isTransientStreamFramingError,
                isTransientRetryable = isTransientStreamFramingError
            )
        }
    }
}

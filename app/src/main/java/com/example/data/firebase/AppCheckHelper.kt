package com.example.data.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckToken
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "AppCheckInit"

// Contract keys for debug token injection from test/emulator harnesses.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val HARNESS_PREFS_NAME = "com.example.appcheck.harness_prefs"
private const val HARNESS_TOKEN_COMMITTED_PREFIX = "harness_token_committed_"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
private var appCheckInstalled = false

@Volatile
private var lastDebugTokenInIntent = false

@Volatile
private var harnessDebugModeActive = false

@Volatile
private var activeProviderName = "Not Installed"

@Volatile
private var usingRecaptchaProvider = false

@Volatile
private var usingPlayIntegrityProvider = false

@Volatile
private var lastInitError: String? = null

@Volatile
private var lastTokenError: String? = null

@Volatile
private var lastTokenVerifiedAtMs: Long? = null

class AppCheckAttestationException(
    message: String,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

data class AppCheckVerificationResult(
    val success: Boolean,
    val providerName: String,
    val expirationEpochMs: Long? = null,
    val errorMessage: String? = null,
    val switchedProvider: Boolean = false
)

data class AppCheckStatusSnapshot(
    val isDebugBuild: Boolean,
    val providerName: String,
    val appCheckInstalled: Boolean,
    val debugTokenReceivedInIntent: Boolean,
    val debugSecretPersistedInPrefs: Boolean,
    val recaptchaSiteKeyConfigured: Boolean,
    val usingRecaptcha: Boolean,
    val usingPlayIntegrity: Boolean,
    val lastTokenVerifiedAtMs: Long?,
    val lastTokenError: String?,
    val firebaseProjectId: String?,
    val firebaseAppId: String?,
    val lastInitError: String?
)

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnCompleteListener(java.util.concurrent.Executor { it.run() }) { task ->
        if (!cont.isActive) return@addOnCompleteListener
        if (task.isSuccessful) {
            cont.resume(task.result)
        } else {
            val ex = task.exception ?: IllegalStateException("Firebase Task failed without exception.")
            cont.resumeWithException(ex)
        }
    }
}

/**
 * Ensures [FirebaseApp] is initialized before any Firebase SDK (App Check, Auth, Firestore, AI Logic) is used.
 */
fun ensureFirebaseInitialized(context: Context): FirebaseApp? {
    val appContext = context.applicationContext ?: context
    return try {
        val existing = FirebaseApp.getApps(appContext)
        val app = if (existing.isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        } else {
            FirebaseApp.getInstance()
        }
        if (app == null) {
            lastInitError = "FirebaseApp.initializeApp returned null."
            Log.e(TAG, "FirebaseApp.initializeApp returned null. Verify app/google-services.json matches applicationId.")
        }
        app
    } catch (e: Exception) {
        lastInitError = e.localizedMessage ?: e::class.simpleName
        Log.e(TAG, "Failed to initialize FirebaseApp", e)
        null
    }
}

private fun resolveRecaptchaSiteKey(context: Context): String? {
    return runCatching {
        val resId = context.resources.getIdentifier(
            RECAPTCHA_SITE_KEY_RES,
            "string",
            context.packageName
        )
        if (resId != 0) context.getString(resId).trim().takeIf { it.isNotEmpty() } else null
    }.getOrNull()
}

/**
 * Initializes FirebaseApp first, then configures Firebase App Check:
 * - Debug builds with `FIREBASE_APPCHECK_DEBUG_TOKEN` Intent extra (or previously committed harness secret):
 *   uses [DebugAppCheckProviderFactory] with synchronous `.commit()` persistence.
 * - Standalone installed APKs (both Release builds and Debug APKs installed directly on devices without
 *   the Preview/test harness token): uses [RecaptchaAppCheckProviderFactory] with the provisioned
 *   `recaptcha_site_key` (or falls back to [PlayIntegrityAppCheckProviderFactory] if missing or rejected).
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    val appContext = context.applicationContext ?: context
    try {
        val firebaseApp = ensureFirebaseInitialized(appContext)
            ?: throw IllegalStateException("FirebaseApp could not be initialized.")

        lastInitError = null
        val siteKey = resolveRecaptchaSiteKey(appContext)
        Log.d(
            TAG,
            "Firebase initialized: appId=${firebaseApp.options.applicationId}, " +
                "projectId=${firebaseApp.options.projectId}, package=${appContext.packageName}, " +
                "debug=${BuildConfig.DEBUG}, hasRecaptchaKey=${!siteKey.isNullOrBlank()}"
        )

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.takeIf { it.isNotBlank() }
            val harnessPrefs = appContext.getSharedPreferences(HARNESS_PREFS_NAME, Context.MODE_PRIVATE)
            val harnessMarkerKey = "$HARNESS_TOKEN_COMMITTED_PREFIX${firebaseApp.persistenceKey}"

            if (!debugToken.isNullOrEmpty()) {
                lastDebugTokenInIntent = true
                val persistenceKey = firebaseApp.persistenceKey
                val prefs = appContext.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit() is required before DebugAppCheckProviderFactory initializes.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                harnessPrefs.edit()
                    .putBoolean(harnessMarkerKey, true)
                    .commit()
                Log.d(TAG, "App Check debug secret committed from launch Intent.")
            }

            val hasHarnessToken = !debugToken.isNullOrEmpty() ||
                harnessPrefs.getBoolean(harnessMarkerKey, false)
            harnessDebugModeActive = hasHarnessToken

            if (hasHarnessToken) {
                if (!appCheckInstalled || !debugToken.isNullOrEmpty()) {
                    FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    activeProviderName = "DebugAppCheckProviderFactory (Preview / Harness)"
                    usingRecaptchaProvider = false
                    usingPlayIntegrityProvider = false
                    appCheckInstalled = true
                    Log.d(TAG, "DebugAppCheckProviderFactory installed with harness debug secret.")
                }
            } else if (!siteKey.isNullOrBlank()) {
                if (!appCheckInstalled) {
                    FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    activeProviderName = "RecaptchaAppCheckProviderFactory (Installed APK)"
                    usingRecaptchaProvider = true
                    usingPlayIntegrityProvider = false
                    appCheckInstalled = true
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for standalone installed debug APK.")
                }
            } else {
                if (!appCheckInstalled) {
                    FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                        PlayIntegrityAppCheckProviderFactory.getInstance()
                    )
                    activeProviderName = "PlayIntegrityAppCheckProviderFactory (Installed Debug Fallback)"
                    usingRecaptchaProvider = false
                    usingPlayIntegrityProvider = true
                    appCheckInstalled = true
                    Log.w(TAG, "No harness token and no recaptcha_site_key; installed PlayIntegrityAppCheckProviderFactory.")
                }
            }
        } else {
            harnessDebugModeActive = false
            if (!appCheckInstalled) {
                if (!siteKey.isNullOrBlank()) {
                    FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    activeProviderName = "RecaptchaAppCheckProviderFactory (Production Release)"
                    usingRecaptchaProvider = true
                    usingPlayIntegrityProvider = false
                    appCheckInstalled = true
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for production release build.")
                } else {
                    FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                        PlayIntegrityAppCheckProviderFactory.getInstance()
                    )
                    activeProviderName = "PlayIntegrityAppCheckProviderFactory (Production Release)"
                    usingRecaptchaProvider = false
                    usingPlayIntegrityProvider = true
                    appCheckInstalled = true
                    Log.w(TAG, "recaptcha_site_key missing; using PlayIntegrityAppCheckProviderFactory.")
                }
            }
        }
    } catch (e: Exception) {
        lastInitError = e.localizedMessage ?: e::class.simpleName
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

private fun installAlternateProvider(appContext: Context, firebaseApp: FirebaseApp): Boolean {
    if (harnessDebugModeActive) return false
    val siteKey = resolveRecaptchaSiteKey(appContext)
    return if (usingRecaptchaProvider) {
        FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )
        activeProviderName = if (BuildConfig.DEBUG) {
            "PlayIntegrityAppCheckProviderFactory (Fallback)"
        } else {
            "PlayIntegrityAppCheckProviderFactory (Production Release)"
        }
        usingRecaptchaProvider = false
        usingPlayIntegrityProvider = true
        appCheckInstalled = true
        Log.w(TAG, "Switched App Check provider from reCAPTCHA Enterprise to Play Integrity.")
        true
    } else if (usingPlayIntegrityProvider && !siteKey.isNullOrBlank()) {
        FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
        )
        activeProviderName = if (BuildConfig.DEBUG) {
            "RecaptchaAppCheckProviderFactory (Fallback)"
        } else {
            "RecaptchaAppCheckProviderFactory (Production Release)"
        }
        usingRecaptchaProvider = true
        usingPlayIntegrityProvider = false
        appCheckInstalled = true
        Log.w(TAG, "Switched App Check provider from Play Integrity to reCAPTCHA Enterprise.")
        true
    } else {
        runCatching {
            FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            activeProviderName = "DebugAppCheckProviderFactory (Fallback)"
            usingRecaptchaProvider = false
            usingPlayIntegrityProvider = false
            appCheckInstalled = true
            Log.w(TAG, "Installed DebugAppCheckProviderFactory as fallback provider.")
            true
        }.getOrDefault(false)
    }
}

/**
 * Verifies that Firebase App Check can mint a real token via [FirebaseAppCheck.getAppCheckToken],
 * surfacing the actual provider exception (instead of letting Firebase AI send a dummy error header).
 * If the primary provider fails on a standalone APK, automatically falls back between
 * reCAPTCHA Enterprise and Play Integrity. Never logs or returns raw App Check token strings.
 */
suspend fun ensureValidAppCheckToken(
    context: Context?,
    forceRefresh: Boolean = false
): AppCheckVerificationResult {
    val appContext = context?.applicationContext ?: return AppCheckVerificationResult(
        success = true,
        providerName = activeProviderName
    )
    val firebaseApp = ensureFirebaseInitialized(appContext)
        ?: return AppCheckVerificationResult(
            success = false,
            providerName = activeProviderName,
            errorMessage = "FirebaseApp could not be initialized."
        )

    if (!appCheckInstalled) {
        configureAppCheck(appContext, null)
    }

    val appCheck = FirebaseAppCheck.getInstance(firebaseApp)
    val primaryAttempt = runCatching {
        val token: AppCheckToken = appCheck.getAppCheckToken(forceRefresh).awaitResult()
        if (token.token.isBlank()) {
            throw IllegalStateException("App Check returned an empty token.")
        }
        token
    }

    if (primaryAttempt.isSuccess) {
        val token = primaryAttempt.getOrThrow()
        lastTokenError = null
        lastTokenVerifiedAtMs = System.currentTimeMillis()
        return AppCheckVerificationResult(
            success = true,
            providerName = activeProviderName,
            expirationEpochMs = token.expireTimeMillis
        )
    }

    val primaryEx = primaryAttempt.exceptionOrNull()
    val primaryMsg = primaryEx?.localizedMessage ?: primaryEx?.javaClass?.simpleName ?: "Unknown App Check error"
    val primaryProviderLabel = activeProviderName
    Log.w(TAG, "Primary App Check provider ($primaryProviderLabel) token acquisition failed: $primaryMsg", primaryEx)

    if (installAlternateProvider(appContext, firebaseApp)) {
        val fallbackAttempt = runCatching {
            val token: AppCheckToken = appCheck.getAppCheckToken(true).awaitResult()
            if (token.token.isBlank()) {
                throw IllegalStateException("Fallback App Check returned an empty token.")
            }
            token
        }

        if (fallbackAttempt.isSuccess) {
            val token = fallbackAttempt.getOrThrow()
            lastTokenError = null
            lastTokenVerifiedAtMs = System.currentTimeMillis()
            return AppCheckVerificationResult(
                success = true,
                providerName = activeProviderName,
                expirationEpochMs = token.expireTimeMillis,
                switchedProvider = true
            )
        }

        val fallbackEx = fallbackAttempt.exceptionOrNull()
        val fallbackMsg = fallbackEx?.localizedMessage ?: fallbackEx?.javaClass?.simpleName ?: "Unknown fallback error"
        val combined = "$primaryProviderLabel failed ($primaryMsg); $activeProviderName failed ($fallbackMsg)"
        lastTokenError = combined
        Log.e(TAG, "All App Check providers failed: $combined", fallbackEx)
        // Avoid leaving a sideloaded build stuck on Play Integrity if reCAPTCHA is configured.
        val siteKey = resolveRecaptchaSiteKey(appContext)
        if (!siteKey.isNullOrBlank() && usingPlayIntegrityProvider) {
            installAlternateProvider(appContext, firebaseApp)
        }
        return AppCheckVerificationResult(
            success = false,
            providerName = activeProviderName,
            errorMessage = combined
        )
    }

    lastTokenError = "$primaryProviderLabel failed: $primaryMsg"
    return AppCheckVerificationResult(
        success = false,
        providerName = primaryProviderLabel,
        errorMessage = lastTokenError
    )
}

/**
 * Forces a fresh App Check token (or switches between registered standalone providers if the server
 * rejected the token from the current provider) after a backend 403 App Check rejection.
 */
suspend fun recoverAppCheckAfter403(context: Context?): AppCheckVerificationResult {
    val appContext = context?.applicationContext ?: return AppCheckVerificationResult(
        success = false,
        providerName = activeProviderName,
        errorMessage = "Missing Android context for App Check recovery."
    )
    val firebaseApp = ensureFirebaseInitialized(appContext)
        ?: return AppCheckVerificationResult(
            success = false,
            providerName = activeProviderName,
            errorMessage = "FirebaseApp is not initialized."
        )

    if (!harnessDebugModeActive && installAlternateProvider(appContext, firebaseApp)) {
        val switchedAttempt = ensureValidAppCheckToken(appContext, forceRefresh = true)
        if (switchedAttempt.success) {
            return switchedAttempt.copy(switchedProvider = true)
        }
    }
    return ensureValidAppCheckToken(appContext, forceRefresh = true)
}

/**
 * Returns non-secret App Check & FirebaseApp status metadata for the AI Diagnostic screen.
 * Never returns API keys or App Check token strings.
 */
fun getAppCheckStatusSnapshot(context: Context?): AppCheckStatusSnapshot {
    val firebaseApp = try {
        if (context != null) ensureFirebaseInitialized(context) else FirebaseApp.getInstance()
    } catch (_: Exception) {
        null
    }

    val siteKeyConfigured = context?.let { !resolveRecaptchaSiteKey(it.applicationContext ?: it).isNullOrBlank() } ?: false

    val debugSecretPersisted = if (BuildConfig.DEBUG && context != null && firebaseApp != null) {
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(
                "$DEBUG_STORE_PREFIX${firebaseApp.persistenceKey}",
                Context.MODE_PRIVATE
            )
            !prefs.getString(DEBUG_SECRET_KEY, null).isNullOrBlank()
        }.getOrDefault(false)
    } else {
        false
    }

    val resolvedProvider = if (appCheckInstalled) {
        activeProviderName
    } else if (!BuildConfig.DEBUG && siteKeyConfigured) {
        "RecaptchaAppCheckProviderFactory (Pending Init)"
    } else if (BuildConfig.DEBUG) {
        "Pending Init (Harness Debug or reCAPTCHA)"
    } else {
        "PlayIntegrityAppCheckProviderFactory (Pending Init)"
    }

    return AppCheckStatusSnapshot(
        isDebugBuild = BuildConfig.DEBUG,
        providerName = resolvedProvider,
        appCheckInstalled = appCheckInstalled,
        debugTokenReceivedInIntent = lastDebugTokenInIntent,
        debugSecretPersistedInPrefs = debugSecretPersisted,
        recaptchaSiteKeyConfigured = siteKeyConfigured,
        usingRecaptcha = usingRecaptchaProvider,
        usingPlayIntegrity = usingPlayIntegrityProvider,
        lastTokenVerifiedAtMs = lastTokenVerifiedAtMs,
        lastTokenError = lastTokenError,
        firebaseProjectId = firebaseApp?.options?.projectId,
        firebaseAppId = firebaseApp?.options?.applicationId,
        lastInitError = lastInitError
    )
}

@androidx.annotation.VisibleForTesting
internal fun resetAppCheckStateForTest() {
    appCheckInstalled = false
    lastDebugTokenInIntent = false
    harnessDebugModeActive = false
    activeProviderName = "Not Installed"
    usingRecaptchaProvider = false
    usingPlayIntegrityProvider = false
    lastInitError = null
    lastTokenError = null
    lastTokenVerifiedAtMs = null
}

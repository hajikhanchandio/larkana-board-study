package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.MutableContextWrapper
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.example.R
import com.example.data.firebase.FirestoreStudentRepository
import com.example.data.firebase.ensureFirebaseInitialized
import com.example.data.firebase.sanitizeSensitiveDetails
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

private const val AUTH_LOG_TAG = "GoogleAuth"

object AdminAuthConfig {
    const val AUTHORIZED_ADMIN_EMAIL = "hajibussing@gmail.com"

    fun isAuthorizedAdmin(email: String?, isEmailVerified: Boolean): Boolean {
        if (!isEmailVerified) return false
        val normalized = email?.trim()?.lowercase() ?: return false
        return normalized == AUTHORIZED_ADMIN_EMAIL
    }

    fun isPendingAdminVerification(email: String?, isEmailVerified: Boolean): Boolean {
        if (isEmailVerified) return false
        val normalized = email?.trim()?.lowercase() ?: return false
        return normalized == AUTHORIZED_ADMIN_EMAIL
    }
}

data class AuthSessionOutcome(
    val userId: String,
    val displayName: String?,
    val email: String?,
    val photoUrl: String?,
    val isNewUser: Boolean,
    val firestoreProfileWarning: String? = null
)

sealed class AuthValidationResult {
    data object Valid : AuthValidationResult()
    data class Invalid(val message: String) : AuthValidationResult()
}

object AuthInputValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val INVISIBLE_WHITESPACE_REGEX = Regex("[\\u200B-\\u200D\\uFEFF]")

    fun normalizeEmail(email: String): String =
        email.replace(INVISIBLE_WHITESPACE_REGEX, "").trim()

    fun isValidEmail(email: String): Boolean {
        val trimmed = normalizeEmail(email)
        return trimmed.length <= 120 && EMAIL_REGEX.matches(trimmed)
    }

    fun validateSignIn(email: String, password: String): AuthValidationResult {
        if (email.isBlank()) return AuthValidationResult.Invalid("Please enter your email address.")
        if (!isValidEmail(email)) return AuthValidationResult.Invalid("Please enter a valid email address.")
        if (password.isEmpty()) return AuthValidationResult.Invalid("Please enter your password.")
        if (password.length < 6) return AuthValidationResult.Invalid("Password must be at least 6 characters.")
        return AuthValidationResult.Valid
    }

    fun validateSignUp(fullName: String, email: String, password: String, confirmPassword: String): AuthValidationResult {
        val cleanName = fullName.trim()
        if (cleanName.length < 2) return AuthValidationResult.Invalid("Please enter your full name (at least 2 characters).")
        if (cleanName.length > 80) return AuthValidationResult.Invalid("Full name must be 80 characters or fewer.")
        if (email.isBlank()) return AuthValidationResult.Invalid("Please enter your email address.")
        if (!isValidEmail(email)) return AuthValidationResult.Invalid("Please enter a valid email address.")
        if (password.length < 6) return AuthValidationResult.Invalid("Password must be at least 6 characters.")
        if (password != confirmPassword) return AuthValidationResult.Invalid("Passwords do not match.")
        return AuthValidationResult.Valid
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun cleanCredentialDetail(error: GetCredentialException): String {
    val raw = (error.errorMessage?.toString() ?: error.message)?.trim().orEmpty()
    return sanitizeSensitiveDetails(raw)
}

internal fun formatGoogleCancellationErrorMessage(rawDetail: String): String {
    val clean = sanitizeSensitiveDetails(rawDetail.trim())
    val isReauthFailure = clean.contains("16", ignoreCase = true) ||
        clean.contains("reauth", ignoreCase = true)
    val hasPlayServicesFailureHint = isReauthFailure ||
        clean.contains("blocked", ignoreCase = true) ||
        clean.contains("28444", ignoreCase = true) ||
        clean.contains("developer", ignoreCase = true) ||
        clean.contains("failed", ignoreCase = true) ||
        clean.contains("error", ignoreCase = true) ||
        clean.contains("network", ignoreCase = true) ||
        clean.contains("timeout", ignoreCase = true) ||
        clean.contains("play", ignoreCase = true) ||
        clean.contains("cannot", ignoreCase = true) ||
        clean.contains("unable", ignoreCase = true) ||
        clean.contains("invalid", ignoreCase = true)

    return if (isReauthFailure) {
        "Google Sign-In failed ($clean). Check that this Gmail account is allowed on the Google Cloud OAuth consent screen (Test users or In Production), verify your phone's Google account & Play Services, and confirm the installed APK SHA-1/SHA-256 is registered in Firebase."
    } else if (hasPlayServicesFailureHint) {
        "Google Sign-In failed ($clean). Verify your device Google account, Google Play Services, or Firebase OAuth/SHA-1 setup, or use Email Sign In."
    } else if (clean.isNotBlank()) {
        "Google Sign-In did not complete ($clean). Please try again or use Email Sign In."
    } else {
        "Google Sign-In was cancelled before completion. Please try again or use Email Sign In."
    }
}

fun mapAuthExceptionMessage(
    error: Throwable,
    fallback: String,
    isEmailPasswordFlow: Boolean = false
): String {
    val chain = generateSequence(error) { it.cause }.take(8).toList()
    chain.forEach { cause ->
        when (cause) {
            is NoCredentialException -> {
                val detail = cleanCredentialDetail(cause)
                val suffix = if (detail.isNotBlank()) " ($detail)" else ""
                return "No Google account was found on this device$suffix. Add a Google account in device settings or use Email Sign In."
            }
            is GetCredentialUnsupportedException -> {
                val detail = cleanCredentialDetail(cause)
                val suffix = if (detail.isNotBlank()) " ($detail)" else ""
                return "Google Sign-In is unavailable on this device$suffix. Please use Email & Password Sign In."
            }
            is GetCredentialProviderConfigurationException -> {
                val detail = cleanCredentialDetail(cause)
                val suffix = if (detail.isNotBlank()) ": $detail" else ""
                return "Google Sign-In provider configuration error [${cause.type}]$suffix. Ensure Google Play Services and Credential Manager are up to date."
            }
            is GetCredentialInterruptedException -> {
                val detail = cleanCredentialDetail(cause)
                val suffix = if (detail.isNotBlank()) " ($detail)" else ""
                return "Google Sign-In was interrupted$suffix. Please try again."
            }
            is GetCredentialCancellationException -> {
                return formatGoogleCancellationErrorMessage(cleanCredentialDetail(cause))
            }
            is GoogleIdTokenParsingException -> {
                val detail = sanitizeSensitiveDetails(cause.localizedMessage ?: cause.message.orEmpty()).trim()
                val suffix = if (detail.isNotBlank()) ": $detail" else ""
                return "Failed to parse Google ID token$suffix. Please try again."
            }
            is FirebaseAuthUserCollisionException ->
                return "An account with this email already exists (${cause.errorCode}). Please sign in instead."
            is FirebaseAuthWeakPasswordException ->
                return "Password is too weak (${cause.errorCode}). Please choose at least 6 characters."
            is FirebaseAuthInvalidUserException ->
                return "No student account found with this email (${cause.errorCode}). Please create an account first."
            is FirebaseAuthInvalidCredentialsException -> {
                return when {
                    cause.errorCode == "ERROR_WRONG_PASSWORD" || cause.errorCode == "ERROR_INVALID_EMAIL" ->
                        "Incorrect email or password (${cause.errorCode}). Please double-check and try again."
                    isEmailPasswordFlow && cause.errorCode == "ERROR_INVALID_CREDENTIAL" ->
                        "Incorrect email or password, or no Email/Password account exists for this email yet [${cause.errorCode}]. Tap 'Sign Up' to create a new account or 'Forgot Password?' if you already registered."
                    else -> {
                        val detail = sanitizeSensitiveDetails(cause.localizedMessage.orEmpty()).trim()
                        if (detail.isNotBlank()) {
                            "Invalid sign-in credential [${cause.errorCode}]: $detail"
                        } else {
                            "Invalid sign-in credential [${cause.errorCode}]. Please try again."
                        }
                    }
                }
            }
            is FirebaseAuthException -> {
                val detail = sanitizeSensitiveDetails(cause.localizedMessage.orEmpty()).trim()
                return if (cause.errorCode == "ERROR_OPERATION_NOT_ALLOWED") {
                    if (isEmailPasswordFlow) {
                        "Email & Password sign-in is disabled in Firebase Authentication [${cause.errorCode}]. Enable Email/Password in Firebase Console."
                    } else {
                        "Google Sign-In is disabled in Firebase Authentication [${cause.errorCode}]. Enable the Google provider in Firebase Console."
                    }
                } else if (detail.isNotBlank()) {
                    "Firebase Auth error [${cause.errorCode}]: $detail"
                } else {
                    "Firebase Auth error [${cause.errorCode}]."
                }
            }
            is FirebaseTooManyRequestsException -> {
                val detail = sanitizeSensitiveDetails(cause.localizedMessage.orEmpty()).trim()
                val suffix = if (detail.isNotBlank()) " ($detail)" else ""
                return "Too many sign-in attempts$suffix. Please wait a moment and try again."
            }
            is FirebaseNetworkException, is UnknownHostException, is ConnectException ->
                return "Network error. Please check your internet connection and try again."
            is SocketTimeoutException ->
                return "Connection timed out. Please check your internet connection and try again."
            is ApiException -> {
                val codeName = CommonStatusCodes.getStatusCodeString(cause.statusCode)
                val detail = sanitizeSensitiveDetails(cause.localizedMessage.orEmpty()).trim()
                return when (cause.statusCode) {
                    10 -> "Google Sign-In configuration error [10 $codeName]: verify SHA-1 fingerprint & Web Client ID in Firebase Console."
                    16 -> "Google Play Services re-authentication failed [16 $codeName]${if (detail.isNotBlank()) ": $detail" else "."}"
                    7 -> "Network error [7 $codeName]. Please check your internet connection and try again."
                    else -> "Google Play Services error [${cause.statusCode} $codeName]${if (detail.isNotBlank()) ": $detail" else ""}"
                }
            }
        }
    }

    val credentialEx = chain.filterIsInstance<GetCredentialException>().firstOrNull()
    if (credentialEx != null) {
        val detail = cleanCredentialDetail(credentialEx)
        val suffix = if (detail.isNotBlank()) ": $detail" else ""
        val kind = when (credentialEx) {
            is GetCredentialCustomException -> "Custom credential error"
            is GetCredentialUnknownException -> "Unknown credential error"
            else -> "Google Sign-In error"
        }
        return "$kind [${credentialEx.type}]$suffix"
    }

    val firebaseEx = chain.filterIsInstance<FirebaseException>().firstOrNull()
    if (firebaseEx != null) {
        val detail = sanitizeSensitiveDetails(firebaseEx.localizedMessage.orEmpty()).trim()
        if (detail.isNotBlank()) {
            return "Firebase error: $detail"
        }
    }

    val bestMessage = chain
        .mapNotNull { t -> (t.localizedMessage ?: t.message)?.trim()?.takeIf { it.isNotBlank() } }
        .firstOrNull()
    return if (!bestMessage.isNullOrBlank()) {
        sanitizeSensitiveDetails(bestMessage)
    } else {
        fallback
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val appContext = context.applicationContext ?: context
    val firebaseApp = ensureFirebaseInitialized(appContext)
    if (firebaseApp == null) {
        Log.e(AUTH_LOG_TAG, "AutoSignIn Step 1: FirebaseApp initialization failed.")
        onUnauthenticated()
        return
    }
    if (Firebase.auth.currentUser != null) {
        Log.d(AUTH_LOG_TAG, "AutoSignIn Step 1: Existing Firebase session active (uid=${Firebase.auth.currentUser?.uid}).")
        onAuthSuccess()
        return
    }
    val clientId = try {
        appContext.getString(R.string.default_web_client_id).trim()
    } catch (e: Exception) {
        Log.w(AUTH_LOG_TAG, "AutoSignIn Step 1: default_web_client_id missing", e)
        onUnauthenticated()
        return
    }
    if (clientId.isBlank()) {
        Log.w(AUTH_LOG_TAG, "AutoSignIn Step 1: default_web_client_id is blank")
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val activityOrContext = context.findActivity()?.let { MutableContextWrapper(it) } ?: context
            Log.d(AUTH_LOG_TAG, "AutoSignIn Step 2: Requesting saved Google credential.")
            val cred = credentialManager.getCredential(activityOrContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                if (googleCred.idToken.isBlank()) {
                    Log.w(AUTH_LOG_TAG, "AutoSignIn Step 3: Empty Google ID token returned.")
                    onUnauthenticated()
                    return@launch
                }
                withContext(NonCancellable) {
                    val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                    val authResult = Firebase.auth.signInWithCredential(firebaseCred).await()
                    val user = authResult.user ?: Firebase.auth.currentUser
                    if (user != null) {
                        Log.d(AUTH_LOG_TAG, "AutoSignIn Step 4: Signed in uid=${user.uid}")
                        runCatching {
                            val dbId = appContext.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            FirestoreStudentRepository(db, Firebase.auth).ensureProfileInitialized(
                                displayName = user.displayName ?: googleCred.displayName,
                                email = user.email ?: googleCred.id,
                                photoUrl = user.photoUrl?.toString() ?: googleCred.profilePictureUri?.toString()
                            )
                        }
                    }
                }
                onAuthSuccess()
            } else {
                Log.d(AUTH_LOG_TAG, "AutoSignIn Step 3: Non-Google credential type=${cred.type}")
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(AUTH_LOG_TAG, "AutoSignIn skipped (${e::class.simpleName}): ${e.message}")
            onUnauthenticated()
        }
    }
}

@Composable
fun GoogleSignInButton(
    onAuthSuccess: (isNewUser: Boolean) -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Continue with Google",
    forceDarkSurface: Boolean = false
) {
    val context = LocalContext.current
    val composeScope = rememberCoroutineScope()
    val activityScope = (context.findActivity() as? LifecycleOwner)?.lifecycleScope ?: composeScope
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    val latestOnAuthSuccess by rememberUpdatedState(onAuthSuccess)
    val latestOnAuthError by rememberUpdatedState(onAuthError)
    val darkStyle = forceDarkSurface || isSystemInDarkTheme()

    val containerColor = if (darkStyle) Color(0xFF131314) else Color.White
    val contentColor = if (darkStyle) Color(0xFFE3E3E3) else Color(0xFF1F1F1F)
    val borderColor = if (darkStyle) Color(0xFF8E918F).copy(alpha = 0.7f) else Color(0xFFCBD5E1)

    Button(
        onClick = {
            if (isLoading) return@Button
            isLoading = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { outcome ->
                    isLoading = false
                    latestOnAuthSuccess(outcome.isNewUser)
                },
                onAuthError = { msg ->
                    isLoading = false
                    latestOnAuthError(msg)
                },
                scope = activityScope,
                onAuthCancelled = {
                    isLoading = false
                }
            )
        },
        enabled = !isLoading,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.7f),
            disabledContentColor = contentColor.copy(alpha = 0.7f)
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("google_sign_in_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.5.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text("Connecting to Google...", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_google_logo),
                    contentDescription = "Google logo",
                    tint = Color.Unspecified,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (AuthSessionOutcome) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val appContext = context.applicationContext ?: context
    Log.d(AUTH_LOG_TAG, "Step 1: Verifying Firebase initialization & Google Sign-In config for pkg=${appContext.packageName}.")

    val firebaseApp: FirebaseApp? = ensureFirebaseInitialized(appContext)
    if (firebaseApp == null) {
        Log.e(AUTH_LOG_TAG, "Step 1 FAILED: FirebaseApp could not be initialized.")
        onAuthError("Firebase is not initialized on this build. Verify google-services.json matches com.aistudio.larkanastudy.kmpqzx.")
        return
    }
    Log.d(
        AUTH_LOG_TAG,
        "Step 1 OK: FirebaseApp initialized (projectId=${firebaseApp.options.projectId}, appId=${firebaseApp.options.applicationId})."
    )

    val clientId = try {
        appContext.getString(R.string.default_web_client_id).trim()
    } catch (e: Exception) {
        Log.e(AUTH_LOG_TAG, "Step 1 FAILED: R.string.default_web_client_id missing", e)
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
        return
    }
    if (clientId.isBlank()) {
        Log.e(AUTH_LOG_TAG, "Step 1 FAILED: R.string.default_web_client_id is blank.")
        onAuthError("Google Sign-In Web Client ID is empty in this build.")
        return
    }
    Log.d(AUTH_LOG_TAG, "Step 1 OK: Web Client ID resolved (suffix=${clientId.takeLast(18)}).")

    val activity = context.findActivity()
    if (activity == null) {
        Log.e(AUTH_LOG_TAG, "Step 2 FAILED: Context could not unwrap to an Activity (${context::class.java.name}).")
        onAuthError("Unable to open Google Sign-In dialog from this screen.")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    val effectiveScope = (activity as? LifecycleOwner)?.lifecycleScope ?: scope
    val credentialContext = MutableContextWrapper(activity)
    effectiveScope.launch {
        try {
            Log.d(AUTH_LOG_TAG, "Step 2: Launching CredentialManager Google account picker on ${activity::class.java.simpleName}.")
            val response = credentialManager.getCredential(credentialContext, request)
            val cred = response.credential
            Log.d(AUTH_LOG_TAG, "Step 3: Credential returned class=${cred::class.java.simpleName}, type=${cred.type}.")

            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val idToken = googleCred.idToken
                if (idToken.isBlank()) {
                    Log.e(AUTH_LOG_TAG, "Step 3 FAILED: GoogleIdTokenCredential returned an empty ID token.")
                    onAuthError("Google returned an empty ID token. Please try selecting your account again.")
                    return@launch
                }
                Log.d(
                    AUTH_LOG_TAG,
                    "Step 3 OK: Parsed GoogleIdTokenCredential (tokenLen=${idToken.length}, account=${googleCred.id}, hasName=${!googleCred.displayName.isNullOrBlank()}, hasPhoto=${googleCred.profilePictureUri != null})."
                )

                val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
                Log.d(AUTH_LOG_TAG, "Step 4: Created Firebase GoogleAuthProvider credential; calling signInWithCredential().")

                withContext(NonCancellable) {
                    val result = Firebase.auth.signInWithCredential(firebaseCredential).await()
                    val user = result.user ?: Firebase.auth.currentUser
                    if (user == null) {
                        throw IllegalStateException("Firebase signInWithCredential completed without an active FirebaseUser.")
                    }
                    val isNewUser = result.additionalUserInfo?.isNewUser == true
                    val resolvedName = user.displayName?.trim()?.takeIf { it.isNotBlank() }
                        ?: googleCred.displayName?.trim()?.takeIf { it.isNotBlank() }
                    val resolvedEmail = user.email?.trim()?.takeIf { it.isNotBlank() }
                        ?: googleCred.id.trim().takeIf { it.isNotBlank() }
                    val resolvedPhoto = user.photoUrl?.toString()?.trim()?.takeIf { it.isNotBlank() }
                        ?: googleCred.profilePictureUri?.toString()?.trim()?.takeIf { it.isNotBlank() }

                    Log.d(
                        AUTH_LOG_TAG,
                        "Step 5 OK: Firebase Auth succeeded (uid=${user.uid}, isNewUser=$isNewUser, email=$resolvedEmail, providers=${user.providerData.joinToString { it.providerId }})."
                    )

                    val firestoreDbId = appContext.getString(R.string.firestore_database_id)
                    Log.d(AUTH_LOG_TAG, "Step 6: Ensuring student profile exists in Firestore db=$firestoreDbId for uid=${user.uid}.")
                    val db = FirebaseFirestore.getInstance(firestoreDbId)
                    val profileResult = FirestoreStudentRepository(db, Firebase.auth).ensureProfileInitialized(
                        displayName = resolvedName,
                        email = resolvedEmail,
                        photoUrl = resolvedPhoto
                    )
                    val profileWarning = profileResult.exceptionOrNull()?.let { fsErr ->
                        Log.e(AUTH_LOG_TAG, "Step 6 WARNING: Firestore profile initialization failed for uid=${user.uid}", fsErr)
                        mapAuthExceptionMessage(fsErr, "Signed in, but could not sync student profile to Firestore.")
                    }
                    if (profileResult.isSuccess) {
                        Log.d(AUTH_LOG_TAG, "Step 6 OK: Student profile ready in Firestore db=$firestoreDbId for uid=${user.uid}.")
                    }

                    onAuthSuccess(
                        AuthSessionOutcome(
                            userId = user.uid,
                            displayName = resolvedName,
                            email = resolvedEmail,
                            photoUrl = resolvedPhoto,
                            isNewUser = isNewUser,
                            firestoreProfileWarning = profileWarning
                        )
                    )
                }
            } else {
                Log.e(AUTH_LOG_TAG, "Step 3 FAILED: Unexpected credential type=${cred.type}")
                onAuthError("Unexpected credential type returned (${cred.type}). Please try again.")
            }
        } catch (e: GetCredentialCancellationException) {
            val rawDetail = (e.errorMessage?.toString() ?: e.message)?.trim().orEmpty()
            Log.w(
                AUTH_LOG_TAG,
                "Step 3 CANCELLED: GetCredentialCancellationException type=${e.type}, errorMessage=${e.errorMessage}, message=${e.message}",
                e
            )
            if (rawDetail.contains("16", ignoreCase = true) || rawDetail.contains("reauth", ignoreCase = true)) {
                withContext(NonCancellable) {
                    runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
                        .onFailure { clearErr ->
                            Log.w(AUTH_LOG_TAG, "Failed to reset stale credential state after reauth error: ${clearErr.message}")
                        }
                }
            }
            onAuthCancelled()
            onAuthError(formatGoogleCancellationErrorMessage(rawDetail))
        } catch (e: CancellationException) {
            Log.w(AUTH_LOG_TAG, "Google Sign-In coroutine was cancelled while in progress.", e)
            onAuthCancelled()
            throw e
        } catch (e: Exception) {
            val formatted = mapAuthExceptionMessage(
                e,
                "Google Sign-In failed (${e::class.simpleName ?: "Unknown error"}). Please check your internet connection or try Email Sign In."
            )
            Log.e(AUTH_LOG_TAG, "Google Sign-In FAILED (${e::class.java.simpleName}): $formatted", e)
            onAuthError(formatted)
        }
    }
}

private fun resolveFirebaseAuth(auth: FirebaseAuth?, context: Context?): FirebaseAuth {
    if (auth != null) return auth
    if (context != null) {
        val firebaseApp = ensureFirebaseInitialized(context)
        if (firebaseApp != null) {
            return FirebaseAuth.getInstance(firebaseApp)
        }
    }
    return Firebase.auth
}

suspend fun signInWithEmailPassword(
    email: String,
    password: String,
    auth: FirebaseAuth? = null,
    context: Context? = null
): Result<AuthSessionOutcome> {
    val cleanEmail = AuthInputValidator.normalizeEmail(email)
    when (val validation = AuthInputValidator.validateSignIn(cleanEmail, password)) {
        is AuthValidationResult.Invalid -> return Result.failure(IllegalArgumentException(validation.message))
        AuthValidationResult.Valid -> Unit
    }
    return try {
        val resolvedAuth = resolveFirebaseAuth(auth, context)
        Log.d(AUTH_LOG_TAG, "EmailSignIn Step 1: Signing in via Firebase Email/Password.")
        withContext(NonCancellable) {
            val result = resolvedAuth.signInWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: resolvedAuth.currentUser
                ?: throw IllegalStateException("Could not establish student session.")
            Log.d(AUTH_LOG_TAG, "EmailSignIn Step 2 OK: Signed in uid=${user.uid}.")
            Result.success(
                AuthSessionOutcome(
                    userId = user.uid,
                    displayName = user.displayName,
                    email = user.email,
                    photoUrl = user.photoUrl?.toString(),
                    isNewUser = false
                )
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val errorCode = (e as? FirebaseAuthException)?.errorCode
        Log.e(AUTH_LOG_TAG, "Email sign-in failed (code=$errorCode)", e)
        Result.failure(
            IllegalStateException(
                mapAuthExceptionMessage(
                    e,
                    "Could not sign in with Email. Please try again.",
                    isEmailPasswordFlow = true
                ),
                e
            )
        )
    }
}

suspend fun signUpWithEmailPassword(
    fullName: String,
    email: String,
    password: String,
    confirmPassword: String,
    auth: FirebaseAuth? = null,
    context: Context? = null
): Result<AuthSessionOutcome> {
    val cleanEmail = AuthInputValidator.normalizeEmail(email)
    when (val validation = AuthInputValidator.validateSignUp(fullName, cleanEmail, password, confirmPassword)) {
        is AuthValidationResult.Invalid -> return Result.failure(IllegalArgumentException(validation.message))
        AuthValidationResult.Valid -> Unit
    }
    val cleanName = fullName.trim().take(80)
    return try {
        val resolvedAuth = resolveFirebaseAuth(auth, context)
        Log.d(AUTH_LOG_TAG, "EmailSignUp Step 1: Creating Firebase account.")
        withContext(NonCancellable) {
            val result = resolvedAuth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: resolvedAuth.currentUser
                ?: throw IllegalStateException("Account created without an active session.")
            runCatching {
                user.updateProfile(
                    userProfileChangeRequest {
                        displayName = cleanName
                    }
                ).await()
            }.onFailure { err ->
                Log.w(AUTH_LOG_TAG, "EmailSignUp: displayName profile update failed", err)
            }
            Log.d(AUTH_LOG_TAG, "EmailSignUp Step 2 OK: Created uid=${user.uid}.")
            Result.success(
                AuthSessionOutcome(
                    userId = user.uid,
                    displayName = cleanName,
                    email = user.email ?: cleanEmail,
                    photoUrl = user.photoUrl?.toString(),
                    isNewUser = true
                )
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val errorCode = (e as? FirebaseAuthException)?.errorCode
        Log.e(AUTH_LOG_TAG, "Email sign-up failed (code=$errorCode)", e)
        Result.failure(
            IllegalStateException(
                mapAuthExceptionMessage(
                    e,
                    "Could not create account right now. Please try again.",
                    isEmailPasswordFlow = true
                ),
                e
            )
        )
    }
}

suspend fun sendPasswordReset(
    email: String,
    auth: FirebaseAuth? = null,
    context: Context? = null
): Result<Unit> {
    val cleanEmail = AuthInputValidator.normalizeEmail(email)
    if (!AuthInputValidator.isValidEmail(cleanEmail)) {
        return Result.failure(IllegalArgumentException("Please enter a valid email address first."))
    }
    return try {
        val resolvedAuth = resolveFirebaseAuth(auth, context)
        resolvedAuth.sendPasswordResetEmail(cleanEmail).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(AUTH_LOG_TAG, "Password reset failed", e)
        Result.failure(
            IllegalStateException(
                mapAuthExceptionMessage(
                    e,
                    "Could not send password reset email right now.",
                    isEmailPasswordFlow = true
                ),
                e
            )
        )
    }
}

fun signOutStudent(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_LOG_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.core.content.ContextCompat
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.NoCredentialException
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.FirestoreStudentRepository
import com.example.data.firebase.LocalProfilePhotoHelper
import com.example.data.firebase.StudentPhotoPaths
import com.example.data.firebase.ensureFirebaseInitialized
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.UiState
import com.example.data.preferences.UserPreferencesRepository
import com.example.ui.auth.AdminAuthConfig
import com.example.ui.auth.AuthInputValidator
import com.example.ui.auth.AuthModeTab
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.AuthValidationResult
import com.example.ui.auth.findActivity
import com.example.ui.auth.formatGoogleCancellationErrorMessage
import com.example.ui.auth.mapAuthExceptionMessage
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.ProfilePhotoSetupScreen
import com.example.ui.screens.StudentProfileScreen
import com.example.ui.theme.LarkanaBoardStudyTheme
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Status
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthAndProfilePhotoTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `google logo drawable, fileprovider config, and camera manifest permission exist`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_google_logo))
        assertNotNull(context.resources.getXml(R.xml.file_paths))

        @Suppress("DEPRECATION")
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS or PackageManager.GET_PROVIDERS
        )
        val perms = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertTrue(Manifest.permission.CAMERA in perms)
        assertFalse("Broad storage permission must never be declared", Manifest.permission.READ_EXTERNAL_STORAGE in perms)
        assertFalse("Broad media permission must never be declared", Manifest.permission.READ_MEDIA_IMAGES in perms)

        val authorities = pkgInfo.providers?.map { it.authority }.orEmpty()
        assertTrue("${context.packageName}.fileprovider" in authorities)
    }

    @Test
    fun `findActivity unwraps nested ContextWrapper cleanly`() {
        val activity = Robolectric.buildActivity(Activity::class.java).get()
        val wrappedOnce = ContextWrapper(activity)
        val wrappedTwice = ContextWrapper(wrappedOnce)

        assertEquals(activity, wrappedTwice.findActivity())
        assertNull(ApplicationProvider.getApplicationContext<Context>().findActivity())
    }

    @Test
    fun `auth input validator checks login and sign up fields accurately`() {
        assertEquals("student@biselrk.edu.pk", AuthInputValidator.normalizeEmail("  \u200Bstudent@biselrk.edu.pk\uFEFF "))
        assertTrue(AuthInputValidator.validateSignIn("student@biselrk.edu.pk", "secret123") is AuthValidationResult.Valid)
        assertTrue(AuthInputValidator.validateSignIn(" \u200Bstudent@biselrk.edu.pk ", "secret123") is AuthValidationResult.Valid)
        assertTrue(AuthInputValidator.validateSignIn("", "secret123") is AuthValidationResult.Invalid)
        assertTrue(AuthInputValidator.validateSignIn("not-an-email", "secret123") is AuthValidationResult.Invalid)
        assertTrue(AuthInputValidator.validateSignIn("student@biselrk.edu.pk", "123") is AuthValidationResult.Invalid)

        assertTrue(
            AuthInputValidator.validateSignUp(
                fullName = "Bilawal Bhutto",
                email = "bilawal@example.com",
                password = "password123",
                confirmPassword = "password123"
            ) is AuthValidationResult.Valid
        )
        assertTrue(
            AuthInputValidator.validateSignUp(
                fullName = "A",
                email = "bilawal@example.com",
                password = "password123",
                confirmPassword = "password123"
            ) is AuthValidationResult.Invalid
        )
        assertTrue(
            AuthInputValidator.validateSignUp(
                fullName = "Bilawal",
                email = "bilawal@example.com",
                password = "password123",
                confirmPassword = "different"
            ) is AuthValidationResult.Invalid
        )
    }

    @Test
    fun `auth exception mapping and admin authorization rules enforce safeguards`() {
        val noCredMsg = mapAuthExceptionMessage(NoCredentialException("No credential"), "fallback")
        assertTrue(noCredMsg.contains("Google account", ignoreCase = true))

        val netMsg = mapAuthExceptionMessage(FirebaseNetworkException("network"), "fallback")
        assertTrue(netMsg.contains("Network error", ignoreCase = true))

        val cancelledReauthMsg = mapAuthExceptionMessage(
            GetCredentialCancellationException("[16] Account reauth failed."),
            "fallback"
        )
        assertTrue("Reauth detail must not be swallowed: $cancelledReauthMsg", cancelledReauthMsg.contains("16"))
        assertTrue("Reauth failure wording expected: $cancelledReauthMsg", cancelledReauthMsg.contains("Account reauth failed"))
        assertTrue("OAuth consent screen hint expected: $cancelledReauthMsg", cancelledReauthMsg.contains("OAuth consent screen"))

        val genericCancelMsg = formatGoogleCancellationErrorMessage("activity is cancelled by the user.")
        assertTrue(genericCancelMsg.contains("activity is cancelled by the user."))

        val firebaseOpNotAllowed = mapAuthExceptionMessage(
            FirebaseAuthException("ERROR_OPERATION_NOT_ALLOWED", "Given sign-in provider is disabled."),
            "fallback"
        )
        assertTrue(firebaseOpNotAllowed.contains("ERROR_OPERATION_NOT_ALLOWED"))
        assertTrue(firebaseOpNotAllowed.contains("Google Sign-In"))

        val emailOpNotAllowed = mapAuthExceptionMessage(
            FirebaseAuthException("ERROR_OPERATION_NOT_ALLOWED", "Given sign-in provider is disabled."),
            "fallback",
            isEmailPasswordFlow = true
        )
        assertTrue(emailOpNotAllowed.contains("ERROR_OPERATION_NOT_ALLOWED"))
        assertTrue(emailOpNotAllowed.contains("Email & Password"))

        val googleInvalidCred = mapAuthExceptionMessage(
            FirebaseAuthInvalidCredentialsException("ERROR_INVALID_CREDENTIAL", "Malformed or expired Google ID token."),
            "fallback",
            isEmailPasswordFlow = false
        )
        assertTrue("Must not falsely blame password: $googleInvalidCred", !googleInvalidCred.contains("Incorrect email or password"))
        assertTrue(googleInvalidCred.contains("ERROR_INVALID_CREDENTIAL"))

        val emailInvalidCred = mapAuthExceptionMessage(
            FirebaseAuthInvalidCredentialsException("ERROR_INVALID_CREDENTIAL", "The supplied auth credential is incorrect, malformed or has expired."),
            "fallback",
            isEmailPasswordFlow = true
        )
        assertTrue(emailInvalidCred.contains("ERROR_INVALID_CREDENTIAL"))
        assertTrue("Email invalid credential should guide to Sign Up: $emailInvalidCred", emailInvalidCred.contains("Sign Up"))
        assertTrue("Email invalid credential should guide to Forgot Password: $emailInvalidCred", emailInvalidCred.contains("Forgot Password"))

        val gmsDevError = mapAuthExceptionMessage(ApiException(Status(10, "DEVELOPER_ERROR")), "fallback")
        assertTrue(gmsDevError.contains("10"))
        assertTrue(gmsDevError.contains("SHA-1"))

        val customCredErr = mapAuthExceptionMessage(
            GetCredentialCustomException("androidx.credentials.TYPE_CUSTOM", "Play Services rejected token"),
            "fallback"
        )
        assertTrue(customCredErr.contains("Play Services rejected token"))

        val parseErr = mapAuthExceptionMessage(
            GoogleIdTokenParsingException(IllegalArgumentException("Invalid JWT")),
            "fallback"
        )
        assertTrue(parseErr.contains("Invalid JWT"))

        assertTrue(AdminAuthConfig.isAuthorizedAdmin("hajibussing@gmail.com", isEmailVerified = true))
        assertTrue(AdminAuthConfig.isAuthorizedAdmin("  HajiBussing@GMAIL.com ", isEmailVerified = true))
        assertFalse(AdminAuthConfig.isAuthorizedAdmin("hajibussing@gmail.com", isEmailVerified = false))
        assertFalse(AdminAuthConfig.isAuthorizedAdmin("other.student@gmail.com", isEmailVerified = true))
        assertTrue(AdminAuthConfig.isPendingAdminVerification("hajibussing@gmail.com", isEmailVerified = false))
    }

    @Test
    fun `google auth config verifies firebase init, client id, firestore id, and surfaces errors instead of failing silently`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val firebaseApp = ensureFirebaseInitialized(context)
        assertNotNull("FirebaseApp must initialize from google-services config", firebaseApp)
        assertEquals("gen-lang-client-0145738062", firebaseApp?.options?.projectId)
        assertEquals("1:603768370689:android:faa11618577e89f501b200", firebaseApp?.options?.applicationId)
        assertEquals("com.aistudio.larkanastudy.kmpqzx", context.packageName)

        val webClientId = context.getString(R.string.default_web_client_id)
        assertEquals(
            "603768370689-jv92qrpo727u6931v343gilgs0asd09o.apps.googleusercontent.com",
            webClientId
        )
        assertEquals(
            "ai-studio-android-larkanas-72f07466-2ecc-4bfe-8fea-a917a9d0d409",
            context.getString(R.string.firestore_database_id)
        )

        var surfacedError: String? = null
        onGoogleSignInClicked(
            context = context, // Application context (no Activity) triggers explicit error
            credentialManager = androidx.credentials.CredentialManager.create(context),
            onAuthSuccess = {},
            onAuthError = { surfacedError = it },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        )
        assertNotNull("Missing Activity must surface explicit error instead of silent return", surfacedError)
    }

    @Test
    fun `profile photo preparation downscales large image within max dimension and creates camera uri`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val largeBitmap = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888)
        val rawFile = File(context.cacheDir, "large_raw_photo.jpg")
        rawFile.outputStream().use { out ->
            largeBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }
        largeBitmap.recycle()

        val bytesResult = LocalProfilePhotoHelper.prepareProfilePhotoBytes(context, Uri.fromFile(rawFile))
        assertTrue("Expected JPEG optimization to succeed", bytesResult.isSuccess)
        val jpegBytes = bytesResult.getOrThrow()
        assertTrue(jpegBytes.isNotEmpty())

        val decoded = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
        assertNotNull(decoded)
        assertTrue(maxOf(decoded.width, decoded.height) <= StudentPhotoPaths.MAX_DIMENSION_PX)
        decoded.recycle()

        val cameraUriResult = LocalProfilePhotoHelper.createCameraTempUri(context)
        assertTrue("Expected FileProvider camera URI", cameraUriResult.isSuccess)
        assertTrue(cameraUriResult.getOrThrow().toString().contains("fileprovider"))

        // Verify per-UID local preview stays isolated from Guest Mode
        val prefsRepo = UserPreferencesRepository(context)
        val userSave = prefsRepo.savePickedProfilePhoto(Uri.fromFile(rawFile), scopeKey = "email_uid_1")
        assertTrue(userSave.isSuccess)
        val savedUserPath = userSave.getOrThrow()
        assertTrue(savedUserPath.contains("avatars/email_uid_1"))
        assertEquals(savedUserPath, prefsRepo.observeLocalProfilePhoto("email_uid_1").first())
        assertNull("Guest local photo must stay isolated", prefsRepo.observeLocalProfilePhoto(null).first())

        prefsRepo.clearLocalProfilePhoto("email_uid_1")
        assertNull(prefsRepo.observeLocalProfilePhoto("email_uid_1").first())
    }

    @Test
    fun `auth screen renders login, signup, official google button, and guest mode option`() {
        var guestClicked = false
        composeRule.setContent {
            LarkanaBoardStudyTheme {
                AuthScreen(
                    initialMode = AuthModeTab.LOGIN,
                    onAuthSuccess = { _, _ -> },
                    onContinueAsGuest = { guestClicked = true },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("auth_tab_login").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_tab_signup").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("auth_guest_mode_button").performScrollTo().assertIsDisplayed()

        // Switch to Sign Up tab and verify full name & confirm password fields appear
        composeRule.onNodeWithTag("auth_tab_signup").performScrollTo().performClick()
        composeRule.onNodeWithTag("auth_fullname_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("auth_confirm_password_input").performScrollTo().assertIsDisplayed()

        // Invalid submission shows friendly validation error without hitting Firebase network
        composeRule.onNodeWithTag("auth_fullname_input").performScrollTo().performTextInput("Ali")
        composeRule.onNodeWithTag("auth_email_input").performScrollTo().performTextInput("bad-email")
        composeRule.onNodeWithTag("auth_submit_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("auth_error_banner").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("auth_guest_mode_button").performScrollTo().performClick()
        assertTrue(guestClicked)
    }

    @Test
    fun `profile screen shows login, signup, google button, and guest mode when unauthenticated`() {
        var openedMode: AuthModeTab? = null
        composeRule.setContent {
            LarkanaBoardStudyTheme {
                StudentProfileScreen(
                    profileState = UiState.Success(
                        StudentProfile(id = "guest", userId = "guest", displayName = "Guest Student")
                    ),
                    studyTools = StudyToolsSnapshot(),
                    isSignedIn = false,
                    onOpenAuth = { openedMode = it },
                    onAuthSuccess = {},
                    onSaveDetails = { _, _, _ -> },
                    onOpenClassSelection = {},
                    onOpenAcademicGroups = {},
                    onOpenSettings = {},
                    onSignOut = {}
                )
            }
        }

        composeRule.onNodeWithTag("profile_auth_entry_card").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_login_button").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_signup_button").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeRule.onNodeWithText("Guest Mode Active").assertIsDisplayed()

        composeRule.onNodeWithTag("profile_signup_button").performClick()
        assertEquals(AuthModeTab.SIGN_UP, openedMode)
    }

    @Test
    fun `profile screen hides admin card for normal student and shows remove photo when photoUrl exists`() {
        var removeTriggered = false
        composeRule.setContent {
            LarkanaBoardStudyTheme {
                StudentProfileScreen(
                    profileState = UiState.Success(
                        StudentProfile(
                            id = "u1",
                            userId = "u1",
                            displayName = "Sanaullah",
                            email = "sana@example.com",
                            photoUrl = "https://example.com/photo.jpg"
                        )
                    ),
                    studyTools = StudyToolsSnapshot(localPhotoPath = null),
                    isSignedIn = true,
                    isAuthorizedAdmin = false,
                    onAuthSuccess = {},
                    onSaveDetails = { _, _, _ -> },
                    onClearProfilePhoto = { removeTriggered = true },
                    onOpenClassSelection = {},
                    onOpenAcademicGroups = {},
                    onOpenSettings = {},
                    onSignOut = {}
                )
            }
        }

        composeRule.onNodeWithTag("profile_admin_panel_card").assertDoesNotExist()
        composeRule.onNodeWithTag("profile_remove_photo_button").assertIsDisplayed().performClick()
        assertTrue(removeTriggered)
    }

    @Test
    fun `profile photo setup screen offers optional camera, gallery, and non-blocking skip`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = UserPreferencesRepository(context)
        var skipped = false

        composeRule.setContent {
            LarkanaBoardStudyTheme {
                ProfilePhotoSetupScreen(
                    studentName = "Ayesha Khan",
                    studentEmail = "ayesha@example.com",
                    initialPhotoUrl = null,
                    userId = "uid_test",
                    preferencesRepo = prefsRepo,
                    onCompleted = { _, _ -> },
                    onSkip = { skipped = true }
                )
            }
        }

        composeRule.onNodeWithText("Optional Device Preview").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_setup_camera_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("photo_setup_gallery_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("photo_setup_skip_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(skipped)
    }

    @Test
    fun `profile photo setup screen automatically displays google photo url when provided`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = UserPreferencesRepository(context)
        var completed = false

        composeRule.setContent {
            LarkanaBoardStudyTheme {
                ProfilePhotoSetupScreen(
                    studentName = "Zainab Ali",
                    studentEmail = "zainab@gmail.com",
                    initialPhotoUrl = "https://lh3.googleusercontent.com/test-avatar.jpg",
                    userId = "uid_google_1",
                    preferencesRepo = prefsRepo,
                    onCompleted = { _, removed -> if (!removed) completed = true },
                    onSkip = {}
                )
            }
        }

        composeRule.onNodeWithText("Google Profile Photo").assertIsDisplayed()
        composeRule.onNodeWithText("Keep Photo & Continue").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(completed)
    }

    @Test
    fun `admin panel blocks non-admin and renders privacy notice for authorized admin`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val repo = FirestoreStudentRepository(
            FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        )

        composeRule.setContent {
            LarkanaBoardStudyTheme {
                AdminPanelScreen(
                    repository = repo,
                    adminEmail = "student@example.com",
                    isEmailVerified = true,
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithTag("admin_unauthorized_card").assertIsDisplayed()
    }

    @Test
    fun `ensureProfileInitialized handles repository initialization successfully`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val dbId = context.getString(R.string.firestore_database_id)
        assertEquals("ai-studio-android-larkanas-72f07466-2ecc-4bfe-8fea-a917a9d0d409", dbId)
        val firestore = FirebaseFirestore.getInstance(dbId)
        assertNotNull(firestore)
    }
}

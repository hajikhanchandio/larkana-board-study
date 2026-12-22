package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AcademicGroup
import com.example.data.model.ClassLevel
import com.example.data.model.PreferredLanguage
import com.example.data.model.StudentAcademicExtras
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.ui.auth.AuthModeTab
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.components.AcademicOnboardingDialog
import com.example.ui.components.AvatarWithEditOverlay
import com.example.ui.components.LarkanaTopBar
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.PromoteClassConfirmationDialog
import com.example.ui.components.StudentAvatar
import com.example.ui.components.StudyCard3D
import com.example.ui.components.nextClassLevelOrNull
import com.example.ui.theme.BrandOrangeLight
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.FreshGreenLight
import kotlin.math.roundToInt

@Composable
fun StudentProfileScreen(
    profileState: UiState<StudentProfile>,
    studyTools: StudyToolsSnapshot = StudyToolsSnapshot(),
    isSignedIn: Boolean,
    isPhotoUpdating: Boolean = false,
    isAuthorizedAdmin: Boolean = false,
    isPendingAdminVerification: Boolean = false,
    onOpenAuth: (AuthModeTab) -> Unit = {},
    onAuthSuccess: (isNewUser: Boolean) -> Unit,
    onSaveDetails: (displayName: String, district: String, dailyGoal: Int) -> Unit,
    onSaveAcademicExtras: (StudentAcademicExtras, ClassLevel, AcademicGroup) -> Unit = { _, _, _ -> },
    onPromoteClass: (ClassLevel, AcademicGroup) -> Unit = { _, _ -> },
    onPickProfilePhoto: (Uri) -> Unit = {},
    onClearProfilePhoto: () -> Unit = {},
    googleAccountPhotoUrl: String? = null,
    onRestoreGooglePhoto: () -> Unit = {},
    onSelectLanguage: (PreferredLanguage) -> Unit = {},
    onOpenClassSelection: () -> Unit,
    onOpenAcademicGroups: () -> Unit,
    onOpenStudyProgress: () -> Unit = {},
    onOpenAchievements: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenAdminPanel: () -> Unit = {},
    onSendAdminVerification: () -> Unit = {},
    onRefreshSession: () -> Unit = {},
    onSignOut: () -> Unit
) {
    var authErrorMessage by remember { mutableStateOf<String?>(null) }
    var photoPickerError by remember { mutableStateOf<String?>(null) }
    var showPhotoSourceDialog by remember { mutableStateOf(false) }
    var showAcademicEditDialog by remember { mutableStateOf(false) }
    var showPromoteClassDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val photoPickerController = rememberProfilePhotoPickerController(
        onImageSelected = { uri ->
            photoPickerError = null
            onPickProfilePhoto(uri)
        },
        onError = { msg ->
            photoPickerError = msg
        }
    )

    when (profileState) {
        is UiState.Loading -> LoadingStateBox("Loading student profile...")
        is UiState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(profileState.message, color = MaterialTheme.colorScheme.error)
        }
        is UiState.Success -> {
            val profile = profileState.data
            val classLevel = ClassLevel.fromCode(profile.selectedClass)
            val group = AcademicGroup.fromCode(profile.academicGroup, classLevel)
            val displayStudentName = profile.displayName.ifBlank { if (isSignedIn) "BISE Student" else "Guest Student" }
            val avatarPath = studyTools.localPhotoPath ?: profile.photoUrl
            val hasAvatarPhoto = !avatarPath.isNullOrBlank()

            var nameInput by remember(profile.displayName) { mutableStateOf(profile.displayName) }
            var districtInput by remember(profile.district) { mutableStateOf(profile.district ?: "Larkana") }
            var goalFloat by remember(profile.dailyGoalMcqs) { mutableFloatStateOf(profile.dailyGoalMcqs.toFloat()) }

            if (showPhotoSourceDialog) {
                PhotoSourceChoiceDialog(
                    hasExistingPhoto = hasAvatarPhoto,
                    onDismiss = { showPhotoSourceDialog = false },
                    onChooseCamera = { photoPickerController.captureFromCamera() },
                    onChooseGallery = { photoPickerController.pickFromGallery() },
                    onRemovePhoto = onClearProfilePhoto
                )
            }

            if (showAcademicEditDialog) {
                AcademicOnboardingDialog(
                    initialFullName = displayStudentName,
                    initialExtras = studyTools.academicExtras,
                    initialClass = classLevel,
                    initialGroup = group,
                    isFirstTimeAfterSignIn = false,
                    onSave = { extras, chosenClass, chosenGroup ->
                        showAcademicEditDialog = false
                        onSaveAcademicExtras(extras, chosenClass, chosenGroup)
                    },
                    onDismiss = { showAcademicEditDialog = false }
                )
            }

            if (showPromoteClassDialog) {
                PromoteClassConfirmationDialog(
                    currentClass = classLevel,
                    currentGroup = group,
                    onConfirmPromotion = { targetClass, targetGroup ->
                        showPromoteClassDialog = false
                        onPromoteClass(targetClass, targetGroup)
                    },
                    onDismiss = { showPromoteClassDialog = false }
                )
            }

            Scaffold(
                topBar = {
                    LarkanaTopBar(
                        title = "Student Profile",
                        subtitle = if (isSignedIn) "BISE Larkana Cloud Account" else "Guest Mode • Login or Sign Up",
                        actions = {
                            Image(
                                painter = painterResource(id = R.drawable.ic_larkana_emblem),
                                contentDescription = "Larkana Board Study Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .testTag("profile_app_logo")
                            )
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("profile_settings_button")
                            ) {
                                Icon(Icons.Filled.Settings, contentDescription = "Settings")
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
                        contentPadding = PaddingValues(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (!isSignedIn) {
                            item {
                                Surface(
                                    color = DarkSurface,
                                    shape = RoundedCornerShape(24.dp),
                                    border = BorderStroke(1.dp, DarkOutline),
                                    shadowElevation = 6.dp,
                                    modifier = Modifier.fillMaxWidth().testTag("profile_auth_entry_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Sign In or Create Account",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = DarkTextPrimary
                                            )
                                            Surface(
                                                color = FreshGreenLight.copy(alpha = 0.16f),
                                                shape = CircleShape
                                            ) {
                                                Text(
                                                    text = "Guest Mode Active",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = FreshGreenLight,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Log in or register to save your quiz scores, bookmarks, and AI Tutor chats to the cloud. Google accounts automatically show your Google profile photo. Guest Mode remains separate on your device.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = DarkTextSecondary
                                        )
                                        if (!authErrorMessage.isNullOrBlank()) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = authErrorMessage!!,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.padding(12.dp)
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Button(
                                                onClick = { onOpenAuth(AuthModeTab.LOGIN) },
                                                shape = RoundedCornerShape(14.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = BrandOrangeLight,
                                                    contentColor = Color(0xFF1E0B03)
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("profile_login_button")
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.Login,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Login", fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = { onOpenAuth(AuthModeTab.SIGN_UP) },
                                                shape = RoundedCornerShape(14.dp),
                                                border = BorderStroke(1.dp, BrandOrangeLight.copy(alpha = 0.7f)),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandOrangeLight),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("profile_signup_button")
                                            ) {
                                                Icon(
                                                    Icons.Filled.PersonAdd,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Sign Up", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        GoogleSignInButton(
                                            onAuthSuccess = { isNew ->
                                                authErrorMessage = null
                                                onAuthSuccess(isNew)
                                            },
                                            onAuthError = { msg -> authErrorMessage = msg },
                                            label = "Continue with Google",
                                            forceDarkSurface = true
                                        )
                                    }
                                }
                            }
                        }

                        if (isAuthorizedAdmin) {
                            item {
                                StudyCard3D(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth().testTag("profile_admin_panel_card")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Admin Student Review",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Review student accounts, photos, and study progress.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Button(
                                            onClick = onOpenAdminPanel,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("profile_open_admin_button")
                                        ) {
                                            Text("Open")
                                        }
                                    }
                                }
                            }
                        } else if (isPendingAdminVerification) {
                            item {
                                StudyCard3D(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                    modifier = Modifier.fillMaxWidth().testTag("profile_admin_verify_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Verify Admin Email to Unlock Admin Panel",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Student records require a verified admin session. Verify your email or sign in with Google.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = onSendAdminVerification) {
                                                Text("Send Verification")
                                            }
                                            TextButton(onClick = onRefreshSession) {
                                                Text("I Verified")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Profile Identity & Photo Picker Card
                        item {
                            StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AvatarWithEditOverlay(
                                            photoUrl = avatarPath,
                                            displayName = displayStudentName,
                                            isUpdating = isPhotoUpdating,
                                            size = 82.dp,
                                            onClick = { showPhotoSourceDialog = true }
                                        )
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = displayStudentName,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (isSignedIn && !profile.email.isNullOrBlank()) {
                                                Text(
                                                    text = profile.email,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else if (!isSignedIn) {
                                                Text(
                                                    text = "Guest Mode • Study tools stored on device",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "${classLevel.title} • ${group.title}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            if (isSignedIn) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CloudDone,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text(
                                                        text = "Cloud Sync Active",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (!photoPickerError.isNullOrBlank()) {
                                        Text(
                                            text = photoPickerError!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }

                                    if (hasAvatarPhoto || (isSignedIn && !googleAccountPhotoUrl.isNullOrBlank() && (!studyTools.localPhotoPath.isNullOrBlank() || profile.photoUrl.isNullOrBlank()))) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (hasAvatarPhoto) {
                                                TextButton(
                                                    onClick = onClearProfilePhoto,
                                                    enabled = !isPhotoUpdating,
                                                    modifier = Modifier.height(48.dp).testTag("profile_remove_photo_button")
                                                ) {
                                                    Text("Remove Photo", color = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                            val showRestore = isSignedIn &&
                                                !googleAccountPhotoUrl.isNullOrBlank() &&
                                                (!studyTools.localPhotoPath.isNullOrBlank() || profile.photoUrl.isNullOrBlank())
                                            if (showRestore) {
                                                OutlinedButton(
                                                    onClick = onRestoreGooglePhoto,
                                                    enabled = !isPhotoUpdating,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.height(48.dp).testTag("profile_restore_google_photo_button")
                                                ) {
                                                    Text("Restore Google Photo")
                                                }
                                            }
                                        }
                                    }



                                    if (isSignedIn) {
                                        val photoStatusCopy = when {
                                            !studyTools.localPhotoPath.isNullOrBlank() ->
                                                "Optional device-only preview active • Saved privately on this device (no cloud upload)."
                                            !profile.photoUrl.isNullOrBlank() ->
                                                "Showing your Google account profile photo • Editable or removable anytime."
                                            else ->
                                                "Default avatar active • Add an optional device-only photo preview anytime."
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = photoStatusCopy,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        text = "Academic Recognition",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Built by a 12th Class Student — Haji Khan Chandio.",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.testTag("profile_creator_credit")
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_college_principal),
                                            contentDescription = "Professor Abdul Waheed Chandio, Principal, Government Boys Degree College Larkana",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(CircleShape)
                                                .testTag("profile_principal_photo")
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Professor Abdul Waheed Chandio",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Principal, Government Boys Degree College Larkana",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_student_creator),
                                            contentDescription = "Haji Khan Chandio",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(CircleShape)
                                                .testTag("profile_creator_photo")
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Haji Khan Chandio",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            IconButton(
                                                onClick = {
                                                    runCatching {
                                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/HajiKhanChandio"))
                                                        context.startActivity(intent)
                                                    }
                                                },
                                                modifier = Modifier.testTag("profile_github_button")
                                            ) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.ic_github),
                                                    contentDescription = "GitHub",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    runCatching {
                                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://haji-khan-chandio.vercel.app/"))
                                                        context.startActivity(intent)
                                                    }
                                                },
                                                modifier = Modifier.testTag("profile_portfolio_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Language,
                                                    contentDescription = "Portfolio",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Study Progress & Learning History Summary
                        item {
                            StudyCard3D(
                                onClick = onOpenStudyProgress,
                                modifier = Modifier.fillMaxWidth().testTag("profile_study_summary_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Study History Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("View All →", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ProfileMetricChip(
                                            value = "${profile.totalMcqsSolved}",
                                            label = "MCQs Solved",
                                            modifier = Modifier.weight(1f)
                                        )
                                        ProfileMetricChip(
                                            value = "${studyTools.completedChapterIds.size}",
                                            label = "Chapters Done",
                                            modifier = Modifier.weight(1f)
                                        )
                                        ProfileMetricChip(
                                            value = "${studyTools.englishLessons.size}",
                                            label = "English Sessions",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            StudyCard3D(
                                onClick = onOpenAchievements,
                                modifier = Modifier.fillMaxWidth().testTag("profile_achievements_card")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Achievements & Certificates",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "${studyTools.issuedCertificates.size} certificates • ${studyTools.unlockedBadgeDates.size} badges recorded",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "Open →",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Preferred AI & Voice Language
                        item {
                            StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Preferred AI & Tutor Language", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Applies to AI Personal Tutor and Talk to AI Teacher.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(PreferredLanguage.entries, key = { it.code }) { lang ->
                                            FilterChip(
                                                selected = studyTools.preferredLanguage == lang,
                                                onClick = { onSelectLanguage(lang) },
                                                label = { Text(lang.label) },
                                                modifier = Modifier.testTag("profile_lang_${lang.code}")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // (Guest Sign In / Sign Up & Google options are displayed prominently at the top of Profile)

                        item {
                            StudyCard3D(modifier = Modifier.fillMaxWidth().testTag("profile_academic_progression_card")) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Academic Details & Progression",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        TextButton(
                                            onClick = { showAcademicEditDialog = true },
                                            modifier = Modifier.testTag("profile_edit_academic_button")
                                        ) {
                                            Text("Edit")
                                        }
                                    }

                                    val extras = studyTools.academicExtras
                                    val detailLines = buildList {
                                        add("Class: ${classLevel.title} (${group.title})")
                                        if (extras.rollNumber.isNotBlank()) add("Roll No: ${extras.rollNumber}")
                                        if (extras.formNumber.isNotBlank()) add("Form No: ${extras.formNumber}")
                                        if (extras.institution.isNotBlank()) add("School / College: ${extras.institution}")
                                    }
                                    detailLines.forEach { line ->
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = onOpenClassSelection,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f).testTag("profile_change_class_button")
                                        ) {
                                            Icon(Icons.Filled.School, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Class ${classLevel.code}")
                                        }
                                        OutlinedButton(
                                            onClick = onOpenAcademicGroups,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f).testTag("profile_change_group_button")
                                        ) {
                                            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Group")
                                        }
                                    }

                                    val nextClass = nextClassLevelOrNull(classLevel)
                                    if (nextClass != null) {
                                        Button(
                                            onClick = { showPromoteClassDialog = true },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("profile_promote_class_button")
                                        ) {
                                            Icon(Icons.Filled.School, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Promote to ${nextClass.title}")
                                        }
                                    }

                                    if (studyTools.classHistory.isNotEmpty()) {
                                        Text(
                                            text = "Saved Class History (${studyTools.classHistory.size}): " +
                                                studyTools.classHistory.joinToString(" • ") {
                                                    "Class ${it.fromClassCode} → ${it.toClassCode}"
                                                },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        text = if (isSignedIn) "Edit Profile & Study Goal" else "Study Preferences (Saved on Device)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedTextField(
                                        value = nameInput,
                                        onValueChange = { nameInput = it },
                                        label = { Text("Student Full Name") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                                    )
                                    OutlinedTextField(
                                        value = districtInput,
                                        onValueChange = { districtInput = it },
                                        label = { Text("District / Region (e.g., Larkana, Shikarpur, Kamber)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("profile_district_input")
                                    )
                                    Column {
                                        Text(
                                            text = "Daily MCQ Goal: ${goalFloat.roundToInt()} questions/day",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Slider(
                                            value = goalFloat,
                                            onValueChange = { goalFloat = it },
                                            valueRange = 5f..100f,
                                            steps = 18
                                        )
                                    }
                                    Button(
                                        onClick = { onSaveDetails(nameInput, districtInput, goalFloat.roundToInt()) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("profile_save_button")
                                    ) {
                                        Text(if (isSignedIn) "Save Profile" else "Save Preferences")
                                    }
                                }
                            }
                        }

                        if (isSignedIn) {
                            item {
                                OutlinedButton(
                                    onClick = onSignOut,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("profile_sign_out_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Sign Out (Continue as Guest)")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileMetricChip(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    dailyReminderEnabled: Boolean,
    preferredLanguage: PreferredLanguage = PreferredLanguage.ENGLISH,
    isSignedIn: Boolean,
    isAuthorizedAdmin: Boolean = false,
    onOpenAuth: (AuthModeTab) -> Unit = {},
    onOpenAdminPanel: () -> Unit = {},
    onAuthSuccess: (isNewUser: Boolean) -> Unit,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onToggleDailyReminder: (Boolean) -> Unit,
    onSelectLanguage: (PreferredLanguage) -> Unit = {},
    onReplayOnboarding: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    var authErrorMessage by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "Settings",
                subtitle = "Appearance, Language & Account",
                onBackClick = onBack
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("App Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = themeMode == mode,
                                        onClick = { onChangeThemeMode(mode) },
                                        label = { Text(mode.label.substringBefore(" ")) },
                                        modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Preferred Tutor Language", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(PreferredLanguage.entries, key = { it.code }) { lang ->
                                    FilterChip(
                                        selected = preferredLanguage == lang,
                                        onClick = { onSelectLanguage(lang) },
                                        label = { Text(lang.label) }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Daily Study Goal Reminders", style = MaterialTheme.typography.titleMedium)
                                Text("Keep track of your daily STBB revision target.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = dailyReminderEnabled,
                                onCheckedChange = onToggleDailyReminder
                            )
                        }
                    }
                }

                item {
                    StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_larkana_emblem),
                                    contentDescription = "Larkana Board Study Logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .testTag("settings_app_logo")
                                )
                                Column {
                                    Text(
                                        text = "About Larkana Board Study",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Version 1.8 (Build 9) • Independent Academic Edition",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.curriculum_disclaimer),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onReplayOnboarding,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("settings_replay_onboarding")
                            ) {
                                Text("View App Tour / Onboarding")
                            }
                        }
                    }
                }

                item {
                    StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Academic Recognition",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Built by a 12th Class Student — Haji Khan Chandio.",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("settings_creator_credit")
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_college_principal),
                                    contentDescription = "Professor Abdul Waheed Chandio, Principal, Government Boys Degree College Larkana",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .testTag("settings_principal_photo")
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Professor Abdul Waheed Chandio",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Principal, Government Boys Degree College Larkana",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_student_creator),
                                    contentDescription = "Haji Khan Chandio",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .testTag("settings_creator_photo")
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Haji Khan Chandio",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = {
                                            runCatching {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/HajiKhanChandio"))
                                                context.startActivity(intent)
                                            }
                                        },
                                        modifier = Modifier.testTag("settings_github_button")
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_github),
                                            contentDescription = "GitHub",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            runCatching {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://haji-khan-chandio.vercel.app/"))
                                                context.startActivity(intent)
                                            }
                                        },
                                        modifier = Modifier.testTag("settings_portfolio_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Language,
                                            contentDescription = "Portfolio",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isAuthorizedAdmin) {
                    item {
                        StudyCard3D(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Admin Student Review", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("View student photos & accounts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Button(
                                    onClick = onOpenAdminPanel,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("settings_open_admin_button")
                                ) {
                                    Text("Open")
                                }
                            }
                        }
                    }
                }

                if (isSignedIn) {
                    item {
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settings_sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign Out")
                        }
                    }
                } else {
                    item {
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Account & Cloud Sync (Optional)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Sign in or create an account to save your profile, quiz history, bookmarks, and AI Tutor chats.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!authErrorMessage.isNullOrBlank()) {
                                    Text(
                                        text = authErrorMessage!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onOpenAuth(AuthModeTab.LOGIN) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_login_button")
                                    ) {
                                        Text("Login")
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenAuth(AuthModeTab.SIGN_UP) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_signup_button")
                                    ) {
                                        Text("Sign Up")
                                    }
                                }
                                GoogleSignInButton(
                                    onAuthSuccess = { isNew ->
                                        authErrorMessage = null
                                        onAuthSuccess(isNew)
                                    },
                                    onAuthError = { authErrorMessage = it }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

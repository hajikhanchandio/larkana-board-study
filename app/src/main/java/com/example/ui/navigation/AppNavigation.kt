package com.example.ui.navigation

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.firebase.FirebaseLiveVoiceEngine
import com.example.data.firebase.FirestoreStudentRepository
import com.example.data.firebase.GeminiTutorRepository
import com.example.data.firebase.sanitizeErrorForStudent
import com.example.data.model.AcademicGroup
import com.example.data.model.ClassHistoryEntry
import com.example.data.model.ClassLevel
import com.example.data.model.StudentAcademicExtras
import com.example.ui.components.AcademicOnboardingDialog
import com.example.data.model.QuizMode
import com.example.data.model.SavedQuestionItem
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.preferences.UserPreferencesRepository
import com.example.ui.auth.AdminAuthConfig
import com.example.ui.auth.AuthModeTab
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOutStudent
import androidx.compose.foundation.isSystemInDarkTheme
import com.example.ui.screens.AcademicGroupsScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AchievementsCertificatesScreen
import com.example.ui.screens.AiPersonalTutorScreen
import com.example.ui.screens.BoardResultsScreen
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.ClassSelectionScreen
import com.example.ui.screens.CoursesScreen
import com.example.ui.screens.EnglishTeacherScreen
import com.example.ui.screens.ExamPreparationScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.McqPracticeScreen
import com.example.ui.screens.MonthlyTestsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PastPapersScreen
import com.example.ui.screens.ProfilePhotoSetupScreen
import com.example.ui.screens.ResultAnalysisScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StudentProfileScreen
import com.example.ui.screens.StudyNotesScreen
import com.example.ui.screens.StudyProgressScreen
import com.example.ui.screens.SubjectsAndChaptersScreen
import com.example.ui.screens.TextbookLibraryScreen
import com.example.ui.screens.VoiceTeacherScreen
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandOrangeLight
import com.example.ui.theme.FreshGreen
import com.example.ui.theme.FreshGreenLight
import com.example.ui.theme.WarmGold
import com.example.ui.viewmodel.AiTutorViewModel
import com.example.ui.viewmodel.EnglishTeacherViewModel
import com.example.ui.viewmodel.FirestoreTutorChatStore
import com.example.ui.viewmodel.GuestTutorChatStore
import com.example.ui.viewmodel.GuestViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.McqPracticeViewModel
import com.example.ui.viewmodel.VoiceTeacherViewModel
import android.util.Log
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.example.ui.auth.findActivity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object NavRoutes {
    const val HOME = "home_dashboard"
    const val CLASS_SELECTION = "class_selection"
    const val ACADEMIC_GROUPS = "academic_groups"
    const val SUBJECTS = "subjects_chapters"
    const val STUDY_NOTES = "study_notes/{subjectId}/{chapterId}"
    const val MCQ_PRACTICE = "mcq_practice?subjectId={subjectId}&chapterTitle={chapterTitle}"
    const val EXAM_PREP = "exam_preparation"
    const val PAST_PAPERS = "past_papers"
    const val MONTHLY_TESTS = "monthly_tests"
    const val AI_TUTOR = "ai_tutor?prompt={prompt}"
    const val TALK_TO_TEACHER = "voice_teacher"
    const val ENGLISH_TEACHER = "english_teacher"
    const val BOARD_RESULTS = "board_results"
    const val RESULT_ANALYSIS = "result_analysis"
    const val TEXTBOOK_LIBRARY = "textbook_library"
    const val FREE_COURSES = "free_courses"
    const val ACHIEVEMENTS = "achievements_certificates"
    const val STUDY_PROGRESS = "study_progress"
    const val BOOKMARKS = "bookmarks"
    const val PROFILE = "student_profile"
    const val SETTINGS = "settings"
    const val AUTH = "auth_portal?mode={mode}"
    const val ADMIN_PANEL = "admin_panel"

    fun notes(subjectId: String, chapterId: String): String =
        "study_notes/${Uri.encode(subjectId)}/${Uri.encode(chapterId)}"

    fun mcqPractice(subjectId: String? = null, chapterTitle: String? = null): String {
        val s = subjectId?.let { Uri.encode(it) } ?: ""
        val c = chapterTitle?.let { Uri.encode(it) } ?: ""
        return "mcq_practice?subjectId=$s&chapterTitle=$c"
    }

    fun aiTutor(prompt: String? = null): String {
        val p = prompt?.let { Uri.encode(it) } ?: ""
        return "ai_tutor?prompt=$p"
    }

    fun auth(mode: AuthModeTab = AuthModeTab.LOGIN): String =
        "auth_portal?mode=${mode.name}"
}

private data class BottomTabItem(
    val route: String,
    val basePrefix: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val lightAccent: Color,
    val darkAccent: Color,
    val avatarDrawableRes: Int? = null
)

@Composable
fun LarkanaAppRoot(
    preferencesRepo: UserPreferencesRepository,
    themeMode: ThemeMode,
    dailyReminderEnabled: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showSplash by remember { mutableStateOf(true) }
    var forceOnboarding by remember { mutableStateOf(false) }
    val hasCompletedOnboarding by preferencesRepo.hasCompletedOnboarding
        .collectAsStateWithLifecycle(initialValue = true)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var authRefreshTick by remember { mutableStateOf(0) }
    var pendingPhotoSetupForUid by remember { mutableStateOf<String?>(null) }
    var pendingRegistrationName by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope
        )
    }

    val authLifecycleScope = (context.findActivity() as? LifecycleOwner)?.lifecycleScope ?: scope

    fun handleAuthSuccess(isNewRegistration: Boolean, fullName: String?) {
        val authedUser = Firebase.auth.currentUser
        currentUser = authedUser
        val resolvedName = fullName?.trim()?.takeIf { it.isNotBlank() } ?: authedUser?.displayName
        pendingRegistrationName = resolvedName
        Log.d(
            "GoogleAuth",
            "AppNavigation.handleAuthSuccess: uid=${authedUser?.uid}, isNewRegistration=$isNewRegistration, email=${authedUser?.email}"
        )
        if (authedUser != null) {
            if (isNewRegistration) {
                pendingPhotoSetupForUid = authedUser.uid
            }
            authLifecycleScope.launch {
                withContext(NonCancellable) {
                    val appContext = context.applicationContext
                    val db = FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
                    FirestoreStudentRepository(db).ensureProfileInitialized(
                        displayName = resolvedName,
                        email = authedUser.email,
                        photoUrl = authedUser.photoUrl?.toString()
                    )
                }
            }
        }
    }

    val activeUser = currentUser
    val shouldShowPhotoSetup = pendingPhotoSetupForUid != null &&
        activeUser != null &&
        activeUser.uid == pendingPhotoSetupForUid

    when {
        showSplash -> {
            SplashScreen(onSplashFinished = { showSplash = false })
        }
        !hasCompletedOnboarding || forceOnboarding -> {
            OnboardingScreen(
                onFinished = {
                    forceOnboarding = false
                    scope.launch { preferencesRepo.setOnboardingCompleted(true) }
                }
            )
        }
        shouldShowPhotoSetup -> {
            val signedInUser = activeUser!!
            ProfilePhotoSetupScreen(
                studentName = pendingRegistrationName ?: signedInUser.displayName ?: "BISE Student",
                studentEmail = signedInUser.email,
                initialPhotoUrl = signedInUser.photoUrl?.toString(),
                userId = signedInUser.uid,
                preferencesRepo = preferencesRepo,
                onCompleted = { _, removedExistingPhoto ->
                    if (removedExistingPhoto) {
                        scope.launch {
                            val appCtx = context.applicationContext
                            val db = FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
                            FirestoreStudentRepository(db).updateProfilePhotoUrl(null)
                        }
                    }
                    pendingPhotoSetupForUid = null
                },
                onSkip = {
                    pendingPhotoSetupForUid = null
                }
            )
        }
        else -> {
            key(activeUser?.uid ?: "guest", authRefreshTick) {
                LarkanaMainShell(
                    preferencesRepo = preferencesRepo,
                    userId = activeUser?.uid,
                    userDisplayName = pendingRegistrationName?.takeIf { it.isNotBlank() } ?: activeUser?.displayName,
                    userEmail = activeUser?.email,
                    userPhotoUrl = activeUser?.photoUrl?.toString(),
                    isEmailVerified = activeUser?.isEmailVerified == true,
                    themeMode = themeMode,
                    dailyReminderEnabled = dailyReminderEnabled,
                    onAuthSuccess = ::handleAuthSuccess,
                    onRefreshSession = {
                        scope.launch {
                            runCatching { Firebase.auth.currentUser?.reload()?.await() }
                            currentUser = Firebase.auth.currentUser
                            authRefreshTick++
                        }
                    },
                    onChangeThemeMode = { mode -> scope.launch { preferencesRepo.setThemeMode(mode) } },
                    onToggleReminder = { enabled -> scope.launch { preferencesRepo.setDailyReminderEnabled(enabled) } },
                    onReplayOnboarding = { forceOnboarding = true },
                    onSignOut = {
                        pendingPhotoSetupForUid = null
                        pendingRegistrationName = null
                        signOutStudent(credentialManager, scope) {
                            currentUser = null
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun LarkanaMainShell(
    preferencesRepo: UserPreferencesRepository,
    userId: String?,
    userDisplayName: String?,
    userEmail: String?,
    userPhotoUrl: String?,
    isEmailVerified: Boolean,
    themeMode: ThemeMode,
    dailyReminderEnabled: Boolean,
    onAuthSuccess: (isNewRegistration: Boolean, fullName: String?) -> Unit,
    onRefreshSession: () -> Unit,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onReplayOnboarding: () -> Unit,
    onSignOut: () -> Unit
) {
    val activeUid = userId?.takeIf { it.isNotBlank() }
    val isSignedIn = activeUid != null
    val isAuthorizedAdmin = isSignedIn && AdminAuthConfig.isAuthorizedAdmin(userEmail, isEmailVerified)
    val isPendingAdminVerification = isSignedIn && AdminAuthConfig.isPendingAdminVerification(userEmail, isEmailVerified)
    val scope = rememberCoroutineScope()
    val mainViewModel: MainViewModel? = if (activeUid != null) {
        viewModel(
            key = activeUid,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    MainViewModel(FirestoreStudentRepository(db), activeUid)
                }
            }
        )
    } else {
        null
    }

    val guestViewModel: GuestViewModel? = if (!isSignedIn) {
        viewModel(
            key = "guest",
            factory = viewModelFactory {
                initializer { GuestViewModel(preferencesRepo) }
            }
        )
    } else {
        null
    }

    val appContext = LocalContext.current.applicationContext
    val studentRepo = remember(appContext) {
        val databaseId = appContext.getString(R.string.firestore_database_id)
        FirestoreStudentRepository(FirebaseFirestore.getInstance(databaseId))
    }
    val sharedGeminiRepo = remember(appContext) { GeminiTutorRepository(appContext) }

    val mcqViewModel: McqPracticeViewModel = viewModel(
        key = "mcq_${userId ?: "guest"}",
        factory = viewModelFactory {
            initializer {
                McqPracticeViewModel(sharedGeminiRepo)
            }
        }
    )
    val tutorViewModel: AiTutorViewModel = viewModel(
        key = "tutor_${userId ?: "guest"}",
        factory = viewModelFactory {
            initializer {
                val store = if (activeUid != null) {
                    val databaseId = appContext.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    FirestoreTutorChatStore(FirestoreStudentRepository(db), activeUid)
                } else {
                    GuestTutorChatStore(preferencesRepo)
                }
                AiTutorViewModel(sharedGeminiRepo, store)
            }
        }
    )
    val voiceTeacherViewModel: VoiceTeacherViewModel = viewModel(
        key = "voice_${userId ?: "guest"}",
        factory = viewModelFactory {
            initializer {
                val liveEngine = FirebaseLiveVoiceEngine(appContext, sharedGeminiRepo)
                VoiceTeacherViewModel(sharedGeminiRepo, liveEngine)
            }
        }
    )
    val englishTeacherViewModel: EnglishTeacherViewModel = viewModel(
        key = "english_${userId ?: "guest"}",
        factory = viewModelFactory {
            initializer {
                EnglishTeacherViewModel(sharedGeminiRepo, preferencesRepo)
            }
        }
    )

    LaunchedEffect(userId) {
        mainViewModel?.ensureInitialized(userDisplayName, userEmail, userPhotoUrl)
    }

    val profileState by (mainViewModel?.profileState ?: guestViewModel!!.profileState).collectAsStateWithLifecycle()
    val attemptsState by (mainViewModel?.attemptsState ?: guestViewModel!!.attemptsState).collectAsStateWithLifecycle()
    val bookmarksState by (mainViewModel?.bookmarksState ?: guestViewModel!!.bookmarksState).collectAsStateWithLifecycle()
    val studyGoalsState by (mainViewModel?.studyGoalsState ?: guestViewModel!!.studyGoalsState).collectAsStateWithLifecycle()
    val statusMessage by (mainViewModel?.statusMessage ?: guestViewModel!!.statusMessage).collectAsStateWithLifecycle()
    val studyTools by preferencesRepo.studyToolsSnapshot.collectAsStateWithLifecycle(
        initialValue = StudyToolsSnapshot()
    )
    val scopedLocalPhotoPath by remember(activeUid, preferencesRepo) {
        preferencesRepo.observeLocalProfilePhoto(activeUid)
    }.collectAsStateWithLifecycle(initialValue = null)
    val scopedAcademicExtras by remember(activeUid, preferencesRepo) {
        preferencesRepo.observeAcademicExtras(activeUid)
    }.collectAsStateWithLifecycle(initialValue = StudentAcademicExtras())
    val scopedClassHistory by remember(activeUid, preferencesRepo) {
        preferencesRepo.observeClassHistory(activeUid)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val effectiveStudyTools = remember(studyTools, scopedLocalPhotoPath, scopedAcademicExtras, scopedClassHistory) {
        studyTools.copy(
            localPhotoPath = scopedLocalPhotoPath,
            academicExtras = scopedAcademicExtras,
            classHistory = scopedClassHistory
        )
    }
    val isPhotoUpdating by (mainViewModel?.isPhotoUpdating ?: remember { MutableStateFlow(false) })
        .collectAsStateWithLifecycle()

    var dismissedAcademicOnboardingForUid by remember { mutableStateOf<String?>(null) }
    val loadedProfileForOnboarding = (profileState as? UiState.Success)?.data
    if (isSignedIn &&
        activeUid != null &&
        loadedProfileForOnboarding != null &&
        !scopedAcademicExtras.onboardingCompleted &&
        dismissedAcademicOnboardingForUid != activeUid
    ) {
        val currentCls = ClassLevel.fromCode(loadedProfileForOnboarding.selectedClass)
        val currentGrp = AcademicGroup.fromCode(loadedProfileForOnboarding.academicGroup, currentCls)
        AcademicOnboardingDialog(
            initialFullName = loadedProfileForOnboarding.displayName.ifBlank { userDisplayName.orEmpty() },
            initialExtras = scopedAcademicExtras,
            initialClass = currentCls,
            initialGroup = currentGrp,
            isFirstTimeAfterSignIn = true,
            onSave = { extras, chosenClass, chosenGroup ->
                dismissedAcademicOnboardingForUid = activeUid
                scope.launch {
                    preferencesRepo.saveAcademicExtras(extras, activeUid)
                    val combinedName = listOf(extras.firstName, extras.lastName)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                    mainViewModel?.updateProfileDetails(
                        combinedName.ifBlank { loadedProfileForOnboarding.displayName },
                        loadedProfileForOnboarding.district.orEmpty().ifBlank { "Larkana" },
                        loadedProfileForOnboarding.dailyGoalMcqs.toInt()
                    )
                    mainViewModel?.updateClassAndGroup(chosenClass, chosenGroup)
                }
            },
            onDismiss = {
                dismissedAcademicOnboardingForUid = activeUid
            }
        )
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            mainViewModel?.clearStatusMessage() ?: guestViewModel?.clearStatusMessage()
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: NavRoutes.HOME

    val isDarkNav = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val tabs = listOf(
        BottomTabItem(
            route = NavRoutes.HOME,
            basePrefix = "home_dashboard",
            label = "Home",
            selectedIcon = Icons.Filled.Home,
            unselectedIcon = Icons.Outlined.Home,
            lightAccent = BrandOrange,
            darkAccent = BrandOrangeLight,
            avatarDrawableRes = R.drawable.ic_nav_home_color
        ),
        BottomTabItem(
            route = NavRoutes.SUBJECTS,
            basePrefix = "subjects_chapters",
            label = "Subjects",
            selectedIcon = Icons.Filled.MenuBook,
            unselectedIcon = Icons.Outlined.MenuBook,
            lightAccent = Color(0xFF0284C7),
            darkAccent = Color(0xFF38BDF8),
            avatarDrawableRes = R.drawable.ic_nav_subjects_color
        ),
        BottomTabItem(
            route = NavRoutes.mcqPractice(),
            basePrefix = "mcq_practice",
            label = "Practice",
            selectedIcon = Icons.Filled.Quiz,
            unselectedIcon = Icons.Outlined.Quiz,
            lightAccent = FreshGreen,
            darkAccent = FreshGreenLight,
            avatarDrawableRes = R.drawable.ic_nav_practice_color
        ),
        BottomTabItem(
            route = NavRoutes.aiTutor(),
            basePrefix = "ai_tutor",
            label = "AI Tutor",
            selectedIcon = Icons.Filled.School,
            unselectedIcon = Icons.Outlined.School,
            lightAccent = WarmGold,
            darkAccent = Color(0xFFFBBF24),
            avatarDrawableRes = R.drawable.img_ai_tutor_avatar
        ),
        BottomTabItem(
            route = NavRoutes.PROFILE,
            basePrefix = "student_profile",
            label = "Profile",
            selectedIcon = Icons.Filled.Person,
            unselectedIcon = Icons.Outlined.Person,
            lightAccent = Color(0xFF7C3AED),
            darkAccent = Color(0xFFA78BFA),
            avatarDrawableRes = R.drawable.ic_nav_profile_color
        )
    )

    val showChromeNav = tabs.any { currentRoute.startsWith(it.basePrefix) }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showChromeNav && !useRail) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                        shadowElevation = 10.dp
                    ) {
                        androidx.compose.foundation.layout.Column {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            NavigationBar(
                                containerColor = Color.Transparent,
                                tonalElevation = 0.dp
                            ) {
                                tabs.forEach { tab ->
                                    val selected = currentRoute.startsWith(tab.basePrefix)
                                    val accent = if (isDarkNav) tab.darkAccent else tab.lightAccent
                                    val iconScale by animateFloatAsState(
                                        targetValue = if (selected) 1.12f else 0.96f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        ),
                                        label = "nav_scale_${tab.basePrefix}"
                                    )
                                    val iconLift by animateDpAsState(
                                        targetValue = if (selected) (-2).dp else 0.dp,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        ),
                                        label = "nav_lift_${tab.basePrefix}"
                                    )
                                    val labelColor by animateColorAsState(
                                        targetValue = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        label = "nav_label_${tab.basePrefix}"
                                    )
                                    val pillBg by animateColorAsState(
                                        targetValue = if (selected) accent.copy(alpha = if (isDarkNav) 0.24f else 0.14f) else Color.Transparent,
                                        label = "nav_pill_${tab.basePrefix}"
                                    )

                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopTab(tab.route) },
                                        colors = NavigationBarItemDefaults.colors(
                                            indicatorColor = Color.Transparent,
                                            selectedIconColor = accent,
                                            unselectedIconColor = accent,
                                            selectedTextColor = accent,
                                            unselectedTextColor = labelColor
                                        ),
                                        icon = {
                                            Box(
                                                modifier = Modifier
                                                    .offset(y = iconLift)
                                                    .scale(iconScale)
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(15.dp))
                                                    .background(pillBg)
                                                    .then(
                                                        if (selected) {
                                                            Modifier.shadow(
                                                                elevation = 6.dp,
                                                                shape = CircleShape,
                                                                ambientColor = accent.copy(alpha = 0.45f),
                                                                spotColor = accent.copy(alpha = 0.45f)
                                                            )
                                                        } else {
                                                            Modifier
                                                        }
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                val drawableId = tab.avatarDrawableRes
                                                if (drawableId != null) {
                                                    Image(
                                                        painter = painterResource(id = drawableId),
                                                        contentDescription = tab.label,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .size(if (selected) 36.dp else 32.dp)
                                                            .clip(CircleShape)
                                                            .then(
                                                                if (selected) {
                                                                    Modifier.border(
                                                                        width = 2.dp,
                                                                        color = accent.copy(alpha = 0.9f),
                                                                        shape = CircleShape
                                                                    )
                                                                } else {
                                                                    Modifier.alpha(0.9f)
                                                                }
                                                            )
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label,
                                                        tint = accent,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                color = labelColor,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                            )
                                        },
                                        modifier = Modifier.testTag("nav_tab_${tab.basePrefix}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (showChromeNav && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute.startsWith(tab.basePrefix)
                            val accent = if (isDarkNav) tab.darkAccent else tab.lightAccent
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.1f else 0.96f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "rail_scale_${tab.basePrefix}"
                            )
                            val labelColor by animateColorAsState(
                                targetValue = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                label = "rail_label_${tab.basePrefix}"
                            )
                            val pillBg by animateColorAsState(
                                targetValue = if (selected) accent.copy(alpha = if (isDarkNav) 0.24f else 0.14f) else Color.Transparent,
                                label = "rail_pill_${tab.basePrefix}"
                            )

                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                colors = NavigationRailItemDefaults.colors(
                                    indicatorColor = Color.Transparent,
                                    selectedIconColor = accent,
                                    unselectedIconColor = accent,
                                    selectedTextColor = accent,
                                    unselectedTextColor = labelColor
                                ),
                                icon = {
                                    Box(
                                        modifier = Modifier
                                            .scale(iconScale)
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(15.dp))
                                            .background(pillBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val drawableId = tab.avatarDrawableRes
                                        if (drawableId != null) {
                                            Image(
                                                painter = painterResource(id = drawableId),
                                                contentDescription = tab.label,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(if (selected) 36.dp else 32.dp)
                                                    .clip(CircleShape)
                                                    .then(
                                                        if (selected) {
                                                            Modifier.border(
                                                                width = 2.dp,
                                                                color = accent.copy(alpha = 0.9f),
                                                                shape = CircleShape
                                                            )
                                                        } else {
                                                            Modifier.alpha(0.9f)
                                                        }
                                                    )
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                                tint = accent,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        color = labelColor,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("rail_tab_${tab.basePrefix}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = NavRoutes.HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(NavRoutes.HOME) {
                        HomeDashboardScreen(
                            profileState = profileState,
                            attemptsState = attemptsState,
                            studyTools = effectiveStudyTools,
                            isSignedIn = isSignedIn,
                            onOpenProfile = { navigateTopTab(NavRoutes.PROFILE) },
                            onOpenClassSelection = { navController.navigate(NavRoutes.CLASS_SELECTION) },
                            onOpenAcademicGroups = { navController.navigate(NavRoutes.ACADEMIC_GROUPS) },
                            onOpenSubjects = { navigateTopTab(NavRoutes.SUBJECTS) },
                            onOpenSubjectNotes = { subjId, chapId -> navController.navigate(NavRoutes.notes(subjId, chapId)) },
                            onOpenMcqPractice = { subjId -> navController.navigate(NavRoutes.mcqPractice(subjId)) },
                            onOpenExamPrep = { navController.navigate(NavRoutes.EXAM_PREP) },
                            onOpenPastPapers = { navController.navigate(NavRoutes.PAST_PAPERS) },
                            onOpenMonthlyTests = { navController.navigate(NavRoutes.MONTHLY_TESTS) },
                            onOpenAiTutor = { navigateTopTab(NavRoutes.aiTutor()) },
                            onOpenVoiceTeacher = { navController.navigate(NavRoutes.TALK_TO_TEACHER) },
                            onOpenEnglishTeacher = { navController.navigate(NavRoutes.ENGLISH_TEACHER) },
                            onOpenBoardResults = { navController.navigate(NavRoutes.BOARD_RESULTS) },
                            onOpenResultAnalysis = { navController.navigate(NavRoutes.RESULT_ANALYSIS) },
                            onOpenTextbookLibrary = { navController.navigate(NavRoutes.TEXTBOOK_LIBRARY) },
                            onOpenFreeCourses = { navController.navigate(NavRoutes.FREE_COURSES) },
                            onOpenAchievements = { navController.navigate(NavRoutes.ACHIEVEMENTS) },
                            onOpenStudyProgress = { navController.navigate(NavRoutes.STUDY_PROGRESS) },
                            onOpenBookmarks = { navController.navigate(NavRoutes.BOOKMARKS) },
                            onOpenSettings = { navController.navigate(NavRoutes.SETTINGS) }
                        )
                    }

                    composable(NavRoutes.CLASS_SELECTION) {
                        val profile = (profileState as? UiState.Success)?.data
                        val cls = ClassLevel.fromCode(profile?.selectedClass)
                        val grp = AcademicGroup.fromCode(profile?.academicGroup, cls)
                        ClassSelectionScreen(
                            currentClass = cls,
                            currentGroup = grp,
                            classHistory = scopedClassHistory,
                            onSelectClass = { newClass, newGroup ->
                                mainViewModel?.updateClassAndGroup(newClass, newGroup)
                                    ?: guestViewModel?.updateClassAndGroup(newClass, newGroup)
                            },
                            onPromoteClass = { targetClass, targetGroup ->
                                scope.launch {
                                    preferencesRepo.recordClassPromotion(
                                        ClassHistoryEntry(
                                            fromClassCode = cls.code,
                                            toClassCode = targetClass.code,
                                            academicGroupCode = targetGroup.code,
                                            confirmedByStudent = true
                                        ),
                                        scopeKey = activeUid
                                    )
                                    mainViewModel?.updateClassAndGroup(targetClass, targetGroup)
                                        ?: guestViewModel?.updateClassAndGroup(targetClass, targetGroup)
                                    snackbarHostState.showSnackbar("Promoted to ${targetClass.title}. Previous progress preserved.")
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(NavRoutes.ACADEMIC_GROUPS) {
                        val profile = (profileState as? UiState.Success)?.data
                        val cls = ClassLevel.fromCode(profile?.selectedClass)
                        val grp = AcademicGroup.fromCode(profile?.academicGroup, cls)
                        AcademicGroupsScreen(
                            currentClass = cls,
                            currentGroup = grp,
                            onSelectGroup = { newGroup ->
                                mainViewModel?.updateClassAndGroup(cls, newGroup)
                                    ?: guestViewModel?.updateClassAndGroup(cls, newGroup)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(NavRoutes.SUBJECTS) {
                        SubjectsAndChaptersScreen(
                            profileState = profileState,
                            studyTools = studyTools,
                            onOpenNotes = { subjId, chapId -> navController.navigate(NavRoutes.notes(subjId, chapId)) },
                            onStartQuiz = { subjId, chapTitle -> navController.navigate(NavRoutes.mcqPractice(subjId, chapTitle)) },
                            onOpenClassSelection = { navController.navigate(NavRoutes.CLASS_SELECTION) },
                            onOpenAcademicGroups = { navController.navigate(NavRoutes.ACADEMIC_GROUPS) }
                        )
                    }

                    composable(
                        route = NavRoutes.STUDY_NOTES,
                        arguments = listOf(
                            navArgument("subjectId") { type = NavType.StringType },
                            navArgument("chapterId") { type = NavType.StringType }
                        )
                    ) { backStack ->
                        val subjectId = backStack.arguments?.getString("subjectId").orEmpty()
                        val chapterId = backStack.arguments?.getString("chapterId").orEmpty()
                        StudyNotesScreen(
                            subjectId = subjectId,
                            chapterId = chapterId,
                            studyTools = studyTools,
                            onToggleChapterCompleted = { chapId ->
                                scope.launch {
                                    val done = preferencesRepo.toggleChapterCompleted(chapId)
                                    snackbarHostState.showSnackbar(
                                        if (done) "Chapter marked as completed" else "Chapter marked incomplete"
                                    )
                                }
                            },
                            onRecordChapterStudy = { subjId, subjName, chapId, chapTitle, clsCode ->
                                scope.launch {
                                    preferencesRepo.recordChapterStudy(subjId, subjName, chapId, chapTitle, clsCode)
                                }
                            },
                            onBookmarkNote = { type, title, subtitle, content, subjId, cls ->
                                mainViewModel?.addBookmark(type, title, subtitle, content, subjId, cls)
                                    ?: guestViewModel?.addBookmark(type, title, subtitle, content, subjId, cls)
                            },
                            onAskAiTutor = { prompt -> navController.navigate(NavRoutes.aiTutor(prompt)) },
                            onPracticeChapterMcqs = { subjId, chapTitle -> navController.navigate(NavRoutes.mcqPractice(subjId, chapTitle)) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = NavRoutes.MCQ_PRACTICE,
                        arguments = listOf(
                            navArgument("subjectId") { type = NavType.StringType; defaultValue = "" },
                            navArgument("chapterTitle") { type = NavType.StringType; defaultValue = "" }
                        )
                    ) { backStack ->
                        val subjId = backStack.arguments?.getString("subjectId")?.takeIf { it.isNotBlank() }
                        val chapTitle = backStack.arguments?.getString("chapterTitle")?.takeIf { it.isNotBlank() }
                        McqPracticeScreen(
                            profileState = profileState,
                            initialSubjectId = subjId,
                            initialChapterTitle = chapTitle,
                            mcqViewModel = mcqViewModel,
                            onBookmarkMcqQuestion = { mcq, subjectName, cls ->
                                scope.launch {
                                    preferencesRepo.saveQuestion(
                                        SavedQuestionItem(
                                            id = mcq.id,
                                            subjectId = mcq.subjectId,
                                            subjectName = subjectName.ifBlank { "STBB" },
                                            classCode = cls.code,
                                            question = mcq.question,
                                            options = mcq.options,
                                            correctIndex = mcq.correctIndex,
                                            explanation = mcq.explanation
                                        )
                                    )
                                    snackbarHostState.showSnackbar("Question saved to Bookmarks")
                                }
                            },
                            onQuizCompleted = { completed ->
                                mainViewModel?.recordQuizAttempt(
                                    subjectId = completed.subjectId,
                                    subjectName = completed.subjectName,
                                    chapterTitle = completed.chapterTitle,
                                    classLevel = completed.classLevel,
                                    mode = completed.mode,
                                    score = completed.correctCount,
                                    totalQuestions = completed.questions.size,
                                    durationSeconds = completed.elapsedSeconds
                                ) ?: guestViewModel?.recordQuizAttempt(
                                    subjectId = completed.subjectId,
                                    subjectName = completed.subjectName,
                                    chapterTitle = completed.chapterTitle,
                                    classLevel = completed.classLevel,
                                    mode = completed.mode,
                                    score = completed.correctCount,
                                    totalQuestions = completed.questions.size,
                                    durationSeconds = completed.elapsedSeconds
                                )
                            }
                        )
                    }

                    composable(NavRoutes.EXAM_PREP) {
                        ExamPreparationScreen(
                            profileState = profileState,
                            studyGoalsState = studyGoalsState,
                            onAddTask = { title, subj, cls ->
                                mainViewModel?.addExamPrepTask(title, subj, cls)
                                    ?: guestViewModel?.addExamPrepTask(title, subj, cls)
                            },
                            onToggleTask = { id, done ->
                                mainViewModel?.toggleExamPrepTask(id, done)
                                    ?: guestViewModel?.toggleExamPrepTask(id, done)
                            },
                            onDeleteTask = { id ->
                                mainViewModel?.deleteExamPrepTask(id)
                                    ?: guestViewModel?.deleteExamPrepTask(id)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(NavRoutes.PAST_PAPERS) {
                        PastPapersScreen(
                            profileState = profileState,
                            onPracticePastPaperMcqs = { subjId, title, qs ->
                                val cls = ClassLevel.fromCode((profileState as? UiState.Success)?.data?.selectedClass)
                                mcqViewModel.startCurriculumQuiz(
                                    classLevel = cls,
                                    subjectId = subjId,
                                    chapterTitle = title,
                                    mode = QuizMode.PAST_PAPER,
                                    customQuestions = qs
                                )
                                navController.navigate(NavRoutes.mcqPractice(subjId, title))
                            },
                            onAskAiTutor = { prompt -> navController.navigate(NavRoutes.aiTutor(prompt)) },
                            onBookmarkPaper = { type, title, subtitle, content, subjId, cls ->
                                mainViewModel?.addBookmark(type, title, subtitle, content, subjId, cls)
                                    ?: guestViewModel?.addBookmark(type, title, subtitle, content, subjId, cls)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(NavRoutes.MONTHLY_TESTS) {
                        MonthlyTestsScreen(
                            profileState = profileState,
                            attemptsState = attemptsState,
                            onLaunchMonthlyTest = { subjId, title, qs, durationSec ->
                                val cls = ClassLevel.fromCode((profileState as? UiState.Success)?.data?.selectedClass)
                                mcqViewModel.startCurriculumQuiz(
                                    classLevel = cls,
                                    subjectId = subjId,
                                    chapterTitle = title,
                                    mode = QuizMode.MONTHLY_TEST,
                                    customQuestions = qs,
                                    timeLimitSeconds = durationSec
                                )
                                navController.navigate(NavRoutes.mcqPractice(subjId, title))
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = NavRoutes.AI_TUTOR,
                        arguments = listOf(
                            navArgument("prompt") { type = NavType.StringType; defaultValue = "" }
                        )
                    ) { backStack ->
                        val prompt = backStack.arguments?.getString("prompt")?.takeIf { it.isNotBlank() }
                        AiPersonalTutorScreen(
                            profileState = profileState,
                            studyTools = effectiveStudyTools,
                            initialPrompt = prompt,
                            tutorViewModel = tutorViewModel,
                            onSelectLanguage = { lang ->
                                scope.launch { preferencesRepo.setPreferredLanguage(lang) }
                            },
                            onBookmarkAiReply = { type, title, subtitle, content, subjId, cls ->
                                mainViewModel?.addBookmark(type, title, subtitle, content, subjId, cls)
                                    ?: guestViewModel?.addBookmark(type, title, subtitle, content, subjId, cls)
                            }
                        )
                    }

                    composable(NavRoutes.TALK_TO_TEACHER) {
                        VoiceTeacherScreen(
                            profileState = profileState,
                            studyTools = effectiveStudyTools,
                            voiceViewModel = voiceTeacherViewModel,
                            onSelectVoiceGender = { gender ->
                                scope.launch {
                                    preferencesRepo.setPreferredVoiceGender(gender)
                                }
                            },
                            onSelectLanguage = { lang ->
                                scope.launch {
                                    preferencesRepo.setPreferredLanguage(lang)
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(NavRoutes.ENGLISH_TEACHER) {
                        EnglishTeacherScreen(
                            profileState = profileState,
                            studyTools = studyTools,
                            englishViewModel = englishTeacherViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(NavRoutes.BOARD_RESULTS) {
                        val activeProfile = (profileState as? UiState.Success)?.data
                        val cls = ClassLevel.fromCode(activeProfile?.selectedClass)
                        val grp = AcademicGroup.fromCode(activeProfile?.academicGroup, cls)
                        BoardResultsScreen(
                            onBack = { navController.popBackStack() },
                            studentName = activeProfile?.displayName?.ifBlank { "Student" } ?: "Student",
                            studentPhotoUrl = effectiveStudyTools.localPhotoPath ?: activeProfile?.photoUrl,
                            classLevel = cls,
                            academicGroup = grp,
                            tutorRepository = sharedGeminiRepo,
                            onOpenUploadFallback = { navController.navigate(NavRoutes.RESULT_ANALYSIS) }
                        )
                    }

                    composable(NavRoutes.RESULT_ANALYSIS) {
                        ResultAnalysisScreen(
                            profileState = profileState,
                            attemptsState = attemptsState,
                            studyTools = effectiveStudyTools,
                            onSaveAnalysis = { record ->
                                preferencesRepo.saveResultAnalysis(record)
                            },
                            onDeleteAnalysis = { analysisId ->
                                preferencesRepo.deleteResultAnalysis(analysisId)
                            },
                            onOpenMcqPractice = { navController.navigate(NavRoutes.mcqPractice()) },
                            onOpenSubjects = { navigateTopTab(NavRoutes.SUBJECTS) },
                            onNotify = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(NavRoutes.TEXTBOOK_LIBRARY) {
                        TextbookLibraryScreen(
                            profileState = profileState,
                            studyTools = effectiveStudyTools,
                            onSaveLocalTextbookPdf = { bookId, path ->
                                preferencesRepo.saveTextbookLocalPdfPath(bookId, path)
                            },
                            onDeleteLocalTextbookPdf = { bookId ->
                                preferencesRepo.clearTextbookLocalPdfPath(bookId)
                            },
                            onAskAiTutor = { prompt -> navController.navigate(NavRoutes.aiTutor(prompt)) },
                            onNotify = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(NavRoutes.FREE_COURSES) {
                        CoursesScreen(
                            profileState = profileState,
                            studyTools = effectiveStudyTools,
                            onToggleLessonCompleted = { lessonId ->
                                preferencesRepo.toggleCourseLessonCompleted(lessonId)
                            },
                            onSaveCertificate = { cert ->
                                preferencesRepo.saveCertificate(cert)
                            },
                            onOpenNotes = { subjId, chapId ->
                                navController.navigate(NavRoutes.notes(subjId, chapId))
                            },
                            onOpenMcqPractice = { subjId, chapTitle ->
                                navController.navigate(NavRoutes.mcqPractice(subjId, chapTitle))
                            },
                            onOpenEnglishCoach = { navController.navigate(NavRoutes.ENGLISH_TEACHER) },
                            onOpenPastPapers = { navController.navigate(NavRoutes.PAST_PAPERS) },
                            onOpenAchievements = { navController.navigate(NavRoutes.ACHIEVEMENTS) },
                            onNotify = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(NavRoutes.ACHIEVEMENTS) {
                        AchievementsCertificatesScreen(
                            profileState = profileState,
                            attemptsState = attemptsState,
                            studyTools = effectiveStudyTools,
                            onRecordUnlockedBadges = { badgeIds ->
                                preferencesRepo.recordUnlockedBadgeIds(badgeIds)
                            },
                            onSaveCertificate = { cert ->
                                preferencesRepo.saveCertificate(cert)
                            },
                            onOpenCourses = { navController.navigate(NavRoutes.FREE_COURSES) },
                            onNotify = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(NavRoutes.STUDY_PROGRESS) {
                        StudyProgressScreen(
                            profileState = profileState,
                            attemptsState = attemptsState,
                            studyTools = effectiveStudyTools,
                            isSignedIn = isSignedIn,
                            onOpenProfile = { navigateTopTab(NavRoutes.PROFILE) },
                            onOpenSubjectNotes = { subjId, chapId -> navController.navigate(NavRoutes.notes(subjId, chapId)) },
                            onOpenResultAnalysis = { navController.navigate(NavRoutes.RESULT_ANALYSIS) },
                            onOpenAchievements = { navController.navigate(NavRoutes.ACHIEVEMENTS) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(NavRoutes.BOOKMARKS) {
                        BookmarksScreen(
                            bookmarksState = bookmarksState,
                            studyTools = studyTools,
                            isSignedIn = isSignedIn,
                            onOpenProfile = { navigateTopTab(NavRoutes.PROFILE) },
                            onDeleteBookmark = { id ->
                                mainViewModel?.deleteBookmark(id)
                                    ?: guestViewModel?.deleteBookmark(id)
                            },
                            onDeleteSavedQuestion = { qId ->
                                scope.launch {
                                    preferencesRepo.removeSavedQuestion(qId)
                                    snackbarHostState.showSnackbar("Saved question removed")
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(NavRoutes.PROFILE) {
                        val activeProfile = (profileState as? UiState.Success)?.data
                        StudentProfileScreen(
                            profileState = profileState,
                            studyTools = effectiveStudyTools,
                            isSignedIn = isSignedIn,
                            isPhotoUpdating = isPhotoUpdating,
                            isAuthorizedAdmin = isAuthorizedAdmin,
                            isPendingAdminVerification = isPendingAdminVerification,
                            onOpenAuth = { mode -> navController.navigate(NavRoutes.auth(mode)) },
                            onAuthSuccess = { isNew -> onAuthSuccess(isNew, null) },
                            onSaveDetails = { name, dist, goal ->
                                mainViewModel?.updateProfileDetails(name, dist, goal)
                                    ?: guestViewModel?.updateProfileDetails(name, dist, goal)
                            },
                            onSaveAcademicExtras = { extras, chosenClass, chosenGroup ->
                                scope.launch {
                                    preferencesRepo.saveAcademicExtras(extras, activeUid)
                                    val combinedName = listOf(extras.firstName, extras.lastName)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" ")
                                    val activeProf = (profileState as? UiState.Success)?.data
                                    if (combinedName.isNotBlank() && activeProf != null) {
                                        mainViewModel?.updateProfileDetails(
                                            combinedName,
                                            activeProf.district.orEmpty().ifBlank { "Larkana" },
                                            activeProf.dailyGoalMcqs.toInt()
                                        ) ?: guestViewModel?.updateProfileDetails(
                                            combinedName,
                                            activeProf.district.orEmpty().ifBlank { "Larkana" },
                                            activeProf.dailyGoalMcqs.toInt()
                                        )
                                    }
                                    mainViewModel?.updateClassAndGroup(chosenClass, chosenGroup)
                                        ?: guestViewModel?.updateClassAndGroup(chosenClass, chosenGroup)
                                    snackbarHostState.showSnackbar("Academic profile saved")
                                }
                            },
                            onPromoteClass = { targetClass, targetGroup ->
                                val activeProf = (profileState as? UiState.Success)?.data
                                val fromClass = ClassLevel.fromCode(activeProf?.selectedClass)
                                scope.launch {
                                    preferencesRepo.recordClassPromotion(
                                        ClassHistoryEntry(
                                            fromClassCode = fromClass.code,
                                            toClassCode = targetClass.code,
                                            academicGroupCode = targetGroup.code,
                                            confirmedByStudent = true
                                        ),
                                        scopeKey = activeUid
                                    )
                                    mainViewModel?.updateClassAndGroup(targetClass, targetGroup)
                                        ?: guestViewModel?.updateClassAndGroup(targetClass, targetGroup)
                                    snackbarHostState.showSnackbar("Promoted to ${targetClass.title}. Previous progress preserved.")
                                }
                            },
                            onPickProfilePhoto = { uri ->
                                val vm = mainViewModel
                                if (vm != null) {
                                    vm.saveLocalProfilePhotoPreview(uri, preferencesRepo)
                                } else {
                                    scope.launch {
                                        preferencesRepo.savePickedProfilePhoto(uri)
                                            .onSuccess {
                                                snackbarHostState.showSnackbar("Profile photo preview updated")
                                            }
                                            .onFailure { err ->
                                                snackbarHostState.showSnackbar(
                                                    sanitizeErrorForStudent(err, "Could not load selected image")
                                                )
                                            }
                                    }
                                }
                            },
                            onClearProfilePhoto = {
                                val vm = mainViewModel
                                if (vm != null) {
                                    vm.removeProfilePhoto(
                                        preferencesRepo = preferencesRepo,
                                        clearCloudPhotoUrl = !activeProfile?.photoUrl.isNullOrBlank()
                                    )
                                } else {
                                    scope.launch {
                                        preferencesRepo.clearLocalProfilePhoto()
                                        snackbarHostState.showSnackbar("Profile photo removed")
                                    }
                                }
                            },
                            googleAccountPhotoUrl = userPhotoUrl,
                            onRestoreGooglePhoto = {
                                val gUrl = userPhotoUrl
                                if (!gUrl.isNullOrBlank()) {
                                    mainViewModel?.restoreGoogleProfilePhoto(gUrl, preferencesRepo)
                                }
                            },
                            onSelectLanguage = { lang ->
                                scope.launch { preferencesRepo.setPreferredLanguage(lang) }
                            },
                            onOpenClassSelection = { navController.navigate(NavRoutes.CLASS_SELECTION) },
                            onOpenAcademicGroups = { navController.navigate(NavRoutes.ACADEMIC_GROUPS) },
                            onOpenStudyProgress = { navController.navigate(NavRoutes.STUDY_PROGRESS) },
                            onOpenAchievements = { navController.navigate(NavRoutes.ACHIEVEMENTS) },
                            onOpenSettings = { navController.navigate(NavRoutes.SETTINGS) },
                            onOpenAdminPanel = { navController.navigate(NavRoutes.ADMIN_PANEL) },
                            onSendAdminVerification = {
                                scope.launch {
                                    runCatching {
                                        Firebase.auth.currentUser?.sendEmailVerification()?.await()
                                    }.onSuccess {
                                        snackbarHostState.showSnackbar("Verification email sent. Check your inbox.")
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar(
                                            sanitizeErrorForStudent(err, "Could not send verification email.")
                                        )
                                    }
                                }
                            },
                            onRefreshSession = onRefreshSession,
                            onSignOut = onSignOut
                        )
                    }

                    composable(NavRoutes.SETTINGS) {
                        SettingsScreen(
                            themeMode = themeMode,
                            dailyReminderEnabled = dailyReminderEnabled,
                            preferredLanguage = studyTools.preferredLanguage,
                            isSignedIn = isSignedIn,
                            isAuthorizedAdmin = isAuthorizedAdmin,
                            onOpenAuth = { mode -> navController.navigate(NavRoutes.auth(mode)) },
                            onOpenAdminPanel = { navController.navigate(NavRoutes.ADMIN_PANEL) },
                            onAuthSuccess = { isNew -> onAuthSuccess(isNew, null) },
                            onChangeThemeMode = onChangeThemeMode,
                            onToggleDailyReminder = onToggleReminder,
                            onSelectLanguage = { lang ->
                                scope.launch { preferencesRepo.setPreferredLanguage(lang) }
                            },
                            onReplayOnboarding = onReplayOnboarding,
                            onSignOut = onSignOut,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = NavRoutes.AUTH,
                        arguments = listOf(
                            navArgument("mode") {
                                type = NavType.StringType
                                defaultValue = AuthModeTab.LOGIN.name
                            }
                        )
                    ) { backStack ->
                        val rawMode = backStack.arguments?.getString("mode")
                        val initialMode = AuthModeTab.entries.firstOrNull { it.name == rawMode }
                            ?: AuthModeTab.LOGIN
                        AuthScreen(
                            initialMode = initialMode,
                            onAuthSuccess = { isNew, fullName ->
                                if (navController.currentBackStackEntry?.destination?.route?.startsWith("auth_portal") == true) {
                                    navController.popBackStack()
                                }
                                onAuthSuccess(isNew, fullName)
                            },
                            onContinueAsGuest = { navController.popBackStack() },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(NavRoutes.ADMIN_PANEL) {
                        AdminPanelScreen(
                            repository = studentRepo,
                            adminEmail = userEmail,
                            isEmailVerified = isEmailVerified,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}

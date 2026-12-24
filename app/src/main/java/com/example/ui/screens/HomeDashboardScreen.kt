package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.ExpansionCatalog
import com.example.data.curriculum.RecommendedTopicItem
import com.example.data.model.AcademicGroup
import com.example.data.model.ClassLevel
import com.example.data.model.QuizAttempt
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.SubjectInfo
import com.example.data.model.UiState
import com.example.ui.components.AnimatedAccuracyRing
import com.example.ui.components.FeatureArtwork3D
import com.example.ui.components.FeatureIcon3D
import com.example.ui.components.FeatureIconPalette
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.StudentAvatar
import com.example.ui.components.StudyCard3D

@Composable
fun HomeDashboardScreen(
    profileState: UiState<StudentProfile>,
    attemptsState: UiState<List<QuizAttempt>>,
    studyTools: StudyToolsSnapshot = StudyToolsSnapshot(),
    isSignedIn: Boolean = true,
    onOpenProfile: () -> Unit = {},
    onOpenClassSelection: () -> Unit,
    onOpenAcademicGroups: () -> Unit,
    onOpenSubjects: () -> Unit,
    onOpenSubjectNotes: (String, String) -> Unit,
    onOpenMcqPractice: (String?) -> Unit,
    onOpenExamPrep: () -> Unit,
    onOpenPastPapers: () -> Unit,
    onOpenMonthlyTests: () -> Unit,
    onOpenAiTutor: () -> Unit,
    onOpenVoiceTeacher: () -> Unit = {},
    onOpenEnglishTeacher: () -> Unit = {},
    onOpenBoardResults: () -> Unit = {},
    onOpenResultAnalysis: () -> Unit = {},
    onOpenTextbookLibrary: () -> Unit = {},
    onOpenFreeCourses: () -> Unit = {},
    onOpenAchievements: () -> Unit = {},
    onOpenStudyProgress: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenSettings: () -> Unit
) {
    when (profileState) {
        is UiState.Loading -> LoadingStateBox("Loading your BISE Larkana dashboard...")
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = profileState.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        is UiState.Success -> {
            val profile = profileState.data
            val classLevel = ClassLevel.fromCode(profile.selectedClass)
            val academicGroup = AcademicGroup.fromCode(profile.academicGroup, classLevel)
            val subjects = remember(classLevel, academicGroup) {
                CurriculumCatalog.subjectsFor(classLevel, academicGroup)
            }
            val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()
            val recommendedTopics = remember(classLevel, academicGroup, studyTools.completedChapterIds, studyTools.recentSubjectIds) {
                CurriculumCatalog.recommendedTopics(
                    classLevel = classLevel,
                    group = academicGroup,
                    completedChapterIds = studyTools.completedChapterIds,
                    recentSubjectIds = studyTools.recentSubjectIds,
                    limit = 5
                )
            }
            val continueLearning = studyTools.continueLearning
            val fallbackChapter = recommendedTopics.firstOrNull()

            val studentDisplayName = profile.displayName.ifBlank { "BISE Student" }
            val studentAvatarPath = studyTools.localPhotoPath ?: profile.photoUrl

            val accuracy = if (profile.totalMcqsSolved > 0) {
                profile.totalCorrectMcqs.toFloat() / profile.totalMcqsSolved.toFloat()
            } else 0f
            val accuracyPercent = (accuracy * 100).toInt()

            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Top Brand Bar showing exact app name + quick actions
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_larkana_emblem),
                                        contentDescription = "Larkana Board Study Logo",
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .testTag("home_app_logo")
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Larkana Board Study",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.testTag("home_app_title")
                                        )
                                        Text(
                                            text = "BISE Larkana • STBB Classes 9–12",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = onOpenBookmarks,
                                        modifier = Modifier.testTag("home_bookmarks_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Bookmark,
                                            contentDescription = "Bookmarks",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = onOpenSettings,
                                        modifier = Modifier.testTag("home_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Settings,
                                            contentDescription = "Settings"
                                        )
                                    }
                                }
                            }

                            // Student greeting card row
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(18.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable(onClick = onOpenProfile)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StudentAvatar(
                                        photoUrl = studentAvatarPath,
                                        displayName = studentDisplayName,
                                        size = 44.dp,
                                        modifier = Modifier.testTag("home_student_avatar")
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Welcome back,",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = studentDisplayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Open student profile",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Active Class & Group quick-switch chips
                    item {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                AssistChip(
                                    onClick = onOpenClassSelection,
                                    label = { Text("${classLevel.title} (${classLevel.subtitle.substringBefore(" ")})") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.School,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        leadingIconContentColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("home_class_chip")
                                )
                            }
                            item {
                                AssistChip(
                                    onClick = onOpenAcademicGroups,
                                    label = { Text(academicGroup.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Tune,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        leadingIconContentColor = MaterialTheme.colorScheme.secondary
                                    ),
                                    modifier = Modifier.testTag("home_group_chip")
                                )
                            }
                            item {
                                AssistChip(
                                    onClick = onOpenProfile,
                                    label = { Text(studyTools.preferredLanguage.label) },
                                    modifier = Modifier.testTag("home_language_chip")
                                )
                            }
                            if (!isSignedIn) {
                                item {
                                    AssistChip(
                                        onClick = onOpenProfile,
                                        label = { Text("Guest Mode • Sign In") },
                                        modifier = Modifier.testTag("home_guest_signin_chip")
                                    )
                                }
                            }
                        }
                    }

                    // Hero Readiness Card
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary,
                                            Color(0xFFF97316),
                                            MaterialTheme.colorScheme.secondary
                                        )
                                    )
                                )
                                .padding(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${profile.streakDays}-Day Study Streak",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "BISE Larkana Exam Prep",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${profile.totalMcqsSolved} MCQs solved • ${profile.totalTestsTaken} tests completed",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.92f)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Surface(
                                        onClick = onOpenStudyProgress,
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.22f),
                                        modifier = Modifier.testTag("home_view_progress_button")
                                    ) {
                                        Text(
                                            text = "View Analytics →",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                AnimatedAccuracyRing(
                                    progress = accuracy,
                                    centerLabel = "$accuracyPercent%",
                                    caption = "Accuracy",
                                    size = 90.dp
                                )
                            }
                        }
                    }

                    // Continue Learning Card
                    if (continueLearning != null || fallbackChapter != null) {
                        item {
                            val title = continueLearning?.subjectName ?: fallbackChapter?.subjectName.orEmpty()
                            val subtitle = continueLearning?.chapterTitle ?: fallbackChapter?.chapterTitle.orEmpty()
                            val targetSubj = continueLearning?.subjectId ?: fallbackChapter?.subjectId.orEmpty()
                            val targetChap = continueLearning?.chapterId ?: fallbackChapter?.chapterId.orEmpty()
                            val badgeText = if (continueLearning != null) "Continue Learning" else "Recommended Start"

                            StudyCard3D(
                                onClick = { onOpenSubjectNotes(targetSubj, targetChap) },
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth().testTag("home_continue_learning_card")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FeatureIcon3D(
                                        icon = Icons.Filled.PlayArrow,
                                        palette = FeatureIconPalette.CORAL,
                                        size = 48.dp,
                                        cornerRadius = 15.dp,
                                        contentDescription = badgeText
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "$title • $subtitle",
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "Resume",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Featured First Section: Start Learning (realistic 3D illustrated icons)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Start Learning",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "AI tools, official STBB textbooks & board results",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Primary Hero Feature Card: AI Tutor
                            FeaturedHeroToolCard(
                                title = "AI Tutor",
                                subtitle = "Ask any STBB chapter question in Urdu or English",
                                badge = "24/7 Study Help",
                                artworkRes = R.drawable.img_3d_ai_tutor,
                                accentColor = Color(0xFF2563EB),
                                onClick = onOpenAiTutor,
                                modifier = Modifier.fillMaxWidth().testTag("home_tile_ai_tutor")
                            )

                            // 2x2 Featured 3D Artwork Grid
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FeaturedArtworkTile(
                                    title = "Talk to AI Teacher",
                                    subtitle = "Live Urdu & English",
                                    artworkRes = R.drawable.img_3d_voice_teacher,
                                    accentColor = Color(0xFFE11D48),
                                    floatDurationMs = 2500,
                                    onClick = onOpenVoiceTeacher,
                                    modifier = Modifier.weight(1f).testTag("home_tile_voice_teacher")
                                )
                                FeaturedArtworkTile(
                                    title = "STBB Textbooks",
                                    subtitle = "Classes 9–12 PDFs",
                                    artworkRes = R.drawable.img_3d_stbb_books,
                                    accentColor = Color(0xFF059669),
                                    floatDurationMs = 2900,
                                    onClick = onOpenTextbookLibrary,
                                    modifier = Modifier.weight(1f).testTag("home_tile_textbooks")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FeaturedArtworkTile(
                                    title = "Board Results",
                                    subtitle = "Search & Save PDF",
                                    artworkRes = R.drawable.img_3d_board_results,
                                    accentColor = Color(0xFFD97706),
                                    floatDurationMs = 2700,
                                    onClick = onOpenBoardResults,
                                    modifier = Modifier.weight(1f).testTag("home_tile_board_results")
                                )
                                FeaturedArtworkTile(
                                    title = "MCQ Practice",
                                    subtitle = "STBB & AI Quiz",
                                    artworkRes = R.drawable.img_3d_mcq_quiz,
                                    accentColor = Color(0xFF7C3AED),
                                    floatDurationMs = 3100,
                                    onClick = { onOpenMcqPractice(null) },
                                    modifier = Modifier.weight(1f).testTag("home_tile_mcq")
                                )
                            }
                        }
                    }

                    // Secondary Section: More Study Tools
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "More Study Tools",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Practice tests, analytics, courses & achievements",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DashboardBentoTile(
                                    title = "Past Papers",
                                    subtitle = "BISE 2023–2024",
                                    icon = Icons.Filled.Description,
                                    palette = FeatureIconPalette.VIOLET,
                                    onClick = onOpenPastPapers,
                                    modifier = Modifier.weight(1f).testTag("home_tile_past_papers")
                                )
                                DashboardBentoTile(
                                    title = "Monthly Tests",
                                    subtitle = "Timed Mocks",
                                    icon = Icons.Filled.CalendarMonth,
                                    palette = FeatureIconPalette.CORAL,
                                    onClick = onOpenMonthlyTests,
                                    modifier = Modifier.weight(1f).testTag("home_tile_monthly_tests")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DashboardBentoTile(
                                    title = "Exam Prep",
                                    subtitle = "Pattern & Plan",
                                    icon = Icons.AutoMirrored.Filled.Assignment,
                                    palette = FeatureIconPalette.CYAN,
                                    onClick = onOpenExamPrep,
                                    modifier = Modifier.weight(1f).testTag("home_tile_exam_prep")
                                )
                                DashboardBentoTile(
                                    title = "Study Progress",
                                    subtitle = "Scores & Mastery",
                                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                                    palette = FeatureIconPalette.TEAL,
                                    onClick = onOpenStudyProgress,
                                    modifier = Modifier.weight(1f).testTag("home_tile_progress")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DashboardBentoTile(
                                    title = "Learn English",
                                    subtitle = "Speak & Improve",
                                    icon = Icons.Filled.RecordVoiceOver,
                                    palette = FeatureIconPalette.INDIGO,
                                    onClick = onOpenEnglishTeacher,
                                    modifier = Modifier.weight(1f).testTag("home_tile_english_teacher")
                                )
                                DashboardBentoTile(
                                    title = "Subjects & Notes",
                                    subtitle = "Class ${classLevel.code} STBB",
                                    icon = Icons.AutoMirrored.Filled.MenuBook,
                                    palette = FeatureIconPalette.SKY,
                                    onClick = onOpenSubjects,
                                    modifier = Modifier.weight(1f).testTag("home_tile_subjects")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DashboardBentoTile(
                                    title = "Result Analysis",
                                    subtitle = "PDF & PNG Report",
                                    icon = Icons.Filled.Analytics,
                                    palette = FeatureIconPalette.MAGENTA,
                                    onClick = onOpenResultAnalysis,
                                    modifier = Modifier.weight(1f).testTag("home_tile_result_analysis")
                                )
                                DashboardBentoTile(
                                    title = "Free Courses",
                                    subtitle = "AI & STBB Tracks",
                                    icon = Icons.Filled.WorkspacePremium,
                                    palette = FeatureIconPalette.SAPPHIRE,
                                    onClick = onOpenFreeCourses,
                                    modifier = Modifier.weight(1f).testTag("home_tile_courses")
                                )
                            }
                            val badgeList = remember(profile, attempts, studyTools) {
                                ExpansionCatalog.evaluateBadges(profile, attempts, studyTools)
                            }
                            val unlockedBadges = badgeList.count { it.unlocked }
                            val certCount = studyTools.issuedCertificates.size
                            val trophyGlow = rememberInfiniteTransition(label = "trophy_glow")
                            val glowAlpha by trophyGlow.animateFloat(
                                initialValue = 0.28f,
                                targetValue = 0.62f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "trophy_alpha"
                            )

                            StudyCard3D(
                                onClick = onOpenAchievements,
                                containerColor = Color(0xFF0F172A),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 1.25.dp,
                                        color = Color(0xFFFBBF24).copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(22.dp)
                                    )
                                    .testTag("home_tile_achievements")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color(0xFF0F172A),
                                                    Color(0xFF1E293B),
                                                    Color(0xFF172554)
                                                )
                                            )
                                        )
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .shadow(
                                                elevation = 12.dp,
                                                shape = RoundedCornerShape(16.dp),
                                                ambientColor = Color(0xFFFBBF24).copy(alpha = glowAlpha),
                                                spotColor = Color(0xFFF59E0B).copy(alpha = glowAlpha)
                                            )
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color(0xFF1E293B))
                                            .border(
                                                width = 1.5.dp,
                                                brush = Brush.linearGradient(
                                                    colors = listOf(Color(0xFFFDE047), Color(0xFFD97706))
                                                ),
                                                shape = RoundedCornerShape(16.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_golden_trophy),
                                            contentDescription = "Golden Achievement Trophy",
                                            modifier = Modifier.size(40.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Badges & Certificates",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFFEF3C7)
                                        )
                                        Text(
                                            text = "$unlockedBadges/${badgeList.size} badges unlocked • $certCount ${if (certCount == 1) "certificate" else "certificates"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFCBD5E1),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        color = Color(0xFFFBBF24),
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, Color(0xFFFEF08A))
                                    ) {
                                        Text(
                                            text = "View",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF0F172A),
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }


                    // STBB Subjects Horizontal Strip
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${classLevel.title} Subjects",
                                style = MaterialTheme.typography.titleLarge
                            )
                            TextButton(
                                onClick = onOpenSubjects,
                                modifier = Modifier.testTag("home_see_all_subjects")
                            ) {
                                Text("See All")
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(subjects, key = { it.id }) { subject ->
                                val completedInSubject = subject.chapters.count { it.id in studyTools.completedChapterIds }
                                HomeSubjectCard(
                                    subject = subject,
                                    completedChapters = completedInSubject,
                                    onClick = {
                                        val firstUncompleted = subject.chapters.firstOrNull {
                                            it.id !in studyTools.completedChapterIds
                                        } ?: subject.chapters.firstOrNull()
                                        if (firstUncompleted != null) {
                                            onOpenSubjectNotes(subject.id, firstUncompleted.id)
                                        } else {
                                            onOpenSubjects()
                                        }
                                    }
                                )
                            }
                        }
                    }

                    // Recommended Topics Strip
                    if (recommendedTopics.isNotEmpty()) {
                        item {
                            Text(
                                text = "Recommended Topics",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(recommendedTopics, key = { it.chapterId }) { topic ->
                                    RecommendedTopicCard(
                                        topic = topic,
                                        onClick = { onOpenSubjectNotes(topic.subjectId, topic.chapterId) }
                                    )
                                }
                            }
                        }
                    }

                    // Recent Activity
                    item {
                        Text(
                            text = "Recent Quiz Activity",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (attempts.isEmpty()) {
                            StudyCard3D(onClick = { onOpenMcqPractice(subjects.firstOrNull()?.id) }) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Start Your First Practice Quiz",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "Tap to solve ${subjects.firstOrNull()?.name ?: "STBB"} MCQs and track your score.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                attempts.take(3).forEach { attempt ->
                                    val pct = ((attempt.score.toFloat() / attempt.totalQuestions.coerceAtLeast(1L)) * 100).toInt()
                                    StudyCard3D {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${attempt.subjectName} • Class ${attempt.classLevel}",
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                Text(
                                                    text = attempt.chapterTitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Surface(
                                                color = if (pct >= 70) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                                                shape = CircleShape
                                            ) {
                                                Text(
                                                    text = "${attempt.score}/${attempt.totalQuestions} ($pct%)",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (pct >= 70) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }
        }
    }
}

@Composable
private fun FeaturedHeroToolCard(
    title: String,
    subtitle: String,
    badge: String,
    @DrawableRes artworkRes: Int,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StudyCard3D(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.14f),
                            accentColor.copy(alpha = 0.04f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FeatureArtwork3D(
                    resId = artworkRes,
                    glowColor = accentColor,
                    size = 72.dp,
                    cornerRadius = 20.dp,
                    floatDurationMs = 2400,
                    contentDescription = title
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = accentColor.copy(alpha = 0.16f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = accentColor,
                    shape = CircleShape,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open $title",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedArtworkTile(
    title: String,
    subtitle: String,
    @DrawableRes artworkRes: Int,
    accentColor: Color,
    floatDurationMs: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StudyCard3D(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.12f),
                            accentColor.copy(alpha = 0.02f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                FeatureArtwork3D(
                    resId = artworkRes,
                    glowColor = accentColor,
                    size = 62.dp,
                    cornerRadius = 18.dp,
                    floatDurationMs = floatDurationMs,
                    contentDescription = title
                )
                Surface(
                    color = accentColor.copy(alpha = 0.14f),
                    shape = CircleShape,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DashboardBentoTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    palette: FeatureIconPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StudyCard3D(
        onClick = onClick,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FeatureIcon3D(
                icon = icon,
                palette = palette,
                size = 46.dp,
                cornerRadius = 14.dp,
                contentDescription = title
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HomeSubjectCard(
    subject: SubjectInfo,
    completedChapters: Int,
    onClick: () -> Unit
) {
    StudyCard3D(
        onClick = onClick,
        modifier = Modifier.width(190.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape
                ) {
                    Text(
                        text = subject.textbookCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                if (completedChapters > 0) {
                    Text(
                        text = "$completedChapters/${subject.chapters.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = subject.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${subject.chapters.size} Chapters • ${subject.totalMarks} Marks",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecommendedTopicCard(
    topic: RecommendedTopicItem,
    onClick: () -> Unit
) {
    StudyCard3D(
        onClick = onClick,
        modifier = Modifier.width(228.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = CircleShape
            ) {
                Text(
                    text = topic.subjectName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
            Text(
                text = "Ch ${topic.chapterNumber}: ${topic.chapterTitle}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = topic.reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

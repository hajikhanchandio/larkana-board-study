package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.data.curriculum.RecommendedTopicItem
import com.example.data.model.AcademicGroup
import com.example.data.model.ClassLevel
import com.example.data.model.QuizAttempt
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.SubjectInfo
import com.example.data.model.UiState
import com.example.ui.components.AnimatedAccuracyRing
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
                    // Header row with Student Avatar + Natural Greeting
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(onClick = onOpenProfile)
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StudentAvatar(
                                    photoUrl = studentAvatarPath,
                                    displayName = studentDisplayName,
                                    size = 46.dp,
                                    modifier = Modifier.testTag("home_student_avatar")
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Welcome back,",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = studentDisplayName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_larkana_emblem),
                                    contentDescription = "Larkana Board Study Logo",
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .testTag("home_app_logo")
                                )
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

                    // Study Hub Bento Grid (distinct vibrant 3D icons)
                    item {
                        Text(
                            text = "Study Hub",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DashboardBentoTile(
                                    title = "AI Tutor",
                                    subtitle = "Ask AI Tutor",
                                    icon = Icons.Filled.School,
                                    palette = FeatureIconPalette.SAPPHIRE,
                                    onClick = onOpenAiTutor,
                                    modifier = Modifier.weight(1f).testTag("home_tile_ai_tutor")
                                )
                                DashboardBentoTile(
                                    title = "MCQ Practice",
                                    subtitle = "STBB & AI Quiz",
                                    icon = Icons.Filled.Quiz,
                                    palette = FeatureIconPalette.EMERALD,
                                    onClick = { onOpenMcqPractice(null) },
                                    modifier = Modifier.weight(1f).testTag("home_tile_mcq")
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
                                    title = "Talk to AI Teacher",
                                    subtitle = "Live Voice Call",
                                    icon = Icons.Filled.Call,
                                    palette = FeatureIconPalette.ROSE,
                                    onClick = onOpenVoiceTeacher,
                                    modifier = Modifier.weight(1f).testTag("home_tile_voice_teacher")
                                )
                                DashboardBentoTile(
                                    title = "Learn English",
                                    subtitle = "Speak & Improve",
                                    icon = Icons.Filled.RecordVoiceOver,
                                    palette = FeatureIconPalette.INDIGO,
                                    onClick = onOpenEnglishTeacher,
                                    modifier = Modifier.weight(1f).testTag("home_tile_english_teacher")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DashboardBentoTile(
                                    title = "Board Results",
                                    subtitle = "BISE Larkana",
                                    icon = Icons.Filled.FactCheck,
                                    palette = FeatureIconPalette.GOLD,
                                    onClick = onOpenBoardResults,
                                    modifier = Modifier.weight(1f).testTag("home_tile_board_results")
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
                                    title = "STBB Textbooks",
                                    subtitle = "Classes 9–12 PDFs",
                                    icon = Icons.Filled.LibraryBooks,
                                    palette = FeatureIconPalette.LIME,
                                    onClick = onOpenTextbookLibrary,
                                    modifier = Modifier.weight(1f).testTag("home_tile_textbooks")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DashboardBentoTile(
                                    title = "Free Courses",
                                    subtitle = "AI & STBB Tracks",
                                    icon = Icons.Filled.WorkspacePremium,
                                    palette = FeatureIconPalette.SAPPHIRE,
                                    onClick = onOpenFreeCourses,
                                    modifier = Modifier.weight(1f).testTag("home_tile_courses")
                                )
                                DashboardBentoTile(
                                    title = "Badges & Certs",
                                    subtitle = "Milestones & PDF",
                                    icon = Icons.Filled.EmojiEvents,
                                    palette = FeatureIconPalette.GOLD,
                                    onClick = onOpenAchievements,
                                    modifier = Modifier.weight(1f).testTag("home_tile_achievements")
                                )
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

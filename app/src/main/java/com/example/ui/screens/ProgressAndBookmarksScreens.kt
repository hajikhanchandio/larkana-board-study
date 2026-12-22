package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.model.AcademicGroup
import com.example.data.model.BookmarkItem
import com.example.data.model.BookmarkType
import com.example.data.model.ClassLevel
import com.example.data.model.QuizAttempt
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.UiState
import com.example.ui.components.AnimatedAccuracyRing
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LarkanaTopBar
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.StudyCard3D
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun StudyProgressScreen(
    profileState: UiState<StudentProfile>,
    attemptsState: UiState<List<QuizAttempt>>,
    studyTools: StudyToolsSnapshot = StudyToolsSnapshot(),
    isSignedIn: Boolean = true,
    onOpenProfile: () -> Unit = {},
    onOpenSubjectNotes: (String, String) -> Unit = { _, _ -> },
    onOpenResultAnalysis: () -> Unit = {},
    onOpenAchievements: () -> Unit = {},
    onBack: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()
    val classLevel = ClassLevel.fromCode(profile?.selectedClass)
    val group = AcademicGroup.fromCode(profile?.academicGroup, classLevel)
    val classSubjects = remember(classLevel, group) { CurriculumCatalog.subjectsFor(classLevel, group) }
    val totalChaptersInClass = remember(classSubjects) { classSubjects.sumOf { it.chapters.size }.coerceAtLeast(1) }
    val completedChaptersInClass = remember(classSubjects, studyTools.completedChapterIds) {
        classSubjects.sumOf { s -> s.chapters.count { it.id in studyTools.completedChapterIds } }
    }
    val recentSubjects = remember(studyTools.recentSubjectIds) {
        studyTools.recentSubjectIds.mapNotNull { CurriculumCatalog.findSubject(it) }
    }

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "Study Progress",
                subtitle = "Performance, Syllabus & Speaking Analytics",
                onBackClick = onBack
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!isSignedIn) {
                    item {
                        GuestSyncHintBanner(
                            message = "Viewing on-device analytics. Sign in on the Profile tab whenever you want to back up quiz history across devices.",
                            onOpenProfile = onOpenProfile
                        )
                    }
                }

                item {
                    val solved = profile?.totalMcqsSolved ?: 0L
                    val correct = profile?.totalCorrectMcqs ?: 0L
                    val pct = if (solved > 0) correct.toFloat() / solved.toFloat() else 0f
                    val goal = (profile?.dailyGoalMcqs ?: 20L).coerceAtLeast(1L)

                    StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AnimatedAccuracyRing(
                                progress = pct,
                                centerLabel = "${(pct * 100).toInt()}%",
                                caption = "Accuracy",
                                size = 96.dp,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                                textColor = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("Overall Performance", style = MaterialTheme.typography.titleLarge)
                                Text("MCQs Solved: $solved ($correct correct)", style = MaterialTheme.typography.bodyMedium)
                                Text("Tests Completed: ${profile?.totalTestsTaken ?: 0}", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Chapters Completed: ${studyTools.completedChapterIds.size}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    "Daily Target: $goal MCQs/day",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = onOpenResultAnalysis,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("progress_open_result_analysis_button")
                        ) {
                            Text("Result Analysis")
                        }
                        androidx.compose.material3.OutlinedButton(
                            onClick = onOpenAchievements,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("progress_open_achievements_button")
                        ) {
                            Text("Badges & Certs")
                        }
                    }
                }

                // Class Syllabus Completion Bar
                item {
                    val chapterRatio = completedChaptersInClass.toFloat() / totalChaptersInClass.toFloat()
                    StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("${classLevel.title} Syllabus Progress", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    text = "$completedChaptersInClass / $totalChaptersInClass Ch",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { chapterRatio.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                                color = MaterialTheme.colorScheme.secondary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }

                // Recently Studied Subjects
                if (recentSubjects.isNotEmpty()) {
                    item {
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Recently Studied Subjects", style = MaterialTheme.typography.titleMedium)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(recentSubjects, key = { it.id }) { subj ->
                                        AssistChip(
                                            onClick = {
                                                val chapId = subj.chapters.firstOrNull()?.id.orEmpty()
                                                if (chapId.isNotBlank()) onOpenSubjectNotes(subj.id, chapId)
                                            },
                                            label = { Text("${subj.name} (${subj.classLevel.title})") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Subject Accuracy Canvas Bar Chart
                item {
                    val subjectStats = attempts.groupBy { it.subjectName }.mapValues { (_, list) ->
                        val sumScore = list.sumOf { it.score }
                        val sumTotal = list.sumOf { it.totalQuestions }.coerceAtLeast(1L)
                        sumScore.toFloat() / sumTotal.toFloat()
                    }
                    StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Subject Accuracy Breakdown", style = MaterialTheme.typography.titleLarge)
                            if (subjectStats.isEmpty()) {
                                Text(
                                    text = "Complete your first MCQ practice or monthly test to unlock subject-level analytics.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                val barColor = MaterialTheme.colorScheme.secondary
                                val trackColor = MaterialTheme.colorScheme.surfaceVariant
                                subjectStats.forEach { (subjectName, accuracy) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(subjectName, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${(accuracy * 100).toInt()}%",
                                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                                            )
                                        }
                                        Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
                                            drawRoundRect(
                                                color = trackColor,
                                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                                size = size
                                            )
                                            drawRoundRect(
                                                color = barColor,
                                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                                topLeft = Offset.Zero,
                                                size = Size(width = size.width * accuracy.coerceIn(0f, 1f), height = size.height)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // English Speaking Lessons History
                if (studyTools.englishLessons.isNotEmpty()) {
                    item {
                        Text("English Speaking Sessions", style = MaterialTheme.typography.titleLarge)
                    }
                    items(studyTools.englishLessons.take(8), key = { it.id }) { lesson ->
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${lesson.topic} • ${lesson.level}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Class ${lesson.classCode} • ${lesson.turnsCompleted} turns • ${lesson.mistakesCorrected} corrections",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (lesson.lastFeedbackSummary.isNotBlank()) {
                                        Text(
                                            text = lesson.lastFeedbackSummary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Attempt History", style = MaterialTheme.typography.titleLarge)
                }

                if (attempts.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            title = "No Quiz History Yet",
                            subtitle = "Every MCQ practice, AI quiz, and monthly test you finish will appear here."
                        )
                    }
                } else {
                    items(attempts, key = { it.id }) { attempt ->
                        val ratio = attempt.score.toFloat() / attempt.totalQuestions.coerceAtLeast(1L)
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${attempt.subjectName} • Class ${attempt.classLevel}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${attempt.score}/${attempt.totalQuestions}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(attempt.chapterTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                LinearProgressIndicator(
                                    progress = { ratio.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                    color = if (ratio >= 0.7f) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BookmarksScreen(
    bookmarksState: UiState<List<BookmarkItem>>,
    studyTools: StudyToolsSnapshot = StudyToolsSnapshot(),
    isSignedIn: Boolean = true,
    onOpenProfile: () -> Unit = {},
    onDeleteBookmark: (String) -> Unit,
    onDeleteSavedQuestion: (String) -> Unit = {},
    onBack: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf<String>("ALL") }

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "Bookmarks & Saved MCQs",
                subtitle = "Saved Notes, Papers, Explanations & Questions",
                onBackClick = onBack
            )
        }
    ) { innerPadding ->
        when (bookmarksState) {
            is UiState.Loading -> Box(Modifier.padding(innerPadding)) { LoadingStateBox() }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text(bookmarksState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val allBookmarks = bookmarksState.data
                val savedQuestions = studyTools.savedQuestions
                val showSavedQuestions = selectedFilter == "ALL" || selectedFilter == "SAVED_MCQS"
                val filteredBookmarks = when (selectedFilter) {
                    "ALL" -> allBookmarks
                    "SAVED_MCQS" -> emptyList()
                    else -> allBookmarks.filter { it.itemType == selectedFilter }
                }

                Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
                        contentPadding = PaddingValues(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!isSignedIn) {
                            item {
                                GuestSyncHintBanner(
                                    message = "Bookmarks and saved MCQs are stored on this device. Sign in on Profile whenever you want account backup.",
                                    onOpenProfile = onOpenProfile
                                )
                            }
                        }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedFilter == "ALL",
                                        onClick = { selectedFilter = "ALL" },
                                        label = { Text("All (${allBookmarks.size + savedQuestions.size})") }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = selectedFilter == "SAVED_MCQS",
                                        onClick = { selectedFilter = "SAVED_MCQS" },
                                        label = { Text("Saved MCQs (${savedQuestions.size})") },
                                        modifier = Modifier.testTag("bookmarks_saved_mcqs_chip")
                                    )
                                }
                                items(BookmarkType.entries) { type ->
                                    FilterChip(
                                        selected = selectedFilter == type.name,
                                        onClick = { selectedFilter = type.name },
                                        label = { Text(type.label) }
                                    )
                                }
                            }
                        }

                        if (showSavedQuestions && savedQuestions.isNotEmpty()) {
                            item {
                                Text("Saved Practice MCQs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            items(savedQuestions, key = { "sq_${it.id}" }) { sq ->
                                StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    shape = CircleShape
                                                ) {
                                                    Text(
                                                        text = "${sq.subjectName} • Class ${sq.classCode}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.secondary,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(sq.question, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            }
                                            IconButton(onClick = { onDeleteSavedQuestion(sq.id) }) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove saved question")
                                            }
                                        }
                                        val correctOpt = sq.options.getOrElse(sq.correctIndex) { "" }
                                        Text(
                                            text = "Answer: ${'A' + sq.correctIndex}. $correctOpt",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        if (sq.explanation.isNotBlank()) {
                                            Text(
                                                text = sq.explanation,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (filteredBookmarks.isEmpty() && (!showSavedQuestions || savedQuestions.isEmpty())) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.Bookmark,
                                    title = "No Saved Items Yet",
                                    subtitle = "Tap the bookmark icon on Study Notes, MCQs, Past Papers, or AI Tutor answers to save them here."
                                )
                            }
                        } else if (filteredBookmarks.isNotEmpty()) {
                            if (showSavedQuestions && savedQuestions.isNotEmpty()) {
                                item {
                                    Text("Saved Notes & Explanations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                            items(filteredBookmarks, key = { it.id }) { item ->
                                StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    shape = CircleShape
                                                ) {
                                                    Text(
                                                        text = BookmarkType.fromRaw(item.itemType).label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                                Text(item.subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                            }
                                            IconButton(onClick = { onDeleteBookmark(item.id) }) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove bookmark")
                                            }
                                        }
                                        Text(
                                            text = item.content,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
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
internal fun GuestSyncHintBanner(
    message: String,
    onOpenProfile: () -> Unit
) {
    StudyCard3D(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onOpenProfile) {
                Text("Profile")
            }
        }
    }
}

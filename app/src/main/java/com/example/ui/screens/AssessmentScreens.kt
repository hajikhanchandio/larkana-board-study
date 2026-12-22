package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.CurriculumMcqsAndTests
import com.example.data.curriculum.CurriculumPastPapers
import com.example.data.model.AcademicGroup
import com.example.data.model.BookmarkType
import com.example.data.model.ClassLevel
import com.example.data.model.DifficultyLevel
import com.example.data.model.ExamPrepTask
import com.example.data.model.McqQuestion
import com.example.data.model.OfficialSourceUrls
import com.example.data.model.QuizAttempt
import com.example.data.model.QuizMode
import com.example.data.model.StudentProfile
import com.example.data.model.UiState
import com.example.ui.components.AnimatedAccuracyRing
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientSectionBanner
import com.example.ui.components.LarkanaTopBar
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.StudyCard3D
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.McqPracticeViewModel
import com.example.ui.viewmodel.McqSessionState

@Composable
fun McqPracticeScreen(
    profileState: UiState<StudentProfile>,
    initialSubjectId: String?,
    initialChapterTitle: String?,
    mcqViewModel: McqPracticeViewModel,
    onQuizCompleted: (McqSessionState) -> Unit,
    onBookmarkMcqQuestion: (McqQuestion, String, ClassLevel) -> Unit = { _, _, _ -> },
    onBack: (() -> Unit)? = null
) {
    val session by mcqViewModel.state.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val profileClass = ClassLevel.fromCode(profile?.selectedClass)
    val profileGroup = AcademicGroup.fromCode(profile?.academicGroup, profileClass)

    val initialSubjectObj = remember(initialSubjectId) {
        initialSubjectId?.let { CurriculumCatalog.findSubject(it) }
    }

    var selectedClass by remember(initialSubjectObj, profileClass) {
        mutableStateOf(initialSubjectObj?.classLevel ?: profileClass)
    }
    var selectedGroup by remember(selectedClass, profileGroup, initialSubjectObj) {
        val preferred = initialSubjectObj?.applicableGroups?.firstOrNull() ?: profileGroup
        mutableStateOf(AcademicGroup.fromCode(preferred.code, selectedClass))
    }

    val availableGroups = remember(selectedClass) { AcademicGroup.availableFor(selectedClass) }
    val subjects = remember(selectedClass, selectedGroup) {
        CurriculumCatalog.subjectsFor(selectedClass, selectedGroup)
    }

    var selectedSubjectId by remember(initialSubjectId, subjects) {
        val matching = if (initialSubjectId != null && subjects.any { it.id == initialSubjectId }) {
            initialSubjectId
        } else {
            subjects.firstOrNull()?.id.orEmpty()
        }
        mutableStateOf(matching)
    }
    val activeSubj = remember(subjects, selectedSubjectId) {
        subjects.firstOrNull { it.id == selectedSubjectId } ?: subjects.firstOrNull()
    }
    val chapters = activeSubj?.chapters.orEmpty()

    var selectedChapterId by remember(activeSubj, initialChapterTitle) {
        val matched = if (!initialChapterTitle.isNullOrBlank()) {
            chapters.firstOrNull { it.title.equals(initialChapterTitle, ignoreCase = true) }?.id
        } else null
        mutableStateOf(matched ?: chapters.firstOrNull()?.id ?: "all")
    }
    var customTopicInput by remember(initialChapterTitle) {
        mutableStateOf(
            if (!initialChapterTitle.isNullOrBlank() && chapters.none { it.title.equals(initialChapterTitle, ignoreCase = true) }) {
                initialChapterTitle
            } else {
                ""
            }
        )
    }
    var selectedQuestionCount by remember { mutableStateOf(10) }
    var selectedDifficulty by remember { mutableStateOf(DifficultyLevel.MEDIUM) }
    var showGeneratorOptions by remember { mutableStateOf(true) }
    var showAllReview by remember { mutableStateOf(false) }
    var savedThisSession by remember { mutableStateOf(false) }
    var bookmarkedQuestionIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(initialSubjectId, profileClass) {
        if (session.questions.isEmpty() && !session.isLoading && session.errorMessage == null) {
            mcqViewModel.startCurriculumQuiz(
                classLevel = selectedClass,
                academicGroup = selectedGroup,
                subjectId = initialSubjectId ?: subjects.firstOrNull()?.id,
                chapterTitle = initialChapterTitle
            )
            savedThisSession = false
        }
    }

    LaunchedEffect(session.isFinished) {
        if (session.isFinished && !savedThisSession && session.questions.isNotEmpty()) {
            savedThisSession = true
            onQuizCompleted(session)
        }
    }

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "MCQ Practice",
                subtitle = "${session.classLevel.title} • ${session.subjectName.ifBlank { "STBB & AI" }}",
                onBackClick = onBack,
                actions = {
                    if (session.questions.isNotEmpty() && !session.isFinished) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                val mins = session.elapsedSeconds / 60
                                val secs = session.elapsedSeconds % 60
                                Text(
                                    text = "%02d:%02d".format(mins, secs),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Class 9-12, Group, Subject, Chapter & Count Generator Controls
                item {
                    StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "AI MCQ Generator & STBB Bank",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${selectedClass.title} • ${selectedGroup.title} • ${activeSubj?.name ?: "Subject"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showGeneratorOptions = !showGeneratorOptions },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(if (showGeneratorOptions) "Hide" else "Configure")
                                }
                            }

                            AnimatedVisibility(visible = showGeneratorOptions) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("1. Class (9th–12th)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(ClassLevel.entries, key = { it.code }) { cls ->
                                            FilterChip(
                                                selected = selectedClass == cls,
                                                onClick = {
                                                    selectedClass = cls
                                                    val nextGrp = AcademicGroup.fromCode(selectedGroup.code, cls)
                                                    selectedGroup = nextGrp
                                                    val nextSubj = CurriculumCatalog.subjectsFor(cls, nextGrp).firstOrNull()
                                                    selectedSubjectId = nextSubj?.id.orEmpty()
                                                    selectedChapterId = nextSubj?.chapters?.firstOrNull()?.id ?: "all"
                                                },
                                                label = { Text(cls.title) },
                                                modifier = Modifier.testTag("mcq_class_${cls.code}")
                                            )
                                        }
                                    }

                                    Text("2. Academic Group", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(availableGroups, key = { it.code }) { grp ->
                                            FilterChip(
                                                selected = selectedGroup == grp,
                                                onClick = {
                                                    selectedGroup = grp
                                                    val nextSubj = CurriculumCatalog.subjectsFor(selectedClass, grp).firstOrNull()
                                                    selectedSubjectId = nextSubj?.id.orEmpty()
                                                    selectedChapterId = nextSubj?.chapters?.firstOrNull()?.id ?: "all"
                                                },
                                                label = { Text(grp.title) },
                                                modifier = Modifier.testTag("mcq_group_${grp.code.lowercase()}")
                                            )
                                        }
                                    }

                                    Text("3. Subject", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(subjects, key = { it.id }) { subject ->
                                            FilterChip(
                                                selected = activeSubj?.id == subject.id,
                                                onClick = {
                                                    selectedSubjectId = subject.id
                                                    selectedChapterId = subject.chapters.firstOrNull()?.id ?: "all"
                                                },
                                                label = { Text(subject.name) }
                                            )
                                        }
                                    }

                                    Text("4. Chapter / Topic", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(chapters, key = { it.id }) { ch ->
                                            FilterChip(
                                                selected = selectedChapterId == ch.id,
                                                onClick = { selectedChapterId = ch.id },
                                                label = { Text("Ch ${ch.number}: ${ch.title}") }
                                            )
                                        }
                                        item {
                                            FilterChip(
                                                selected = selectedChapterId == "all",
                                                onClick = { selectedChapterId = "all" },
                                                label = { Text("All Chapters (Mixed)") }
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = customTopicInput,
                                        onValueChange = { customTopicInput = it },
                                        label = { Text("Optional: Custom chapter or syllabus topic") },
                                        placeholder = { Text("e.g., Projectile Motion, Benzene, DNA Replication") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("mcq_custom_topic_input")
                                    )

                                    Text("5. Difficulty Level", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(DifficultyLevel.entries, key = { it.name }) { diff ->
                                            FilterChip(
                                                selected = selectedDifficulty == diff,
                                                onClick = { selectedDifficulty = diff },
                                                label = { Text(diff.label) },
                                                modifier = Modifier.testTag("mcq_difficulty_${diff.name.lowercase()}")
                                            )
                                        }
                                    }

                                    Text("6. Number of AI Questions", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(listOf(5, 10, 20, 30, 50)) { countOpt ->
                                            FilterChip(
                                                selected = selectedQuestionCount == countOpt,
                                                onClick = { selectedQuestionCount = countOpt },
                                                label = { Text("$countOpt MCQs") },
                                                modifier = Modifier.testTag("mcq_count_$countOpt")
                                            )
                                        }
                                    }
                                }
                            }

                            if (activeSubj != null) {
                                val chosenChapter = chapters.firstOrNull { it.id == selectedChapterId }
                                val resolvedChapterId = chosenChapter?.id ?: "${activeSubj.id}_all"
                                val resolvedChapterTitle = customTopicInput.trim().takeIf { it.isNotBlank() }
                                    ?: chosenChapter?.title
                                    ?: "Complete ${activeSubj.name} Syllabus (${selectedClass.title})"

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            savedThisSession = false
                                            showAllReview = false
                                            mcqViewModel.generateAiQuiz(
                                                classLevel = selectedClass,
                                                academicGroup = selectedGroup,
                                                subjectId = activeSubj.id,
                                                subjectName = activeSubj.name,
                                                chapterId = resolvedChapterId,
                                                chapterTitle = resolvedChapterTitle,
                                                count = selectedQuestionCount,
                                                difficulty = selectedDifficulty
                                            )
                                        },
                                        enabled = !session.isLoading && !session.isAppendingBatch,
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1.25f).testTag("mcq_generate_ai_button")
                                    ) {
                                        Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Generate $selectedQuestionCount MCQs")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            savedThisSession = false
                                            showAllReview = false
                                            mcqViewModel.startCurriculumQuiz(
                                                classLevel = selectedClass,
                                                academicGroup = selectedGroup,
                                                subjectId = activeSubj.id,
                                                chapterTitle = resolvedChapterTitle
                                            )
                                        },
                                        enabled = !session.isLoading && !session.isAppendingBatch,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(0.9f).testTag("mcq_reset_curriculum_button")
                                    ) {
                                        Text("STBB Bank")
                                    }
                                }
                            }
                        }
                    }
                }

                if (session.isLoading) {
                    item {
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val target = session.generationTargetCount.coerceAtLeast(1)
                                val done = session.generationGeneratedCount
                                LoadingStateBox(
                                    message = when {
                                        !session.retryStatusNote.isNullOrBlank() -> session.retryStatusNote!!
                                        done > 0 -> "Preparing fresh ${selectedDifficulty.label} MCQs ($done / $target ready)..."
                                        else -> "Generating $target fresh ${selectedDifficulty.label} BISE Larkana MCQs..."
                                    }
                                )
                                LinearProgressIndicator(
                                    progress = { (done.toFloat() / target.toFloat()).coerceIn(0.08f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                                    color = MaterialTheme.colorScheme.secondary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                } else if (session.isAppendingBatch) {
                    item {
                        val target = session.generationTargetCount.coerceAtLeast(1)
                        val done = session.generationGeneratedCount
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Generating next $target unique MCQs ($done/$target)...",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                LinearProgressIndicator(
                                    progress = { (done.toFloat() / target.toFloat()).coerceIn(0.1f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape)
                                )
                            }
                        }
                    }
                } else if (!session.errorMessage.isNullOrBlank()) {
                    item {
                        StudyCard3D(
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Could Not Generate MCQs", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                                Text(session.errorMessage!!, style = MaterialTheme.typography.bodyMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { mcqViewModel.retryLastGeneration() },
                                        modifier = Modifier.testTag("mcq_error_retry_button")
                                    ) {
                                        Text("Retry")
                                    }
                                    OutlinedButton(onClick = { mcqViewModel.resetError() }) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }
                } else if (session.isFinished) {
                    val total = session.questions.size.coerceAtLeast(1)
                    val score = session.correctCount
                    val pct = (score.toFloat() / total.toFloat())
                    item {
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Quiz Completed!", style = MaterialTheme.typography.headlineMedium)
                                Text(
                                    text = "${session.classLevel.title} • ${session.subjectName} • ${session.chapterTitle}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                AnimatedAccuracyRing(
                                    progress = pct,
                                    centerLabel = "$score/$total",
                                    caption = "${(pct * 100).toInt()}%",
                                    size = 110.dp,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    indicatorColor = MaterialTheme.colorScheme.secondary,
                                    textColor = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Saved to your BISE Larkana Study Progress!",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showAllReview = !showAllReview },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (showAllReview) "Hide Review" else "Review Answers")
                                    }
                                    Button(
                                        onClick = {
                                            savedThisSession = false
                                            showAllReview = false
                                            mcqViewModel.startCurriculumQuiz(
                                                classLevel = selectedClass,
                                                academicGroup = selectedGroup,
                                                subjectId = selectedSubjectId
                                            )
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).testTag("mcq_retry_button")
                                    ) {
                                        Text("Practice Again")
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                Text(
                                    text = "Continue Practicing Without Duplicates",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            savedThisSession = false
                                            showAllReview = false
                                            mcqViewModel.appendAiBatch(5, selectedDifficulty)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).testTag("mcq_next_5_button")
                                    ) {
                                        Text("Next 5")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            savedThisSession = false
                                            showAllReview = false
                                            mcqViewModel.appendAiBatch(10, selectedDifficulty)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).testTag("mcq_next_10_button")
                                    ) {
                                        Text("Next 10")
                                    }
                                }
                                if (activeSubj != null) {
                                    Button(
                                        onClick = {
                                            savedThisSession = false
                                            showAllReview = false
                                            val chosenChapter = chapters.firstOrNull { it.id == selectedChapterId }
                                            val resolvedChapterTitle = customTopicInput.trim().takeIf { it.isNotBlank() }
                                                ?: chosenChapter?.title
                                                ?: session.chapterTitle
                                            mcqViewModel.generateAiQuiz(
                                                classLevel = selectedClass,
                                                academicGroup = selectedGroup,
                                                subjectId = activeSubj.id,
                                                subjectName = activeSubj.name,
                                                chapterId = chosenChapter?.id ?: session.chapterId,
                                                chapterTitle = resolvedChapterTitle,
                                                count = selectedQuestionCount,
                                                difficulty = selectedDifficulty
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("mcq_another_batch_button")
                                    ) {
                                        Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Generate Another Batch")
                                    }
                                }
                            }
                        }
                    }

                    if (showAllReview) {
                        items(session.questions.indices.toList(), key = { idx -> session.questions[idx].id }) { idx ->
                            val itemQ = session.questions[idx]
                            val picked = session.selectedAnswers[idx]
                            val isRight = picked == itemQ.correctIndex
                            val isSaved = itemQ.id in bookmarkedQuestionIds
                            StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = "Q${idx + 1}. ${itemQ.question}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                onBookmarkMcqQuestion(itemQ, session.subjectName, session.classLevel)
                                                bookmarkedQuestionIds = bookmarkedQuestionIds + itemQ.id
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.BookmarkAdd,
                                                contentDescription = "Save question",
                                                tint = if (isSaved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    val pickedLabel = picked?.let { "${'A' + it}. ${itemQ.options.getOrElse(it) { "" }}" } ?: "Not answered"
                                    val correctLabel = "${'A' + itemQ.correctIndex}. ${itemQ.options.getOrElse(itemQ.correctIndex) { "" }}"
                                    Text(
                                        text = "Your answer: $pickedLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isRight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                                    )
                                    if (!isRight) {
                                        Text(
                                            text = "Correct answer: $correctLabel",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Text(
                                        text = itemQ.explanation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val q = session.currentQuestion
                    if (q != null) {
                        item {
                            val progress = (session.currentIndex + 1).toFloat() / session.questions.size.toFloat()
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Question ${session.currentIndex + 1} of ${session.questions.size}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (q.isAiGenerated) {
                                        Text(
                                            text = "AI ${session.difficulty.label} • ${session.chapterTitle}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                if (session.questions.size > 5) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(session.questions.size) { idx ->
                                            val answered = session.selectedAnswers.containsKey(idx)
                                            val isCurrent = idx == session.currentIndex
                                            Surface(
                                                onClick = { mcqViewModel.jumpToQuestion(idx) },
                                                shape = CircleShape,
                                                color = when {
                                                    isCurrent -> MaterialTheme.colorScheme.primary
                                                    answered -> MaterialTheme.colorScheme.secondaryContainer
                                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                                },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "${idx + 1}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = when {
                                                            isCurrent -> MaterialTheme.colorScheme.onPrimary
                                                            answered -> MaterialTheme.colorScheme.secondary
                                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            val selectedOpt = session.selectedAnswers[session.currentIndex]
                            val hasAnswered = selectedOpt != null

                            StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    val isBookmarked = q.id in bookmarkedQuestionIds
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = q.question,
                                            style = MaterialTheme.typography.titleLarge,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                onBookmarkMcqQuestion(q, session.subjectName, session.classLevel)
                                                bookmarkedQuestionIds = bookmarkedQuestionIds + q.id
                                            },
                                            modifier = Modifier.testTag("mcq_bookmark_question_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.BookmarkAdd,
                                                contentDescription = "Save question to Bookmarks",
                                                tint = if (isBookmarked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    q.options.forEachIndexed { idx, optText ->
                                        val isPicked = selectedOpt == idx
                                        val isCorrect = idx == q.correctIndex
                                        val bgColor = when {
                                            !hasAnswered -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                            isCorrect -> MaterialTheme.colorScheme.secondaryContainer
                                            isPicked && !isCorrect -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        }
                                        val border = when {
                                            !hasAnswered -> MaterialTheme.colorScheme.outline
                                            isCorrect -> MaterialTheme.colorScheme.secondary
                                            isPicked && !isCorrect -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                        }
                                        Surface(
                                            onClick = { if (!hasAnswered) mcqViewModel.selectOption(idx) },
                                            shape = RoundedCornerShape(14.dp),
                                            color = bgColor,
                                            border = BorderStroke(1.dp, border),
                                            modifier = Modifier.fillMaxWidth().testTag("mcq_option_$idx")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${'A' + idx}.",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = optText,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (hasAnswered && isCorrect) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CheckCircle,
                                                        contentDescription = "Correct",
                                                        tint = MaterialTheme.colorScheme.secondary
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    AnimatedVisibility(visible = hasAnswered) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                Text(
                                                    text = "Explanation",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = q.explanation,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { mcqViewModel.previousQuestion() },
                                        enabled = session.currentIndex > 0,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).height(50.dp)
                                    ) {
                                        Text("Previous")
                                    }
                                    val isLast = session.currentIndex == session.questions.lastIndex
                                    Button(
                                        onClick = {
                                            if (isLast) {
                                                mcqViewModel.finishQuiz { completed ->
                                                    savedThisSession = true
                                                    onQuizCompleted(completed)
                                                }
                                            } else {
                                                mcqViewModel.nextQuestion()
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).height(50.dp).testTag("mcq_next_finish_button")
                                    ) {
                                        Text(if (isLast) "Finish & Save" else "Next Question")
                                    }
                                }
                                if (session.currentIndex == session.questions.lastIndex && session.mode == QuizMode.AI_GENERATED) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { mcqViewModel.appendAiBatch(5, selectedDifficulty) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f).testTag("mcq_inline_next_5")
                                        ) {
                                            Text("+ Next 5 MCQs")
                                        }
                                        OutlinedButton(
                                            onClick = { mcqViewModel.appendAiBatch(10, selectedDifficulty) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f).testTag("mcq_inline_next_10")
                                        ) {
                                            Text("+ Next 10 MCQs")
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
}

@Composable
fun MonthlyTestsScreen(
    profileState: UiState<StudentProfile>,
    attemptsState: UiState<List<QuizAttempt>>,
    onLaunchMonthlyTest: (subjectId: String, title: String, questions: List<McqQuestion>, durationSec: Int) -> Unit,
    onBack: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val classLevel = ClassLevel.fromCode(profile?.selectedClass)
    val tests = remember(classLevel) { CurriculumMcqsAndTests.monthlyTests.filter { it.classLevel == classLevel } }
    val monthlyHistory = (attemptsState as? UiState.Success)?.data.orEmpty()
        .filter { it.mode == QuizMode.MONTHLY_TEST.name }

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "Monthly Tests",
                subtitle = "${classLevel.title} • Timed Board Simulations",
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
                item {
                    GradientSectionBanner(
                        title = "Monthly Assessment Hall",
                        subtitle = "Timed 15-minute evaluations aligned with BISE Larkana monthly syllabus schedules.",
                        badgeText = classLevel.title,
                        icon = Icons.Filled.CalendarMonth
                    )
                }

                items(tests, key = { it.id }) { template ->
                    StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = template.monthLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(template.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(template.chaptersCovered, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("${template.durationMinutes} mins • Board Pattern MCQs", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Button(
                                onClick = {
                                    val qs = CurriculumMcqsAndTests.mcqsFor(classLevel, template.subjectId)
                                    onLaunchMonthlyTest(template.subjectId, template.title, qs, template.durationMinutes * 60)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("start_monthly_${template.id}")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Start")
                            }
                        }
                    }
                }

                if (monthlyHistory.isNotEmpty()) {
                    item {
                        Text("Completed Monthly Tests", style = MaterialTheme.typography.titleLarge)
                    }
                    items(monthlyHistory, key = { it.id }) { attempt ->
                        StudyCard3D {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(attempt.chapterTitle, style = MaterialTheme.typography.titleSmall)
                                    Text("${attempt.subjectName} • Class ${attempt.classLevel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = "${attempt.score}/${attempt.totalQuestions}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.secondary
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
fun PastPapersScreen(
    profileState: UiState<StudentProfile>,
    onPracticePastPaperMcqs: (subjectId: String, title: String, questions: List<McqQuestion>) -> Unit,
    onAskAiTutor: (String) -> Unit,
    onBookmarkPaper: (BookmarkType, String, String, String, String, ClassLevel) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data
    val defaultClass = ClassLevel.fromCode(profile?.selectedClass)
    var selectedClassFilter by remember(defaultClass) { mutableStateOf<ClassLevel?>(defaultClass) }
    var selectedYear by remember { mutableStateOf<Int?>(null) }
    var subjectQuery by remember { mutableStateOf("") }

    val availableYears = remember {
        CurriculumPastPapers.pastPapers.map { it.year }.distinct().sortedDescending()
    }
    val papers = remember(selectedClassFilter, selectedYear, subjectQuery) {
        val q = subjectQuery.trim().lowercase()
        CurriculumPastPapers.pastPapers.filter { paper ->
            (selectedClassFilter == null || paper.classLevel == selectedClassFilter) &&
                (selectedYear == null || paper.year == selectedYear) &&
                (q.isBlank() || paper.subjectName.lowercase().contains(q) || paper.session.lowercase().contains(q))
        }
    }

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "BISE Larkana Past Papers",
                subtitle = "${selectedClassFilter?.title ?: "All Classes"} • Model & Official Portal",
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
                item {
                    GradientSectionBanner(
                        title = "BISE Exam Papers Archive",
                        subtitle = "Review Section A MCQs, Section B Short Questions & Section C Descriptive Questions.",
                        badgeText = "${selectedClassFilter?.title ?: "All Classes"} Archive",
                        icon = Icons.Filled.Description
                    )
                }

                item {
                    StudyCard3D(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth().testTag("past_papers_official_source_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Paper Provenance & Official Board", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Bundled cards are In-App Model Practice sets aligned to BISE Larkana format. Check official board notices on biselrk.edu.pk.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(OfficialSourceUrls.BISE_LARKANA_SITE)))
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp).testTag("past_papers_bise_portal_button")
                            ) {
                                Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("BISE Portal")
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = subjectQuery,
                            onValueChange = { subjectQuery = it },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            label = { Text("Filter by subject or session") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("past_papers_search_input")
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedClassFilter == null,
                                    onClick = { selectedClassFilter = null },
                                    label = { Text("All Classes") }
                                )
                            }
                            items(ClassLevel.entries, key = { it.code }) { cls ->
                                FilterChip(
                                    selected = selectedClassFilter == cls,
                                    onClick = { selectedClassFilter = cls },
                                    label = { Text(cls.title) }
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedYear == null,
                                    onClick = { selectedYear = null },
                                    label = { Text("All Years") }
                                )
                            }
                            items(availableYears, key = { it }) { yr ->
                                FilterChip(
                                    selected = selectedYear == yr,
                                    onClick = { selectedYear = yr },
                                    label = { Text("$yr") }
                                )
                            }
                        }
                    }
                }

                if (papers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Description,
                            title = "No Matching Papers",
                            subtitle = "Adjust the Class or Year filter above, or ask the AI Tutor to generate a full mock past paper."
                        )
                    }
                } else {
                    items(papers, key = { it.id }) { paper ->
                        var expanded by remember(paper.id) { mutableStateOf(true) }
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = "${paper.sourceType.badgeLabel} • ${paper.classLevel.title}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${paper.subjectName} — ${paper.year} (${paper.session})", style = MaterialTheme.typography.titleLarge)
                                        Text("${paper.groupShift} Group • ${paper.totalMarks} Marks • ${paper.durationMinutes} mins", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(
                                        onClick = {
                                            val text = buildString {
                                                appendLine("Section B Short Questions:")
                                                paper.sectionBShortQuestions.forEach { appendLine(it) }
                                                appendLine("\nSection C Long Questions:")
                                                paper.sectionCLongQuestions.forEach { appendLine(it) }
                                            }
                                            onBookmarkPaper(
                                                BookmarkType.PAST_PAPER,
                                                "${paper.subjectName} ${paper.year} (${paper.session})",
                                                "BISE Larkana • ${paper.classLevel.title}",
                                                text,
                                                paper.subjectId,
                                                paper.classLevel
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Filled.BookmarkAdd, contentDescription = "Bookmark past paper", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            onPracticePastPaperMcqs(
                                                paper.subjectId,
                                                "${paper.subjectName} ${paper.year} Section A",
                                                paper.sectionAMcqs
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).testTag("practice_pp_${paper.id}")
                                    ) {
                                        Text("Solve Section A")
                                    }
                                    OutlinedButton(
                                        onClick = { expanded = !expanded },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (expanded) "Hide Paper" else "View Qs")
                                    }
                                }

                                AnimatedVisibility(visible = expanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        HorizontalDivider()
                                        Text("Section B — Short Answer Questions", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                                        paper.sectionBShortQuestions.forEach { q ->
                                            Text(q, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        HorizontalDivider()
                                        Text("Section C — Descriptive Questions", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                        paper.sectionCLongQuestions.forEach { q ->
                                            Text(q, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onAskAiTutor("Solve this BISE Larkana ${paper.classLevel.title} ${paper.subjectName} ${paper.year} question step-by-step: ${paper.sectionBShortQuestions.firstOrNull() ?: ""}")
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Filled.QuestionAnswer, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Solve Questions with AI Tutor")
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
}

@Composable
fun ExamPreparationScreen(
    profileState: UiState<StudentProfile>,
    studyGoalsState: UiState<List<ExamPrepTask>>,
    onAddTask: (title: String, subjectName: String, classLevel: ClassLevel) -> Unit,
    onToggleTask: (taskId: String, done: Boolean) -> Unit,
    onDeleteTask: (taskId: String) -> Unit,
    onBack: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val classLevel = ClassLevel.fromCode(profile?.selectedClass)
    var newTaskTitle by remember { mutableStateOf("") }
    var newTaskSubject by remember { mutableStateOf("Physics") }

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "Exam Preparation",
                subtitle = "BISE Larkana Blueprint & Revision Plan",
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
                item {
                    GradientSectionBanner(
                        title = "BISE Paper Pattern (20-40-40)",
                        subtitle = "Section A: 20% MCQs • Section B: 40% Short Answers • Section C: 40% Descriptive.",
                        badgeText = "${classLevel.title} Marking Scheme",
                        icon = Icons.AutoMirrored.Filled.Assignment
                    )
                }

                item {
                    StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Grading & Passing Standards", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("• A-1 Grade: 80% & above  |  A Grade: 70%–79%  |  B Grade: 60%–69%", style = MaterialTheme.typography.bodyMedium)
                            Text("• Passing marks: 33% in each theory and practical component.", style = MaterialTheme.typography.bodyMedium)
                            Text("• Neat diagrams, SI units, and underlined headings raise Section B & C scores.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }

                // Add revision task
                item {
                    StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Personal Revision Checklist", style = MaterialTheme.typography.titleLarge)
                            OutlinedTextField(
                                value = newTaskTitle,
                                onValueChange = { newTaskTitle = it },
                                label = { Text("Add chapter or past paper goal") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("exam_prep_task_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newTaskSubject,
                                    onValueChange = { newTaskSubject = it },
                                    label = { Text("Subject") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        if (newTaskTitle.isNotBlank()) {
                                            onAddTask(newTaskTitle, newTaskSubject, classLevel)
                                            newTaskTitle = ""
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.height(54.dp).testTag("exam_prep_add_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Add revision task")
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }
                        }
                    }
                }

                when (studyGoalsState) {
                    is UiState.Loading -> item { LoadingStateBox("Loading revision checklist...") }
                    is UiState.Error -> item { Text(studyGoalsState.message, color = MaterialTheme.colorScheme.error) }
                    is UiState.Success -> {
                        val tasks = studyGoalsState.data
                        if (tasks.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.AutoMirrored.Filled.Assignment,
                                    title = "No Revision Tasks Yet",
                                    subtitle = "Add your target chapters above to build a synced BISE Larkana exam study plan."
                                )
                            }
                        } else {
                            items(tasks, key = { it.id }) { task ->
                                StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = task.done,
                                            onCheckedChange = { checked -> onToggleTask(task.id, checked) }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(task.title, style = MaterialTheme.typography.titleSmall)
                                            Text("${task.subjectName} • Class ${task.classLevel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { onDeleteTask(task.id) }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete revision task")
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
}

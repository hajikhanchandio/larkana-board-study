package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.EmojiEvents
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.curriculum.ExpansionCatalog
import com.example.data.model.AcademicGroup
import com.example.data.model.CertificateRecord
import com.example.data.model.ClassLevel
import com.example.data.model.CourseLessonKind
import com.example.data.model.CourseLessonStep
import com.example.data.model.CourseProvider
import com.example.data.model.LearningCourse
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.UiState
import com.example.ui.components.CourseCelebrationDialog
import com.example.ui.components.FeatureIcon3D
import com.example.ui.components.FeatureIconPalette
import com.example.ui.components.GradientSectionBanner
import com.example.ui.components.LarkanaTopBar
import com.example.ui.components.StudyCard3D
import kotlinx.coroutines.launch

@Composable
fun CoursesScreen(
    profileState: UiState<StudentProfile>,
    studyTools: StudyToolsSnapshot,
    onToggleLessonCompleted: suspend (String) -> Boolean,
    onSaveCertificate: suspend (CertificateRecord) -> Unit,
    onOpenNotes: (subjectId: String, chapterId: String) -> Unit,
    onOpenMcqPractice: (subjectId: String, chapterTitle: String?) -> Unit,
    onOpenEnglishCoach: () -> Unit,
    onOpenPastPapers: () -> Unit,
    onOpenAchievements: () -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile = (profileState as? UiState.Success)?.data
    val defaultClass = ClassLevel.fromCode(profile?.selectedClass)
    val defaultGroup = AcademicGroup.fromCode(profile?.academicGroup, defaultClass)
    val studentName = profile?.displayName?.ifBlank { "BISE Student" } ?: "BISE Student"
    val avgAccuracyPct = if ((profile?.totalMcqsSolved ?: 0L) > 0L) {
        (((profile?.totalCorrectMcqs ?: 0L).toDouble() / profile!!.totalMcqsSolved.toDouble()) * 100.0).toInt()
    } else 85

    var selectedClass by remember(defaultClass) { mutableStateOf(defaultClass) }
    var showGoogleAiCourses by remember { mutableStateOf(false) }
    var celebratedCourse by remember { mutableStateOf<LearningCourse?>(null) }
    val activeGroup = AcademicGroup.fromCode(defaultGroup.code, selectedClass)
    val courses = remember(selectedClass, activeGroup, showGoogleAiCourses) {
        if (showGoogleAiCourses) {
            ExpansionCatalog.verifiedGoogleAiCourses
        } else {
            ExpansionCatalog.coursesFor(selectedClass, activeGroup)
        }
    }

    fun launchLesson(step: CourseLessonStep) {
        when (step.kind) {
            CourseLessonKind.CHAPTER_NOTES -> {
                if (!step.chapterId.isNullOrBlank()) {
                    onOpenNotes(step.subjectId, step.chapterId)
                }
            }
            CourseLessonKind.MCQ_PRACTICE -> onOpenMcqPractice(step.subjectId, step.chapterTitle)
            CourseLessonKind.ENGLISH_COACH -> onOpenEnglishCoach()
            CourseLessonKind.PAST_PAPER -> onOpenPastPapers()
        }
    }

    fun openExternalCourse(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }.onFailure {
            onNotify("Could not open browser for this course link.")
        }
    }

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "Free Learning Courses",
                subtitle = "${selectedClass.title} • Self-Paced STBB Tracks",
                onBackClick = onBack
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
                item {
                    GradientSectionBanner(
                        title = "Free STBB Study Tracks",
                        subtitle = "Follow guided chapter notes, MCQ drills, and speaking tracks to earn completion certificates.",
                        badgeText = "100% Free Tracks",
                        icon = Icons.Filled.WorkspacePremium
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "google_ai_chip") {
                            FilterChip(
                                selected = showGoogleAiCourses,
                                onClick = { showGoogleAiCourses = true },
                                label = { Text("Free AI Courses (Google)") },
                                modifier = Modifier.testTag("courses_tab_google_ai")
                            )
                        }
                        items(ClassLevel.entries, key = { it.code }) { cls ->
                            FilterChip(
                                selected = !showGoogleAiCourses && selectedClass == cls,
                                onClick = {
                                    showGoogleAiCourses = false
                                    selectedClass = cls
                                },
                                label = { Text(cls.title) },
                                modifier = Modifier.testTag("courses_class_${cls.code}")
                            )
                        }
                    }
                }

                if (showGoogleAiCourses) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "External Google resources below open official Google pages. External Google badges/certificates are issued by Google — separate from independent Marfani Technologies study certificates earned inside this app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                items(courses, key = { it.id }) { course ->
                    val isExternalGoogle = course.provider == CourseProvider.GOOGLE_EXTERNAL
                    var expanded by remember(course.id) { mutableStateOf(false) }
                    val doneCount = course.lessons.count { it.id in studyTools.completedCourseLessonIds }
                    val totalCount = course.lessons.size.coerceAtLeast(1)
                    val progress = doneCount.toFloat() / totalCount.toFloat()
                    val isCompleted = !isExternalGoogle && doneCount == course.lessons.size && course.lessons.isNotEmpty()
                    val existingCert = studyTools.issuedCertificates.firstOrNull { it.courseId == course.id }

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
                                Surface(
                                    color = when {
                                        isExternalGoogle -> MaterialTheme.colorScheme.tertiaryContainer
                                        isCompleted -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.primaryContainer
                                    },
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = when {
                                            isExternalGoogle -> "${course.provider.badgeLabel} • ~${course.estimatedHours}h"
                                            isCompleted -> "Completed • Marfani Technologies Cert"
                                            else -> "~${course.estimatedHours}h • $doneCount/$totalCount Lessons"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when {
                                            isExternalGoogle -> MaterialTheme.colorScheme.onTertiaryContainer
                                            isCompleted -> MaterialTheme.colorScheme.secondary
                                            else -> MaterialTheme.colorScheme.primary
                                        },
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                if (!isExternalGoogle) {
                                    TextButton(onClick = { expanded = !expanded }) {
                                        Text(if (expanded) "Hide Lessons" else "Open Track")
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FeatureIcon3D(
                                    icon = if (isExternalGoogle) Icons.Filled.OpenInNew else Icons.Filled.WorkspacePremium,
                                    palette = if (isExternalGoogle) FeatureIconPalette.SAPPHIRE else FeatureIconPalette.GOLD,
                                    size = 44.dp,
                                    cornerRadius = 13.dp,
                                    enableFloatAnimation = false
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(course.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = course.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (isExternalGoogle) {
                                if (!course.externalCertificateNote.isNullOrBlank()) {
                                    Text(
                                        text = course.externalCertificateNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { course.externalUrl?.let(::openExternalCourse) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("course_open_external_${course.id}")
                                ) {
                                    Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open Official Google Course")
                                }
                            } else {
                                LinearProgressIndicator(
                                    progress = { progress.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                                    color = if (isCompleted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )

                                if (isCompleted) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                if (existingCert == null) {
                                                    val cert = ExpansionCatalog.buildCertificateForCourse(
                                                        course = course,
                                                        studentName = studentName,
                                                        groupTitle = activeGroup.title,
                                                        averageScorePercent = avgAccuracyPct
                                                    )
                                                    onSaveCertificate(cert)
                                                }
                                                onOpenAchievements()
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (existingCert != null) "View Certificate (PDF/PNG)" else "Claim Completion Certificate")
                                    }
                                }
                            }

                            AnimatedVisibility(visible = !isExternalGoogle && expanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    HorizontalDivider()
                                    course.lessons.forEach { step ->
                                        val isStepDone = step.id in studyTools.completedCourseLessonIds
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isStepDone,
                                                onCheckedChange = {
                                                    scope.launch {
                                                        val nowDone = onToggleLessonCompleted(step.id)
                                                        if (nowDone) {
                                                            val nextDone = doneCount + 1
                                                            if (nextDone >= course.lessons.size) {
                                                                if (existingCert == null) {
                                                                    val cert = ExpansionCatalog.buildCertificateForCourse(
                                                                        course = course,
                                                                        studentName = studentName,
                                                                        groupTitle = activeGroup.title,
                                                                        averageScorePercent = avgAccuracyPct
                                                                    )
                                                                    onSaveCertificate(cert)
                                                                }
                                                                celebratedCourse = course
                                                                onNotify("Congratulations! Marfani Technologies certificate unlocked.")
                                                            }
                                                        }
                                                    }
                                                }
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(step.title, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    text = "${step.kind.label} • ${step.durationMinutes} min",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { launchLesson(step) },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Start")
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

    val doneCourse = celebratedCourse
    if (doneCourse != null) {
        CourseCelebrationDialog(
            courseTitle = doneCourse.title,
            studentName = studentName,
            onViewCertificate = {
                celebratedCourse = null
                onOpenAchievements()
            },
            onDismiss = { celebratedCourse = null }
        )
    }
}

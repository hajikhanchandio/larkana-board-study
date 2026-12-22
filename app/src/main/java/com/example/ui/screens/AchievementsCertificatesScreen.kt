package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.curriculum.ExpansionCatalog
import com.example.data.export.DocumentExportHelper
import com.example.data.model.AcademicGroup
import com.example.data.model.CertificateRecord
import com.example.data.model.ClassLevel
import com.example.data.model.QuizAttempt
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientSectionBanner
import com.example.ui.components.LarkanaTopBar
import com.example.ui.components.StudyCard3D
import kotlinx.coroutines.launch

@Composable
fun AchievementsCertificatesScreen(
    profileState: UiState<StudentProfile>,
    attemptsState: UiState<List<QuizAttempt>>,
    studyTools: StudyToolsSnapshot,
    onRecordUnlockedBadges: suspend (List<String>) -> Unit,
    onSaveCertificate: suspend (CertificateRecord) -> Unit,
    onOpenCourses: () -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile = (profileState as? UiState.Success)?.data
    val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()
    val classLevel = ClassLevel.fromCode(profile?.selectedClass)
    val group = AcademicGroup.fromCode(profile?.academicGroup, classLevel)
    val studentName = profile?.displayName?.ifBlank { "BISE Student" } ?: "BISE Student"

    val badges = remember(profile, attempts, studyTools) {
        ExpansionCatalog.evaluateBadges(profile, attempts, studyTools)
    }

    LaunchedEffect(badges) {
        val newlyUnlocked = badges.filter { it.unlocked && it.id !in studyTools.unlockedBadgeDates }.map { it.id }
        if (newlyUnlocked.isNotEmpty()) {
            onRecordUnlockedBadges(newlyUnlocked)
        }
    }

    // Ensure any completed course automatically generates a certificate record if missing
    LaunchedEffect(studyTools.completedCourseLessonIds, studentName) {
        val completedCourses = ExpansionCatalog.freeCourses.filter { course ->
            course.lessons.isNotEmpty() && course.lessons.all { it.id in studyTools.completedCourseLessonIds }
        }
        val existingIds = studyTools.issuedCertificates.map { it.courseId }.toSet()
        val avgPct = if ((profile?.totalMcqsSolved ?: 0L) > 0L) {
            (((profile?.totalCorrectMcqs ?: 0L).toDouble() / profile!!.totalMcqsSolved.toDouble()) * 100.0).toInt()
        } else 85
        completedCourses.filter { it.id !in existingIds }.forEach { course ->
            onSaveCertificate(
                ExpansionCatalog.buildCertificateForCourse(
                    course = course,
                    studentName = studentName,
                    groupTitle = group.title,
                    averageScorePercent = avgPct
                )
            )
        }
    }

    var previewCertificate by remember { mutableStateOf<CertificateRecord?>(null) }
    var isExporting by remember { mutableStateOf(false) }

    if (previewCertificate != null) {
        val cert = previewCertificate!!
        AlertDialog(
            onDismissRequest = { previewCertificate = null },
            title = {
                Text("Study Completion Certificate", fontWeight = FontWeight.Bold)
            },
            text = {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.WorkspacePremium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text("Larkana Board Study", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                        Text(cert.studentName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text("Completed: ${cert.courseTitle}", style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                        Text("${cert.classTitle} • ${cert.academicGroupTitle} • ${cert.completionPercent}%", style = MaterialTheme.typography.bodySmall)
                        Text("Code: ${cert.verificationCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Independent app certificate for self-paced study progress. Not an official BISE Larkana certificate.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        enabled = !isExporting,
                        onClick = {
                            isExporting = true
                            scope.launch {
                                DocumentExportHelper.exportCertificatePdf(context, cert)
                                    .onSuccess { onNotify("Certificate PDF saved: ${it.savedLocationLabel}") }
                                    .onFailure { onNotify(it.message ?: "Failed to export PDF") }
                                isExporting = false
                            }
                        }
                    ) { Text("Save PDF") }
                    TextButton(
                        enabled = !isExporting,
                        onClick = {
                            isExporting = true
                            scope.launch {
                                DocumentExportHelper.exportCertificatePng(context, cert)
                                    .onSuccess { onNotify("Certificate PNG saved: ${it.savedLocationLabel}") }
                                    .onFailure { onNotify(it.message ?: "Failed to export PNG") }
                                isExporting = false
                            }
                        }
                    ) { Text("Save PNG") }
                    TextButton(
                        enabled = !isExporting,
                        onClick = {
                            isExporting = true
                            scope.launch {
                                DocumentExportHelper.exportCertificatePdf(context, cert)
                                    .onSuccess { DocumentExportHelper.launchShareIntent(context, it, "Share Study Certificate") }
                                    .onFailure { onNotify(it.message ?: "Failed to share") }
                                isExporting = false
                            }
                        }
                    ) { Text("Share") }
                }
            },
            dismissButton = {
                TextButton(onClick = { previewCertificate = null }) { Text("Close") }
            }
        )
    }

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "Achievements & Certificates",
                subtitle = "${badges.count { it.unlocked }}/${badges.size} Badges • ${studyTools.issuedCertificates.size} Certificates",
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
                        title = "Study Milestones & Certificates",
                        subtitle = "Earn verified activity badges from real quizzes, chapters, speaking practice, and free courses.",
                        badgeText = "${badges.count { it.unlocked }} Unlocked",
                        icon = Icons.Filled.EmojiEvents
                    )
                }

                item {
                    Text("Independent Completion Certificates", style = MaterialTheme.typography.titleLarge)
                }

                if (studyTools.issuedCertificates.isEmpty()) {
                    item {
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("No Course Certificates Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Complete all lessons in any Free Learning Course to unlock a downloadable PDF & PNG completion certificate.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onOpenCourses,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp).testTag("achievements_open_courses_button")
                                ) {
                                    Text("Browse Free Courses")
                                }
                            }
                        }
                    }
                } else {
                    items(studyTools.issuedCertificates, key = { it.id }) { cert ->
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
                                        Text(cert.courseTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${cert.studentName} • ${cert.classTitle} • Code: ${cert.verificationCode}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    TextButton(onClick = { previewCertificate = cert }) {
                                        Text("Preview")
                                    }
                                }
                                Text(
                                    text = "Independent study milestone certificate (not an official BISE Larkana certificate).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        enabled = !isExporting,
                                        onClick = {
                                            isExporting = true
                                            scope.launch {
                                                DocumentExportHelper.exportCertificatePdf(context, cert)
                                                    .onSuccess { onNotify("Certificate PDF saved: ${it.savedLocationLabel}") }
                                                    .onFailure { onNotify(it.message ?: "Export failed") }
                                                isExporting = false
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("cert_pdf_${cert.courseId}")
                                    ) {
                                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("PDF")
                                    }
                                    OutlinedButton(
                                        enabled = !isExporting,
                                        onClick = {
                                            isExporting = true
                                            scope.launch {
                                                DocumentExportHelper.exportCertificatePng(context, cert)
                                                    .onSuccess { onNotify("Certificate PNG saved: ${it.savedLocationLabel}") }
                                                    .onFailure { onNotify(it.message ?: "Export failed") }
                                                isExporting = false
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("cert_png_${cert.courseId}")
                                    ) {
                                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("PNG")
                                    }
                                    OutlinedButton(
                                        enabled = !isExporting,
                                        onClick = {
                                            isExporting = true
                                            scope.launch {
                                                DocumentExportHelper.exportCertificatePng(context, cert)
                                                    .onSuccess { DocumentExportHelper.launchShareIntent(context, it, "Share Study Certificate") }
                                                    .onFailure { onNotify(it.message ?: "Share failed") }
                                                isExporting = false
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Share")
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Activity Badges", style = MaterialTheme.typography.titleLarge)
                }

                items(badges, key = { it.id }) { badge ->
                    val ratio = badge.currentValue.toFloat() / badge.targetValue.coerceAtLeast(1).toFloat()
                    StudyCard3D(
                        borderColor = if (badge.unlocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth().testTag("badge_${badge.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (badge.unlocked) MaterialTheme.colorScheme.secondaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (badge.unlocked) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                                    contentDescription = if (badge.unlocked) "Unlocked badge" else "Locked badge",
                                    tint = if (badge.unlocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(badge.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${badge.currentValue}/${badge.targetValue}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (badge.unlocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(badge.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                LinearProgressIndicator(
                                    progress = { ratio.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                    color = if (badge.unlocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

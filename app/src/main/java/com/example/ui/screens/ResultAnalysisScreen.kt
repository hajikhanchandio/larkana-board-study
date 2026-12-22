package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.export.DocumentExportHelper
import com.example.data.export.ExportOutcome
import com.example.data.model.AcademicGroup
import com.example.data.model.BiseGradingScheme
import com.example.data.model.ClassLevel
import com.example.data.model.QuizAttempt
import com.example.data.model.ResultAnalysisRecord
import com.example.data.model.ResultInputSource
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.SubjectMarkEntry
import com.example.data.model.UiState
import com.example.data.result.BiseGradingEngine
import com.example.ui.components.AnimatedAccuracyRing
import com.example.ui.components.GradientSectionBanner
import com.example.ui.components.LarkanaTopBar
import com.example.ui.components.StudyCard3D
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private data class EditableSubjectRow(
    val id: String,
    val name: String,
    val obtainedText: String,
    val totalText: String
)

@Composable
fun ResultAnalysisScreen(
    profileState: UiState<StudentProfile>,
    attemptsState: UiState<List<QuizAttempt>>,
    studyTools: StudyToolsSnapshot,
    onSaveAnalysis: suspend (ResultAnalysisRecord) -> Unit,
    onDeleteAnalysis: suspend (String) -> Unit,
    onOpenMcqPractice: () -> Unit,
    onOpenSubjects: () -> Unit,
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

    var selectedSource by remember { mutableStateOf(ResultInputSource.MANUAL_MARKSHEET) }
    var selectedScheme by remember { mutableStateOf(BiseGradingScheme.IBCC_40) }
    var analysisTitle by remember(classLevel) { mutableStateOf("${classLevel.title} Board Result Analysis") }

    val subjectRows = remember { mutableStateListOf<EditableSubjectRow>() }
    var uploadedImageUri by remember { mutableStateOf<Uri?>(null) }
    var uploadedPdfPath by remember { mutableStateOf<String?>(null) }
    var uploadedDocName by remember { mutableStateOf("") }
    var pdfBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pdfPageIdx by remember { mutableStateOf(0) }
    var pdfTotalPages by remember { mutableStateOf(0) }
    var isExporting by remember { mutableStateOf(false) }
    var lastExportOutcome by remember { mutableStateOf<ExportOutcome?>(null) }

    fun loadClassTemplateRows() {
        subjectRows.clear()
        CurriculumCatalog.subjectsFor(classLevel, group).forEachIndexed { idx, subj ->
            subjectRows.add(
                EditableSubjectRow(
                    id = "tpl_${subj.id}_$idx",
                    name = subj.name,
                    obtainedText = "",
                    totalText = subj.totalMarks.toString()
                )
            )
        }
    }

    fun loadQuizHistoryRows() {
        subjectRows.clear()
        BiseGradingEngine.entriesFromQuizAttempts(attempts).forEach { entry ->
            subjectRows.add(
                EditableSubjectRow(
                    id = entry.id,
                    name = entry.subjectName,
                    obtainedText = BiseGradingEngine.formatNumber(entry.obtainedMarks),
                    totalText = BiseGradingEngine.formatNumber(entry.totalMarks)
                )
            )
        }
    }

    LaunchedEffect(classLevel, group) {
        if (subjectRows.isEmpty()) {
            loadClassTemplateRows()
        }
    }

    LaunchedEffect(uploadedPdfPath, pdfPageIdx) {
        val path = uploadedPdfPath
        if (path.isNullOrBlank()) {
            pdfBitmap = null
            pdfTotalPages = 0
        } else {
            val file = File(path)
            if (file.exists()) {
                pdfTotalPages = DocumentExportHelper.getPdfPageCount(file)
                DocumentExportHelper.renderPdfPageBitmap(file, pdfPageIdx, 960)
                    .onSuccess { pdfBitmap = it }
                    .onFailure { onNotify("Could not preview PDF page.") }
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            uploadedPdfPath = null
            uploadedImageUri = uri
            uploadedDocName = DocumentExportHelper.resolveDisplayName(context, uri) ?: "Marksheet Image"
            selectedSource = ResultInputSource.UPLOADED_DOCUMENT_ASSISTED
            if (subjectRows.isEmpty()) loadClassTemplateRows()
            onNotify("Marksheet image loaded for visual inspection. Confirm or enter your marks below.")
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                DocumentExportHelper.copyUserPdfToLocal(context, uri, "marksheet_upload")
                    .onSuccess { (path, displayName) ->
                        uploadedImageUri = null
                        uploadedPdfPath = path
                        uploadedDocName = displayName
                        pdfPageIdx = 0
                        selectedSource = ResultInputSource.UPLOADED_DOCUMENT_ASSISTED
                        if (subjectRows.isEmpty()) loadClassTemplateRows()
                        onNotify("PDF marksheet loaded. Inspect pages below and confirm subject marks.")
                    }
                    .onFailure { err ->
                        onNotify(err.message ?: "Could not open PDF file.")
                    }
            }
        }
    }

    val parsedEntries = subjectRows.mapNotNull { row ->
        val obtained = row.obtainedText.trim().toDoubleOrNull() ?: return@mapNotNull null
        val total = row.totalText.trim().toDoubleOrNull() ?: return@mapNotNull null
        SubjectMarkEntry(
            id = row.id,
            subjectName = row.name.trim(),
            obtainedMarks = obtained,
            totalMarks = total
        )
    }
    val validationError = if (parsedEntries.isEmpty()) {
        "Enter marks for at least one subject to preview diagnostics."
    } else {
        BiseGradingEngine.validateEntries(parsedEntries)
    }
    val report = remember(parsedEntries, selectedScheme, validationError) {
        if (validationError == null) BiseGradingEngine.evaluate(parsedEntries, selectedScheme) else null
    }

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "Smart Result Analysis",
                subtitle = "${classLevel.title} • ${selectedScheme.title}",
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
                        title = "Result Diagnostics & Exports",
                        subtitle = "Evaluate weak subjects under verified BISE grading standards and download PDF or PNG reports.",
                        badgeText = "Personal Study Tool",
                        icon = Icons.Filled.Analytics
                    )
                }

                // Input Source Selector
                item {
                    StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("1. Choose Result Input Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ResultInputSource.entries, key = { it.name }) { mode ->
                                    FilterChip(
                                        selected = selectedSource == mode,
                                        onClick = {
                                            selectedSource = mode
                                            when (mode) {
                                                ResultInputSource.QUIZ_HISTORY -> loadQuizHistoryRows()
                                                ResultInputSource.MANUAL_MARKSHEET -> if (subjectRows.isEmpty()) loadClassTemplateRows()
                                                ResultInputSource.UPLOADED_DOCUMENT_ASSISTED -> if (subjectRows.isEmpty()) loadClassTemplateRows()
                                            }
                                        },
                                        label = { Text(mode.label) },
                                        modifier = Modifier.testTag("result_source_${mode.name.lowercase()}")
                                    )
                                }
                            }

                            if (selectedSource == ResultInputSource.UPLOADED_DOCUMENT_ASSISTED) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "PDF / Image Marksheet Upload Fallback",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Upload your downloaded BISE result PDF or screenshot to inspect it on-device while confirming marks below. Automatic extraction from the official Board Results WebView is not performed.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f).height(48.dp).testTag("result_upload_pdf_button")
                                            ) {
                                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Upload PDF")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f).height(48.dp).testTag("result_upload_image_button")
                                            ) {
                                                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Pick Image")
                                            }
                                        }
                                        if (uploadedDocName.isNotBlank()) {
                                            Text(
                                                text = "Loaded file: $uploadedDocName",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        if (uploadedImageUri != null) {
                                            AsyncImage(
                                                model = uploadedImageUri,
                                                contentDescription = "Uploaded marksheet preview",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(max = 260.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                            )
                                        }
                                        if (pdfBitmap != null) {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Image(
                                                    bitmap = pdfBitmap!!.asImageBitmap(),
                                                    contentDescription = "Uploaded PDF page preview",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(max = 280.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                )
                                                if (pdfTotalPages > 1) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        TextButton(
                                                            onClick = { if (pdfPageIdx > 0) pdfPageIdx-- },
                                                            enabled = pdfPageIdx > 0
                                                        ) { Text("Prev Page") }
                                                        Text(
                                                            "Page ${pdfPageIdx + 1} / $pdfTotalPages",
                                                            style = MaterialTheme.typography.labelMedium
                                                        )
                                                        TextButton(
                                                            onClick = { if (pdfPageIdx < pdfTotalPages - 1) pdfPageIdx++ },
                                                            enabled = pdfPageIdx < pdfTotalPages - 1
                                                        ) { Text("Next Page") }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else if (selectedSource == ResultInputSource.QUIZ_HISTORY && attempts.isEmpty()) {
                                Text(
                                    text = "No quiz attempts recorded yet. Complete a quiz in MCQ Practice or switch to Manual Marksheet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Grading Scheme Selector
                item {
                    StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("2. Select Applicable BISE Grading Standard", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(BiseGradingScheme.entries, key = { it.code }) { scheme ->
                                    FilterChip(
                                        selected = selectedScheme == scheme,
                                        onClick = { selectedScheme = scheme },
                                        label = { Text(scheme.title) },
                                        modifier = Modifier.testTag("result_scheme_${scheme.code.lowercase()}")
                                    )
                                }
                            }
                            Text(
                                text = selectedScheme.summaryNote + ". Check your BISE Larkana session notice if unsure which scale applies to your exam year.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Subject Marks Editor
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
                                Text("3. Subject Marks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { loadClassTemplateRows() }) {
                                        Text("Load Class ${classLevel.code}")
                                    }
                                    TextButton(
                                        onClick = {
                                            subjectRows.add(
                                                EditableSubjectRow(
                                                    id = "row_${UUID.randomUUID().toString().take(6)}",
                                                    name = "",
                                                    obtainedText = "",
                                                    totalText = "100"
                                                )
                                            )
                                        },
                                        modifier = Modifier.testTag("result_add_subject_button")
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add")
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = analysisTitle,
                                onValueChange = { analysisTitle = it },
                                label = { Text("Report Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            subjectRows.forEachIndexed { idx, row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = row.name,
                                        onValueChange = { subjectRows[idx] = row.copy(name = it) },
                                        label = { Text("Subject") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.4f)
                                    )
                                    OutlinedTextField(
                                        value = row.obtainedText,
                                        onValueChange = { subjectRows[idx] = row.copy(obtainedText = it) },
                                        label = { Text("Obt.") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(0.8f)
                                    )
                                    OutlinedTextField(
                                        value = row.totalText,
                                        onValueChange = { subjectRows[idx] = row.copy(totalText = it) },
                                        label = { Text("Max") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(0.8f)
                                    )
                                    IconButton(
                                        onClick = { subjectRows.removeAt(idx) }
                                    ) {
                                        Icon(
                                            Icons.Filled.DeleteOutline,
                                            contentDescription = "Remove subject row"
                                        )
                                    }
                                }
                            }

                            if (validationError != null) {
                                Text(
                                    text = validationError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                // Live Evaluation & Download Actions
                if (report != null) {
                    item {
                        val currentRecord = remember(analysisTitle, classLevel, group, selectedScheme, selectedSource, parsedEntries, uploadedDocName) {
                            BiseGradingEngine.buildRecord(
                                title = analysisTitle,
                                classLevel = classLevel,
                                group = group,
                                scheme = selectedScheme,
                                inputSource = selectedSource,
                                entries = parsedEntries,
                                uploadedDocName = uploadedDocName
                            )
                        }

                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AnimatedAccuracyRing(
                                        progress = (report.overallPercentage / 100.0).toFloat(),
                                        centerLabel = "${BiseGradingEngine.formatNumber(report.overallPercentage)}%",
                                        caption = "Grade ${report.overallGrade}",
                                        size = 94.dp,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        indicatorColor = if (report.overallPassed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                        textColor = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "${BiseGradingEngine.formatNumber(report.totalObtained)} / ${BiseGradingEngine.formatNumber(report.totalMaximum)} Marks",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = report.overallRemarks,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (report.overallPassed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = report.scheme.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                HorizontalDivider()

                                report.subjectDiagnostics.forEach { diag ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(diag.subjectName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = "${BiseGradingEngine.formatNumber(diag.obtainedMarks)}/${BiseGradingEngine.formatNumber(diag.totalMarks)} • ${BiseGradingEngine.formatNumber(diag.percentage)}% (${diag.grade})",
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = if (diag.passed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { (diag.percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                                            color = if (diag.passed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        if (!diag.passed || diag.percentage < 60.0) {
                                            Text(
                                                text = diag.recommendation,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Actionable Study Plan", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text(report.summaryRecommendation, style = MaterialTheme.typography.bodySmall)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = onOpenSubjects, modifier = Modifier.weight(1f).height(48.dp)) {
                                                Text("Revise Notes")
                                            }
                                            OutlinedButton(onClick = onOpenMcqPractice, modifier = Modifier.weight(1f).height(48.dp)) {
                                                Text("Practice MCQs")
                                            }
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        scope.launch {
                                            onSaveAnalysis(currentRecord)
                                            onNotify("Result analysis saved to device")
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("result_save_analysis_button")
                                ) {
                                    Icon(Icons.Filled.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save Analysis Report")
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        enabled = !isExporting,
                                        onClick = {
                                            isExporting = true
                                            scope.launch {
                                                DocumentExportHelper.exportResultAnalysisPdf(context, studentName, currentRecord, report)
                                                    .onSuccess { outcome ->
                                                        lastExportOutcome = outcome
                                                        onSaveAnalysis(currentRecord)
                                                        onNotify("PDF saved: ${outcome.savedLocationLabel}")
                                                    }
                                                    .onFailure { onNotify(it.message ?: "Failed to export PDF") }
                                                isExporting = false
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("result_export_pdf_button")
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
                                                DocumentExportHelper.exportResultAnalysisPng(context, studentName, currentRecord, report)
                                                    .onSuccess { outcome ->
                                                        lastExportOutcome = outcome
                                                        onSaveAnalysis(currentRecord)
                                                        onNotify("PNG saved: ${outcome.savedLocationLabel}")
                                                    }
                                                    .onFailure { onNotify(it.message ?: "Failed to export PNG") }
                                                isExporting = false
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("result_export_png_button")
                                    ) {
                                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("PNG")
                                    }
                                    OutlinedButton(
                                        enabled = !isExporting,
                                        onClick = {
                                            val ready = lastExportOutcome
                                            if (ready != null) {
                                                DocumentExportHelper.launchShareIntent(context, ready, "Share Result Analysis")
                                            } else {
                                                isExporting = true
                                                scope.launch {
                                                    DocumentExportHelper.exportResultAnalysisPdf(context, studentName, currentRecord, report)
                                                        .onSuccess { outcome ->
                                                            lastExportOutcome = outcome
                                                            DocumentExportHelper.launchShareIntent(context, outcome, "Share Result Analysis PDF")
                                                        }
                                                        .onFailure { onNotify(it.message ?: "Failed to share") }
                                                    isExporting = false
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("result_share_button")
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Share")
                                    }
                                }
                                if (lastExportOutcome != null) {
                                    Text(
                                        text = "Last export saved to: ${lastExportOutcome!!.savedLocationLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Saved Result Analyses History
                if (studyTools.savedAnalyses.isNotEmpty()) {
                    item {
                        Text("Saved Result Analyses", style = MaterialTheme.typography.titleLarge)
                    }
                    items(studyTools.savedAnalyses, key = { it.id }) { saved ->
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(saved.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${BiseGradingEngine.formatNumber(saved.overallPercentage)}% • Grade ${saved.overallGrade} • ${BiseGradingScheme.fromCode(saved.gradingSchemeCode).title}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    if (saved.weakSubjectsSummary.isNotBlank()) {
                                        Text(
                                            text = saved.weakSubjectsSummary,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { scope.launch { onDeleteAnalysis(saved.id) } }
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete saved result analysis")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

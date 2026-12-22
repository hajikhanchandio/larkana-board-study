package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.curriculum.ExpansionCatalog
import com.example.data.export.DocumentExportHelper
import com.example.data.model.ClassLevel
import com.example.data.model.OfficialSourceUrls
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.TextbookMedium
import com.example.data.model.TextbookResource
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientSectionBanner
import com.example.ui.components.LarkanaTopBar
import com.example.ui.components.StudyCard3D
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun TextbookLibraryScreen(
    profileState: UiState<StudentProfile>,
    studyTools: StudyToolsSnapshot,
    onSaveLocalTextbookPdf: suspend (textbookId: String, absolutePath: String) -> Unit,
    onAskAiTutor: (String) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile = (profileState as? UiState.Success)?.data
    val initialClass = ClassLevel.fromCode(profile?.selectedClass)

    var selectedClass by remember(initialClass) { mutableStateOf(initialClass) }
    var selectedMedium by remember { mutableStateOf<TextbookMedium?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var pendingAttachTextbook by remember { mutableStateOf<TextbookResource?>(null) }
    var activeReaderFile by remember { mutableStateOf<Pair<String, File>?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val book = pendingAttachTextbook
        pendingAttachTextbook = null
        if (uri != null && book != null) {
            scope.launch {
                DocumentExportHelper.copyUserPdfToLocal(context, uri, book.textbookCode)
                    .onSuccess { (path, _) ->
                        onSaveLocalTextbookPdf(book.id, path)
                        activeReaderFile = book.title to File(path)
                        onNotify("Saved ${book.title} PDF for offline reading")
                    }
                    .onFailure { err ->
                        onNotify(err.message ?: "Could not open selected PDF file.")
                    }
            }
        }
    }

    val books = remember(selectedClass, selectedMedium, searchQuery) {
        ExpansionCatalog.textbooksFor(selectedClass, selectedMedium, searchQuery)
    }

    fun openOfficialPortal(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }.onFailure {
            onNotify("No browser app available to open $url")
        }
    }

    if (activeReaderFile != null) {
        val (title, file) = activeReaderFile!!
        OfflinePdfReaderDialog(
            title = title,
            pdfFile = file,
            onDismiss = { activeReaderFile = null }
        )
    }

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "STBB Textbook Library",
                subtitle = "Classes 9–12 • Verified Official eBooks Portal",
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
                        title = "Free STBB Textbooks (9–12)",
                        subtitle = "Browse Class 9–12 Sindh Textbook Board subjects across English, Urdu & Sindhi mediums.",
                        badgeText = "Official STBB Portals",
                        icon = Icons.AutoMirrored.Filled.MenuBook
                    )
                }

                // Official STBB Portal Card + Honest Availability/Data Note
                item {
                    StudyCard3D(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                        modifier = Modifier.fillMaxWidth().testTag("textbook_official_portal_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Official Sindh Textbook Board eBooks",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "All textbook downloads route directly to verified STBB government portals. Availability depends on STBB's servers and uses your mobile data.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { openOfficialPortal(OfficialSourceUrls.STBB_EBOOKS_PORTAL) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1.2f).height(48.dp).testTag("textbook_open_stbb_ebooks_button")
                                ) {
                                    Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("STBB eBooks")
                                }
                                OutlinedButton(
                                    onClick = { openOfficialPortal(OfficialSourceUrls.STBB_MAIN_SITE) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("textbook_open_stbb_home_button")
                                ) {
                                    Text("stbb.edu.pk")
                                }
                            }
                        }
                    }
                }

                // Filters
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            label = { Text("Search subject or STBB code") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("textbook_search_input")
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ClassLevel.entries, key = { it.code }) { cls ->
                                FilterChip(
                                    selected = selectedClass == cls,
                                    onClick = { selectedClass = cls },
                                    label = { Text(cls.title) },
                                    modifier = Modifier.testTag("textbook_class_${cls.code}")
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedMedium == null,
                                    onClick = { selectedMedium = null },
                                    label = { Text("All Mediums") },
                                    modifier = Modifier.testTag("textbook_medium_all")
                                )
                            }
                            items(TextbookMedium.entries, key = { it.name }) { med ->
                                FilterChip(
                                    selected = selectedMedium == med,
                                    onClick = { selectedMedium = med },
                                    label = { Text(med.label) },
                                    modifier = Modifier.testTag("textbook_medium_${med.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                if (books.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            title = "No Textbooks Match Filter",
                            subtitle = "Try switching Medium or Class above, or open the official STBB eBooks portal directly."
                        )
                    }
                } else {
                    items(books, key = { it.id }) { book ->
                        val localPath = studyTools.downloadedTextbookPaths[book.id]
                        val hasOfflinePdf = !localPath.isNullOrBlank() && File(localPath).exists()
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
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
                                            text = "${book.textbookCode} • ${book.medium.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    if (hasOfflinePdf) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Filled.CheckCircle,
                                                contentDescription = "Offline PDF Ready",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                "Offline Ready",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${book.title} (${book.classLevel.title})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${book.chaptersCount} Syllabus Units • ${book.sourceAttribution}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            if (hasOfflinePdf && localPath != null) {
                                                activeReaderFile = book.title to File(localPath)
                                            } else {
                                                openOfficialPortal(book.officialPortalUrl)
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1.2f).height(48.dp)
                                    ) {
                                        Icon(
                                            if (hasOfflinePdf) Icons.Filled.PictureAsPdf else Icons.Filled.Language,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (hasOfflinePdf) "Read Offline" else "Official STBB")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            pendingAttachTextbook = book
                                            pdfPicker.launch(arrayOf("application/pdf"))
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (hasOfflinePdf) "Replace PDF" else "Open PDF")
                                    }
                                    IconButton(
                                        onClick = {
                                            onAskAiTutor("Summarize the key topics and BISE exam priorities from STBB ${book.classLevel.title} ${book.title}.")
                                        }
                                    ) {
                                        Icon(
                                            Icons.Filled.QuestionAnswer,
                                            contentDescription = "Ask AI Tutor about ${book.title}",
                                            tint = MaterialTheme.colorScheme.primary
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
private fun OfflinePdfReaderDialog(
    title: String,
    pdfFile: File,
    onDismiss: () -> Unit
) {
    var totalPages by remember(pdfFile) { mutableStateOf(0) }
    var currentPage by remember(pdfFile) { mutableStateOf(0) }
    var pageBitmap by remember(pdfFile) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(pdfFile) { mutableStateOf(true) }
    var nightMode by remember { mutableStateOf(false) }

    LaunchedEffect(pdfFile, currentPage) {
        isLoading = true
        totalPages = DocumentExportHelper.getPdfPageCount(pdfFile)
        DocumentExportHelper.renderPdfPageBitmap(pdfFile, currentPage, 1080)
            .onSuccess { pageBitmap = it }
        isLoading = false
    }

    val nightInvertMatrix = remember {
        ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { nightMode = !nightMode }) {
                    Icon(
                        if (nightMode) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        contentDescription = "Toggle night reading mode"
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 420.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator()
                    } else if (pageBitmap != null) {
                        Image(
                            bitmap = pageBitmap!!.asImageBitmap(),
                            contentDescription = "Textbook PDF page ${currentPage + 1}",
                            contentScale = ContentScale.Fit,
                            colorFilter = if (nightMode) ColorFilter.colorMatrix(nightInvertMatrix) else null,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text("Unable to render PDF page.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { if (currentPage > 0) currentPage-- },
                        enabled = currentPage > 0
                    ) { Text("Prev") }
                    Text(
                        text = if (totalPages > 0) "Page ${currentPage + 1} / $totalPages" else "PDF Reader",
                        style = MaterialTheme.typography.labelLarge
                    )
                    OutlinedButton(
                        onClick = { if (currentPage < totalPages - 1) currentPage++ },
                        enabled = currentPage < totalPages - 1
                    ) { Text("Next") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

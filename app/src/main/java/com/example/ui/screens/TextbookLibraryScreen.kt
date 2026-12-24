package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.curriculum.ExpansionCatalog
import com.example.data.curriculum.StbbOfficialCatalog
import com.example.data.export.DocumentExportHelper
import com.example.data.model.ClassLevel
import com.example.data.model.OfficialSourceUrls
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.TextbookMedium
import com.example.data.model.TextbookResource
import com.example.data.model.UiState
import com.example.data.textbook.StbbPortalRepository
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeatureArtwork3D
import com.example.ui.components.GradientSectionBanner
import com.example.ui.components.LarkanaTopBar
import com.example.ui.components.StudyCard3D
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private data class DownloadProgressState(
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L
)

@Composable
fun TextbookLibraryScreen(
    profileState: UiState<StudentProfile>,
    studyTools: StudyToolsSnapshot,
    onSaveLocalTextbookPdf: suspend (textbookId: String, absolutePath: String) -> Unit,
    onDeleteLocalTextbookPdf: suspend (textbookId: String) -> Unit = {},
    onAskAiTutor: (String) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile = (profileState as? UiState.Success)?.data
    val initialClass = ClassLevel.fromCode(profile?.selectedClass)

    var selectedClass by remember(initialClass) { mutableStateOf(initialClass) }
    var selectedSubject by remember { mutableStateOf<String?>(null) }
    var selectedMedium by remember { mutableStateOf<TextbookMedium?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var pendingAttachTextbook by remember { mutableStateOf<TextbookResource?>(null) }
    var activeReaderBook by remember { mutableStateOf<Pair<TextbookResource, File>?>(null) }

    val liveBooksByClass = remember { mutableStateMapOf<ClassLevel, List<TextbookResource>>() }
    var isSyncingClass by remember { mutableStateOf(false) }
    var syncStatusMessage by remember { mutableStateOf<String?>(null) }
    var syncError by remember { mutableStateOf(false) }

    val activeDownloads = remember { mutableStateMapOf<String, DownloadProgressState>() }
    val downloadErrors = remember { mutableStateMapOf<String, String>() }
    val publicDownloadUris = remember { mutableStateMapOf<String, Uri>() }

    val classBooks = remember(selectedClass, liveBooksByClass[selectedClass]) {
        (liveBooksByClass[selectedClass] ?: StbbOfficialCatalog.allVerifiedBooks.filter { it.classLevel == selectedClass })
            .distinctBy { it.stbbBookId ?: it.id }
    }
    val mediumCounts = remember(selectedClass, classBooks) {
        ExpansionCatalog.textbookMediumCountsFor(selectedClass, classBooks)
    }
    val availableSubjects = remember(selectedClass, classBooks) {
        ExpansionCatalog.textbookSubjectsFor(selectedClass, classBooks)
    }
    val books = remember(selectedClass, selectedSubject, selectedMedium, searchQuery, classBooks) {
        ExpansionCatalog.textbooksFor(
            classLevel = selectedClass,
            medium = selectedMedium,
            query = searchQuery,
            subjectTitle = selectedSubject,
            sourceBooks = classBooks
        )
    }
    val combinedBooks = remember(selectedClass, selectedSubject, selectedMedium, searchQuery, classBooks) {
        ExpansionCatalog.combinedTextbooksFor(
            classLevel = selectedClass,
            medium = selectedMedium,
            query = searchQuery,
            subjectTitle = selectedSubject,
            sourceBooks = classBooks
        )
    }
    val offlineCountInClass = remember(classBooks, studyTools.downloadedTextbookPaths) {
        classBooks.count { book ->
            val p = studyTools.downloadedTextbookPaths[book.id]
            !p.isNullOrBlank() && File(p).exists()
        }
    }
    val offlineCountInFiltered = remember(books, studyTools.downloadedTextbookPaths) {
        books.count { book ->
            val p = studyTools.downloadedTextbookPaths[book.id]
            !p.isNullOrBlank() && File(p).exists()
        }
    }
    val unavailableNotes = remember(selectedClass) {
        StbbOfficialCatalog.unavailableOnPortalNotes(selectedClass)
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val book = pendingAttachTextbook
        pendingAttachTextbook = null
        if (uri != null && book != null) {
            scope.launch {
                DocumentExportHelper.copyUserPdfToLocal(context, uri, book.textbookCode)
                    .onSuccess { (path, _) ->
                        downloadErrors.remove(book.id)
                        onSaveLocalTextbookPdf(book.id, path)
                        activeReaderBook = book to File(path)
                        onNotify("Saved ${book.title} PDF for offline reading")
                    }
                    .onFailure { err ->
                        onNotify(err.message ?: "Could not open selected PDF file.")
                    }
            }
        }
    }

    fun openOfficialPortal(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }.onFailure {
            onNotify("No browser app available to open $url")
        }
    }

    fun refreshLiveCatalog() {
        if (isSyncingClass) return
        isSyncingClass = true
        syncError = false
        syncStatusMessage = "Syncing ${selectedClass.title} catalog from ebooks.stbb.edu.pk..."
        val targetClass = selectedClass
        scope.launch {
            val result = StbbPortalRepository.fetchLiveClassBooks(targetClass)
            if (result.syncedFromLivePortal) {
                liveBooksByClass[targetClass] = result.books
                syncError = false
            } else {
                syncError = true
            }
            syncStatusMessage = result.statusMessage
            isSyncingClass = false
        }
    }

    fun saveCopyToPublicDownloads(book: TextbookResource, localFile: File) {
        val displayName = DocumentExportHelper.buildTextbookPdfFileName(
            title = book.title,
            classLabel = book.classLevel.title,
            mediumLabel = book.medium.label,
            stbbBookId = book.stbbBookId
        )
        scope.launch {
            DocumentExportHelper.savePdfToPublicDownloads(context, localFile, displayName)
                .onSuccess { outcome ->
                    outcome.uri?.let { publicDownloadUris[book.id] = it }
                    onNotify("Saved ${book.title} to ${outcome.savedLocationLabel}")
                }
                .onFailure { err ->
                    onNotify(err.message ?: "Could not save copy to Downloads folder.")
                }
        }
    }

    fun startFreeDownload(book: TextbookResource) {
        if (activeDownloads.containsKey(book.id)) return
        downloadErrors.remove(book.id)
        activeDownloads[book.id] = DownloadProgressState(progress = 0f, downloadedBytes = 0L, totalBytes = -1L)
        scope.launch {
            val res = StbbPortalRepository.downloadBookPdf(
                context = context,
                book = book,
                onProgress = { pct, done, total ->
                    activeDownloads[book.id] = DownloadProgressState(pct, done, total)
                }
            )
            activeDownloads.remove(book.id)
            res.onSuccess { outcome ->
                outcome.publicDownloadsUri?.let { publicDownloadUris[book.id] = it }
                onSaveLocalTextbookPdf(book.id, outcome.absolutePath)
                val where = if (outcome.savedToPublicDownloads) {
                    outcome.savedLocationLabel
                } else {
                    "App Offline Storage (${outcome.savedLocationLabel})"
                }
                onNotify("Downloaded ${book.title} (${formatMb(outcome.bytesWritten)}) → $where")
            }.onFailure { err ->
                val msg = err.message ?: "Download failed. Try opening the official STBB book page."
                downloadErrors[book.id] = msg
                onNotify(msg)
            }
        }
    }

    if (activeReaderBook != null) {
        val (book, file) = activeReaderBook!!
        val displayName = DocumentExportHelper.buildTextbookPdfFileName(
            title = book.title,
            classLabel = book.classLevel.title,
            mediumLabel = book.medium.label,
            stbbBookId = book.stbbBookId
        )
        FullScreenPdfReaderDialog(
            title = "${book.title} (${book.medium.label})",
            subtitle = "${book.classLevel.title} • ${book.subjectName}",
            pdfFile = file,
            publicDownloadsUri = publicDownloadUris[book.id],
            onSaveToDownloads = { saveCopyToPublicDownloads(book, file) },
            onOpenExternally = {
                DocumentExportHelper.openPdfExternally(context, file, displayName, publicDownloadUris[book.id])
                    .onFailure { onNotify("No external PDF reader app found on this device.") }
            },
            onShare = {
                DocumentExportHelper.sharePdfFile(context, file, displayName, publicDownloadUris[book.id])
                    .onFailure { onNotify("Could not share this PDF file.") }
            },
            onRemoveBrokenFile = {
                scope.launch {
                    runCatching { file.delete() }
                    publicDownloadUris.remove(book.id)
                    onDeleteLocalTextbookPdf(book.id)
                    activeReaderBook = null
                    onNotify("Removed local copy of ${book.title}")
                }
            },
            onDismiss = { activeReaderBook = null }
        )
    }

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "STBB Textbook Library",
                subtitle = "${StbbOfficialCatalog.allVerifiedBooks.size} Verified Official Books (Classes 9–12)",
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
                        subtitle = "Verified Sindh Textbook Board catalog with English, Urdu & Sindhi PDFs for in-app reading and offline download.",
                        badgeText = "56 Verified Books",
                        icon = Icons.AutoMirrored.Filled.MenuBook
                    )
                }

                // Official STBB Portal Sync & Attribution Card
                item {
                    StudyCard3D(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.40f),
                        modifier = Modifier.fillMaxWidth().testTag("textbook_official_portal_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FeatureArtwork3D(
                                    resId = R.drawable.img_3d_stbb_books,
                                    glowColor = Color(0xFF059669),
                                    size = 56.dp,
                                    cornerRadius = 16.dp,
                                    contentDescription = "STBB Textbooks"
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Sindh Textbook Board eBooks",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Free downloads fetch a fresh signed link directly from STBB's official book page (uses your data).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { refreshLiveCatalog() },
                                    enabled = !isSyncingClass,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1.15f)
                                        .height(48.dp)
                                        .testTag("textbook_sync_catalog_button")
                                ) {
                                    if (isSyncingClass) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isSyncingClass) "Syncing..." else "Sync Live List")
                                }
                                OutlinedButton(
                                    onClick = { openOfficialPortal(OfficialSourceUrls.STBB_EBOOKS_PORTAL) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("textbook_open_stbb_ebooks_button")
                                ) {
                                    Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Official Site")
                                }
                            }
                            AnimatedVisibility(visible = !syncStatusMessage.isNullOrBlank()) {
                                Text(
                                    text = syncStatusMessage.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (syncError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }

                // Filters & Accurate Counters
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            label = { Text("Search book title, subject, medium or ID") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("textbook_search_input")
                        )
                        val counterText = if (books.size == classBooks.size) {
                            "${classBooks.size} books in ${selectedClass.title} • $offlineCountInClass saved offline"
                        } else {
                            "${books.size} of ${classBooks.size} books shown • $offlineCountInFiltered saved offline"
                        }
                        Text(
                            text = counterText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("textbook_counter_label")
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ClassLevel.entries, key = { it.code }) { cls ->
                                val countForCls = (liveBooksByClass[cls]
                                    ?: StbbOfficialCatalog.allVerifiedBooks.filter { it.classLevel == cls }).size
                                FilterChip(
                                    selected = selectedClass == cls,
                                    onClick = {
                                        selectedClass = cls
                                        selectedSubject = null
                                    },
                                    label = { Text("${cls.title} ($countForCls)") },
                                    modifier = Modifier.testTag("textbook_class_${cls.code}")
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedSubject == null,
                                    onClick = { selectedSubject = null },
                                    label = { Text("All Subjects") },
                                    modifier = Modifier.testTag("textbook_subject_all")
                                )
                            }
                            items(availableSubjects, key = { it }) { subj ->
                                FilterChip(
                                    selected = selectedSubject == subj,
                                    onClick = { selectedSubject = if (selectedSubject == subj) null else subj },
                                    label = { Text(subj) },
                                    modifier = Modifier.testTag("textbook_subject_${subj.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedMedium == null,
                                    onClick = { selectedMedium = null },
                                    label = { Text("All Mediums (${classBooks.size})") },
                                    modifier = Modifier.testTag("textbook_medium_all")
                                )
                            }
                            items(TextbookMedium.entries, key = { it.name }) { med ->
                                val medCount = mediumCounts[med] ?: 0
                                FilterChip(
                                    selected = selectedMedium == med,
                                    onClick = { selectedMedium = if (selectedMedium == med) null else med },
                                    label = { Text("${med.label} ($medCount)") },
                                    modifier = Modifier.testTag("textbook_medium_${med.name.lowercase()}")
                                )
                            }
                        }
                        if (offlineCountInClass > 0) {
                            OutlinedButton(
                                onClick = {
                                    DocumentExportHelper.openDownloadsApp(context)
                                        .onFailure {
                                            onNotify("Open your phone's File Manager → Downloads → LarkanaBoardStudy.")
                                        }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("textbook_open_downloads_folder_button")
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Downloads Folder (LarkanaBoardStudy)")
                            }
                        }
                    }
                }

                if (books.isEmpty() && combinedBooks.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            title = "No Verified Books Match Filter",
                            subtitle = "STBB may not currently publish this subject in the selected medium for ${selectedClass.title}. Try clearing a filter below."
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                selectedSubject = null
                                selectedMedium = null
                                searchQuery = ""
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("textbook_clear_filters_button")
                        ) {
                            Text("Clear Filters")
                        }
                    }
                } else {
                    items(books, key = { it.id }) { book ->
                        val localPath = studyTools.downloadedTextbookPaths[book.id]
                        val localFile = remember(localPath) {
                            localPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() && it.length() > 512L }
                        }
                        val hasOfflinePdf = localFile != null
                        val dlState = activeDownloads[book.id]
                        val dlError = downloadErrors[book.id]

                        TextbookCatalogCard(
                            book = book,
                            hasOfflinePdf = hasOfflinePdf,
                            downloadState = dlState,
                            downloadError = dlError,
                            onDownload = { startFreeDownload(book) },
                            onReadOffline = {
                                if (localFile != null) {
                                    activeReaderBook = book to localFile
                                }
                            },
                            onOpenExternal = {
                                if (localFile != null) {
                                    val displayName = DocumentExportHelper.buildTextbookPdfFileName(
                                        book.title,
                                        book.classLevel.title,
                                        book.medium.label,
                                        book.stbbBookId
                                    )
                                    DocumentExportHelper.openPdfExternally(context, localFile, displayName, publicDownloadUris[book.id])
                                        .onFailure { onNotify("No external PDF reader app found.") }
                                }
                            },
                            onSaveToDownloads = {
                                if (localFile != null) saveCopyToPublicDownloads(book, localFile)
                            },
                            onDeleteOffline = {
                                scope.launch {
                                    localFile?.let { runCatching { it.delete() } }
                                    publicDownloadUris.remove(book.id)
                                    onDeleteLocalTextbookPdf(book.id)
                                    onNotify("Removed offline copy of ${book.title}")
                                }
                            },
                            onImportPdf = {
                                pendingAttachTextbook = book
                                pdfPicker.launch(arrayOf("application/pdf"))
                            },
                            onOpenOfficialPage = { openOfficialPortal(book.officialPortalUrl) },
                            onAskAiTutor = {
                                onAskAiTutor("Summarize the key topics and BISE exam priorities from STBB ${book.classLevel.title} ${book.title} (${book.medium.label}).")
                            }
                        )
                    }

                    if (combinedBooks.isNotEmpty()) {
                        item(key = "combined_editions_header") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .testTag("textbook_combined_editions_header"),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Combined Official Editions (${selectedClass.title})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Verified STBB books published under an adjacent class that also cover ${selectedClass.title}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        items(combinedBooks, key = { "combined_${it.id}" }) { book ->
                            val localPath = studyTools.downloadedTextbookPaths[book.id]
                            val localFile = remember(localPath) {
                                localPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() && it.length() > 512L }
                            }
                            val hasOfflinePdf = localFile != null
                            val dlState = activeDownloads[book.id]
                            val dlError = downloadErrors[book.id]

                            TextbookCatalogCard(
                                book = book,
                                hasOfflinePdf = hasOfflinePdf,
                                downloadState = dlState,
                                downloadError = dlError,
                                onDownload = { startFreeDownload(book) },
                                onReadOffline = {
                                    if (localFile != null) {
                                        activeReaderBook = book to localFile
                                    }
                                },
                                onOpenExternal = {
                                    if (localFile != null) {
                                        val displayName = DocumentExportHelper.buildTextbookPdfFileName(
                                            book.title,
                                            book.classLevel.title,
                                            book.medium.label,
                                            book.stbbBookId
                                        )
                                        DocumentExportHelper.openPdfExternally(context, localFile, displayName, publicDownloadUris[book.id])
                                            .onFailure { onNotify("No external PDF reader app found.") }
                                    }
                                },
                                onSaveToDownloads = {
                                    if (localFile != null) saveCopyToPublicDownloads(book, localFile)
                                },
                                onDeleteOffline = {
                                    scope.launch {
                                        localFile?.let { runCatching { it.delete() } }
                                        publicDownloadUris.remove(book.id)
                                        onDeleteLocalTextbookPdf(book.id)
                                        onNotify("Removed offline copy of ${book.title}")
                                    }
                                },
                                onImportPdf = {
                                    pendingAttachTextbook = book
                                    pdfPicker.launch(arrayOf("application/pdf"))
                                },
                                onOpenOfficialPage = { openOfficialPortal(book.officialPortalUrl) },
                                onAskAiTutor = {
                                    onAskAiTutor("Summarize the key topics and BISE exam priorities from STBB ${book.classLevel.title} ${book.title} (${book.medium.label}).")
                                }
                            )
                        }
                    }
                }

                // Transparent note for subjects/mediums not currently published on STBB's portal
                if (unavailableNotes.isNotEmpty()) {
                    item {
                        StudyCard3D(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth().testTag("textbook_unavailable_notes_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Currently Unavailable on STBB (${selectedClass.title})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                unavailableNotes.forEach { note ->
                                    Text(
                                        text = "• $note",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "We never list fake or placeholder books. Tap Sync Live List anytime to check for newly uploaded STBB editions.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(10.dp)) }
            }
        }
    }
}

@Composable
private fun TextbookCatalogCard(
    book: TextbookResource,
    hasOfflinePdf: Boolean,
    downloadState: DownloadProgressState?,
    downloadError: String?,
    onDownload: () -> Unit,
    onReadOffline: () -> Unit,
    onOpenExternal: () -> Unit,
    onSaveToDownloads: () -> Unit,
    onDeleteOffline: () -> Unit,
    onImportPdf: () -> Unit,
    onOpenOfficialPage: () -> Unit,
    onAskAiTutor: () -> Unit
) {
    val isDownloading = downloadState != null
    val mediumColor = when (book.medium) {
        TextbookMedium.ENGLISH -> Color(0xFF0284C7)
        TextbookMedium.URDU -> Color(0xFF059669)
        TextbookMedium.SINDHI -> Color(0xFFD97706)
    }

    StudyCard3D(modifier = Modifier.fillMaxWidth().testTag("textbook_card_${book.stbbBookId ?: book.id}")) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Real STBB textbook cover thumbnail with clean offline fallback
                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .height(92.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(mediumColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!book.coverUrl.isNullOrBlank()) {
                        SubcomposeAsyncImage(
                            model = book.coverUrl,
                            contentDescription = "${book.title} cover",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            loading = {
                                Icon(
                                    Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = mediumColor.copy(alpha = 0.65f),
                                    modifier = Modifier.size(28.dp)
                                )
                            },
                            error = {
                                Icon(
                                    Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = mediumColor,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        )
                    } else {
                        Icon(
                            Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = mediumColor,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = mediumColor.copy(alpha = 0.15f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = book.medium.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = mediumColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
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
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    "Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else if (book.stbbBookId != null) {
                            Text(
                                text = "STBB #${book.stbbBookId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val metaParts = buildList {
                        add(book.classLevel.title)
                        if (book.subjectName.isNotBlank()) add(book.subjectName)
                        if (book.chaptersCount > 0) add("${book.chaptersCount} syllabus units")
                    }
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (book.availabilityNote.isNotBlank()) {
                        Text(
                            text = book.availabilityNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (isDownloading) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (downloadState.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { downloadState.progress },
                            modifier = Modifier.fillMaxWidth().clip(CircleShape)
                        )
                        Text(
                            text = "Downloading PDF: ${formatMb(downloadState.downloadedBytes)} / ${formatMb(downloadState.totalBytes)} (${(downloadState.progress * 100).toInt()}%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(CircleShape))
                        Text(
                            text = "Connecting to STBB portal... ${formatMb(downloadState.downloadedBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!downloadError.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = downloadError,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (hasOfflinePdf) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onReadOffline,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.2f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Read PDF", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenExternal,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Open App", maxLines = 1)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onSaveToDownloads,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save to Downloads", maxLines = 1)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onImportPdf) {
                                Icon(
                                    Icons.Filled.FolderOpen,
                                    contentDescription = "Replace local PDF for ${book.title}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = onAskAiTutor) {
                                Icon(
                                    Icons.Filled.QuestionAnswer,
                                    contentDescription = "Ask AI Tutor about ${book.title}",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = onDeleteOffline) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete offline copy of ${book.title}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onDownload,
                        enabled = !isDownloading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.35f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isDownloading) "Downloading..." else "Download PDF", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenOfficialPage,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.9f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Web", maxLines = 1)
                    }
                    IconButton(onClick = onImportPdf) {
                        Icon(
                            Icons.Filled.FolderOpen,
                            contentDescription = "Import local PDF for ${book.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onAskAiTutor) {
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

private fun formatMb(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
    else "${(bytes / 1024L).coerceAtLeast(1L)} KB"
}


package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.export.DocumentExportHelper
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenPdfReaderDialog(
    title: String,
    subtitle: String,
    pdfFile: File,
    publicDownloadsUri: Uri?,
    onSaveToDownloads: () -> Unit,
    onOpenExternally: () -> Unit,
    onShare: () -> Unit,
    onRemoveBrokenFile: () -> Unit,
    onDismiss: () -> Unit
) {
    var totalPages by remember(pdfFile) { mutableIntStateOf(0) }
    var currentPage by remember(pdfFile) { mutableIntStateOf(0) }
    var pageBitmap by remember(pdfFile) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(pdfFile) { mutableStateOf(true) }
    var renderError by remember(pdfFile) { mutableStateOf<String?>(null) }
    var nightMode by remember { mutableStateOf(false) }

    var zoomScale by remember(pdfFile) { mutableFloatStateOf(1f) }
    var panX by remember(pdfFile) { mutableFloatStateOf(0f) }
    var panY by remember(pdfFile) { mutableFloatStateOf(0f) }

    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpPageInput by remember { mutableStateOf("") }
    var sliderPreviewPage by remember(currentPage) { mutableFloatStateOf(currentPage.toFloat()) }

    val renderWidthPx = if (zoomScale > 1.75f) 1440 else 1080

    LaunchedEffect(pdfFile, currentPage, renderWidthPx > 1080) {
        isLoading = pageBitmap == null
        renderError = null
        val count = if (totalPages > 0) totalPages else DocumentExportHelper.getPdfPageCount(pdfFile)
        totalPages = count
        if (count <= 0) {
            pageBitmap = null
            renderError = "This PDF file appears empty or unreadable. Try downloading it again."
        } else {
            val safePage = currentPage.coerceIn(0, count - 1)
            if (safePage != currentPage) currentPage = safePage
            DocumentExportHelper.renderPdfPageBitmap(pdfFile, safePage, renderWidthPx)
                .onSuccess { newBmp ->
                    pageBitmap = newBmp
                }
                .onFailure { err ->
                    pageBitmap = null
                    renderError = err.message ?: "Unable to render PDF page."
                }
        }
        isLoading = false
    }

    DisposableEffect(pdfFile) {
        onDispose {
            pageBitmap = null
        }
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

    fun resetZoom() {
        zoomScale = 1f
        panX = 0f
        panY = 0f
    }

    fun goToPage(index: Int) {
        if (totalPages <= 0) return
        val target = index.coerceIn(0, totalPages - 1)
        if (target != currentPage) {
            currentPage = target
            resetZoom()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)

        Surface(
            color = if (nightMode) Color(0xFF0F172A) else MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .testTag("pdf_fullscreen_reader")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (totalPages > 0) {
                                    "Page ${currentPage + 1} of $totalPages • ${(zoomScale * 100).roundToInt()}%"
                                } else {
                                    subtitle
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (nightMode) Color(0xFFCBD5E1) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("pdf_reader_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close PDF reader"
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { nightMode = !nightMode },
                            modifier = Modifier.testTag("pdf_reader_night_mode_button")
                        ) {
                            Icon(
                                imageVector = if (nightMode) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = if (nightMode) "Switch to day reading mode" else "Switch to night reading mode"
                            )
                        }
                        IconButton(
                            onClick = onSaveToDownloads,
                            modifier = Modifier.testTag("pdf_reader_save_downloads_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = if (publicDownloadsUri != null) {
                                    "Save another copy to Downloads"
                                } else {
                                    "Save PDF to Downloads folder"
                                }
                            )
                        }
                        IconButton(
                            onClick = onOpenExternally,
                            modifier = Modifier.testTag("pdf_reader_open_external_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open in external PDF reader"
                            )
                        }
                        IconButton(
                            onClick = onShare,
                            modifier = Modifier.testTag("pdf_reader_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Share PDF"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (nightMode) Color(0xFF0F172A) else MaterialTheme.colorScheme.surface,
                        titleContentColor = if (nightMode) Color.White else MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = if (nightMode) Color.White else MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = if (nightMode) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                )

                HorizontalDivider(
                    color = if (nightMode) Color(0xFF334155) else MaterialTheme.colorScheme.outlineVariant
                )

                // Zoomable / Pannable PDF Page Canvas
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(if (nightMode) Color(0xFF020617) else MaterialTheme.colorScheme.surfaceVariant)
                        .pointerInput(pdfFile, currentPage) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (zoomScale > 1.1f) {
                                        resetZoom()
                                    } else {
                                        zoomScale = 2.2f
                                        panX = 0f
                                        panY = 0f
                                    }
                                }
                            )
                        }
                        .pointerInput(pdfFile, currentPage) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (zoomScale * zoom).coerceIn(1f, 4f)
                                zoomScale = nextScale
                                if (nextScale <= 1.01f) {
                                    panX = 0f
                                    panY = 0f
                                } else {
                                    val maxOffsetX = (size.width * (nextScale - 1f)) / 2f
                                    val maxOffsetY = (size.height * (nextScale - 1f)) / 2f
                                    panX = (panX + pan.x).coerceIn(-maxOffsetX, maxOffsetX)
                                    panY = (panY + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isLoading -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Rendering page ${currentPage + 1}...",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (nightMode) Color(0xFFCBD5E1) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        pageBitmap != null -> Image(
                            bitmap = pageBitmap!!.asImageBitmap(),
                            contentDescription = "$title page ${currentPage + 1} of $totalPages",
                            contentScale = ContentScale.Fit,
                            colorFilter = if (nightMode) ColorFilter.colorMatrix(nightInvertMatrix) else null,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                                .graphicsLayer {
                                    scaleX = zoomScale
                                    scaleY = zoomScale
                                    translationX = panX
                                    translationY = panY
                                }
                        )

                        else -> Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = renderError ?: "Unable to render PDF page.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (nightMode) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = onOpenExternally) {
                                    Text("Open Externally")
                                }
                                OutlinedButton(onClick = onRemoveBrokenFile) {
                                    Text("Remove File")
                                }
                            }
                        }
                    }
                }

                // Bottom Controls: Page Scrubber, Zoom & Page Navigation
                Surface(
                    color = if (nightMode) Color(0xFF0F172A) else MaterialTheme.colorScheme.surface,
                    contentColor = if (nightMode) Color.White else MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (totalPages > 1) {
                            Slider(
                                value = sliderPreviewPage.coerceIn(0f, (totalPages - 1).toFloat()),
                                onValueChange = { sliderPreviewPage = it },
                                onValueChangeFinished = {
                                    goToPage(sliderPreviewPage.roundToInt())
                                },
                                valueRange = 0f..(totalPages - 1).toFloat(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pdf_reader_page_slider")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Zoom Controls
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val next = (zoomScale - 0.5f).coerceAtLeast(1f)
                                        zoomScale = next
                                        if (next <= 1.01f) {
                                            panX = 0f
                                            panY = 0f
                                        }
                                    },
                                    enabled = zoomScale > 1.05f,
                                    modifier = Modifier.testTag("pdf_reader_zoom_out_button")
                                ) {
                                    Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out")
                                }
                                IconButton(
                                    onClick = { resetZoom() },
                                    modifier = Modifier.testTag("pdf_reader_fit_screen_button")
                                ) {
                                    Icon(Icons.Filled.FitScreen, contentDescription = "Fit page to screen")
                                }
                                IconButton(
                                    onClick = {
                                        zoomScale = (zoomScale + 0.5f).coerceAtMost(4f)
                                    },
                                    enabled = zoomScale < 3.95f,
                                    modifier = Modifier.testTag("pdf_reader_zoom_in_button")
                                ) {
                                    Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in")
                                }
                            }

                            // Page Navigation
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { goToPage(currentPage - 1) },
                                    enabled = currentPage > 0,
                                    modifier = Modifier.testTag("pdf_reader_prev_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = "Previous page")
                                }
                                Surface(
                                    color = if (nightMode) Color(0xFF1E293B) else MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .clickable(enabled = totalPages > 1) {
                                            jumpPageInput = (currentPage + 1).toString()
                                            showJumpDialog = true
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("pdf_reader_page_jump_button")
                                ) {
                                    Text(
                                        text = if (totalPages > 0) "${currentPage + 1} / $totalPages" else "—",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (nightMode) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                IconButton(
                                    onClick = { goToPage(currentPage + 1) },
                                    enabled = currentPage < totalPages - 1,
                                    modifier = Modifier.testTag("pdf_reader_next_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = "Next page")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showJumpDialog) {
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text("Go to Page") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter a page number between 1 and $totalPages.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = jumpPageInput,
                        onValueChange = { raw ->
                            jumpPageInput = raw.filter { it.isDigit() }.take(5)
                        },
                        label = { Text("Page number") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_reader_jump_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = jumpPageInput.toIntOrNull()
                        if (target != null && target in 1..totalPages) {
                            goToPage(target - 1)
                        }
                        showJumpDialog = false
                    },
                    modifier = Modifier.testTag("pdf_reader_jump_confirm_button")
                ) {
                    Text("Go")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("Cancel")
                }
            }
        )
    }
}

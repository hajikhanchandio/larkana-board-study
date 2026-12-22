package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.os.Message
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.export.DocumentExportHelper
import com.example.data.firebase.GeminiTutorRepository
import com.example.data.model.AcademicGroup
import com.example.data.model.AiResultAnalysisOutput
import com.example.data.model.ClassLevel
import com.example.data.result.BoardResultTextExtractor
import com.example.ui.components.AiResultAnalysisDialog
import com.example.ui.components.LarkanaTopBar
import com.example.ui.components.StudyCard3D
import kotlinx.coroutines.launch

object BiseResultsPortal {
    const val OFFICIAL_RESULTS_URL = "https://results.biselrk.edu.pk"
    const val OFFICIAL_SITE_URL = "https://www.biselrk.edu.pk"
    const val DISCLAIMER_TEXT =
        "Officially Approved by BISE Larkana. Official student board results portal loaded securely inside this app."
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BoardResultsScreen(
    onBack: () -> Unit,
    studentName: String = "Student",
    studentPhotoUrl: String? = null,
    classLevel: ClassLevel = ClassLevel.CLASS_9,
    academicGroup: AcademicGroup = AcademicGroup.SCIENCE_BIO,
    tutorRepository: GeminiTutorRepository? = null,
    onOpenUploadFallback: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var currentUrl by remember { mutableStateOf(BiseResultsPortal.OFFICIAL_RESULTS_URL) }
    var pageErrorMessage by remember { mutableStateOf<String?>(null) }
    var showAnalysisDialog by remember { mutableStateOf(false) }
    var isAnalyzingResult by remember { mutableStateOf(false) }
    var isDownloadingPdf by remember { mutableStateOf(false) }
    var analysisResult by remember { mutableStateOf<AiResultAnalysisOutput?>(null) }

    BackHandler(enabled = canGoBack && !showAnalysisDialog) {
        webViewRef?.goBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
        }
    }

    fun navigateInApp(url: String) {
        pageErrorMessage = null
        currentUrl = url
        webViewRef?.loadUrl(url)
    }

    fun triggerAnalyzeCurrentPage() {
        val activeWebView = webViewRef
        showAnalysisDialog = true
        isAnalyzingResult = true
        analysisResult = null

        if (activeWebView == null) {
            analysisResult = BoardResultTextExtractor.parseVerifiedFields(
                rawText = "",
                studentName = studentName,
                studentPhotoUrl = studentPhotoUrl
            )
            isAnalyzingResult = false
            return
        }

        activeWebView.evaluateJavascript(BoardResultTextExtractor.READ_ONLY_EXTRACTION_JS) { rawJson ->
            val extracted = BoardResultTextExtractor.unpackWebViewEvalJson(rawJson)
            scope.launch {
                val computed = if (tutorRepository != null) {
                    tutorRepository.analyzeExtractedBoardResult(
                        extractedText = extracted,
                        classLevel = classLevel,
                        academicGroup = academicGroup,
                        studentName = studentName,
                        studentPhotoUrl = studentPhotoUrl
                    )
                } else {
                    BoardResultTextExtractor.parseVerifiedFields(
                        rawText = extracted,
                        studentName = studentName,
                        studentPhotoUrl = studentPhotoUrl
                    )
                }
                analysisResult = computed
                isAnalyzingResult = false
            }
        }
    }

    fun exportAnalysisPdf(output: AiResultAnalysisOutput) {
        if (isDownloadingPdf) return
        isDownloadingPdf = true
        scope.launch {
            DocumentExportHelper.exportCapturedResultPdf(
                context = context,
                result = output,
                classLevelTitle = classLevel.title
            ).onSuccess { outcome ->
                Toast.makeText(
                    context,
                    "Saved PDF: ${outcome.savedLocationLabel}",
                    Toast.LENGTH_LONG
                ).show()
                runCatching {
                    DocumentExportHelper.launchShareIntent(
                        context = context,
                        outcome = outcome,
                        chooserTitle = "Share Result PDF"
                    )
                }
            }.onFailure {
                Toast.makeText(
                    context,
                    "Could not create result PDF. Please try again.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            isDownloadingPdf = false
        }
    }

    fun triggerDownloadCurrentPageResult() {
        val activeWebView = webViewRef
        if (activeWebView == null) {
            analysisResult = BoardResultTextExtractor.parseVerifiedFields(
                rawText = "",
                studentName = studentName,
                studentPhotoUrl = studentPhotoUrl
            )
            showAnalysisDialog = true
            return
        }
        activeWebView.evaluateJavascript(BoardResultTextExtractor.READ_ONLY_EXTRACTION_JS) { rawJson ->
            val extracted = BoardResultTextExtractor.unpackWebViewEvalJson(rawJson)
            val parsed = BoardResultTextExtractor.parseVerifiedFields(
                rawText = extracted,
                studentName = studentName,
                studentPhotoUrl = studentPhotoUrl
            )
            if (parsed.extractionFailed) {
                analysisResult = parsed
                showAnalysisDialog = true
            } else {
                analysisResult = parsed
                exportAnalysisPdf(parsed)
            }
        }
    }

    Scaffold(
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { triggerDownloadCurrentPageResult() },
                        enabled = !isDownloadingPdf,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("results_download_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isDownloadingPdf) "Saving PDF..." else "Download Result",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Button(
                        onClick = { triggerAnalyzeCurrentPage() },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("results_analyze_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Analyze Result",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        topBar = {
            LarkanaTopBar(
                title = "Board Results",
                subtitle = currentUrl.removePrefix("https://").removePrefix("http://").take(42),
                onBackClick = onBack,
                actions = {
                    IconButton(
                        onClick = { webViewRef?.goBack() },
                        enabled = canGoBack,
                        modifier = Modifier.testTag("results_web_back")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous page")
                    }
                    IconButton(
                        onClick = { webViewRef?.goForward() },
                        enabled = canGoForward,
                        modifier = Modifier.testTag("results_web_forward")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next page")
                    }
                    IconButton(
                        onClick = { navigateInApp(BiseResultsPortal.OFFICIAL_RESULTS_URL) },
                        modifier = Modifier.testTag("results_web_home")
                    ) {
                        Icon(Icons.Filled.Home, contentDescription = "Results home")
                    }
                    IconButton(
                        onClick = {
                            pageErrorMessage = null
                            webViewRef?.reload()
                        },
                        modifier = Modifier.testTag("results_web_reload")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reload results page")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = BiseResultsPortal.DISCLAIMER_TEXT,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.testTag("results_disclaimer_text")
                    )
                }
            }

            // Easy quick-switch chips so students can move between Results Search and Main BISE Site inside the WebView
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp)
                    )
                    FilterChip(
                        selected = currentUrl.contains("biselrk.com", ignoreCase = true),
                        onClick = { navigateInApp(BiseResultsPortal.OFFICIAL_RESULTS_URL) },
                        label = {
                            Text(
                                text = "Results Portal",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("results_chip_portal")
                    )
                    FilterChip(
                        selected = currentUrl.contains("biselrk.edu.pk", ignoreCase = true),
                        onClick = { navigateInApp(BiseResultsPortal.OFFICIAL_SITE_URL) },
                        label = {
                            Text(
                                text = "BISE Website",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("results_chip_official_site")
                    )
                }
            }

            if (isLoading && progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            val webView = this
                            webViewRef = webView
                            CookieManager.getInstance().apply {
                                setAcceptCookie(true)
                                setAcceptThirdPartyCookies(webView, true)
                            }
                            settings.apply {
                                javaScriptEnabled = true
                                javaScriptCanOpenWindowsAutomatically = true
                                setSupportMultipleWindows(true)
                                domStorageEnabled = true
                                allowContentAccess = true
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                builtInZoomControls = true
                                displayZoomControls = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                cacheMode = WebSettings.LOAD_DEFAULT
                            }

                            setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                                runCatching {
                                    val fileName = URLUtil.guessFileName(url, contentDisposition, mimetype)
                                    val request = DownloadManager.Request(Uri.parse(url)).apply {
                                        setMimeType(mimetype)
                                        addRequestHeader("User-Agent", userAgent)
                                        setTitle(fileName)
                                        setDescription("Downloading BISE Larkana document")
                                        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                                    }
                                    val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                    dm.enqueue(request)
                                    Toast.makeText(ctx, "Downloading $fileName...", Toast.LENGTH_SHORT).show()
                                }.onFailure {
                                    Toast.makeText(ctx, "Could not start file download.", Toast.LENGTH_SHORT).show()
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                    isLoading = newProgress < 100
                                }

                                // Keep target="_blank" or window.open() links strictly inside this in-app WebView
                                override fun onCreateWindow(
                                    view: WebView?,
                                    isDialog: Boolean,
                                    isUserGesture: Boolean,
                                    resultMsg: Message?
                                ): Boolean {
                                    val targetUrl = view?.hitTestResult?.extra
                                    if (!targetUrl.isNullOrBlank() && targetUrl.startsWith("http", ignoreCase = true)) {
                                        view.loadUrl(targetUrl)
                                        return false
                                    }
                                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                    val tempWebView = WebView(ctx).apply {
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                popupView: WebView?,
                                                request: WebResourceRequest?
                                            ): Boolean {
                                                val url = request?.url?.toString()
                                                if (!url.isNullOrBlank()) {
                                                    view?.loadUrl(url)
                                                }
                                                popupView?.destroy()
                                                return true
                                            }
                                        }
                                    }
                                    transport.webView = tempWebView
                                    resultMsg.sendToTarget()
                                    return true
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val url = request?.url?.toString().orEmpty()
                                    return if (url.startsWith("http://", ignoreCase = true) ||
                                        url.startsWith("https://", ignoreCase = true)
                                    ) {
                                        // Keep all web navigation inside the integrated WebView
                                        false
                                    } else {
                                        true
                                    }
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    isLoading = true
                                    pageErrorMessage = null
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        isLoading = false
                                        pageErrorMessage = error?.description?.toString()
                                            ?.takeIf { it.isNotBlank() }
                                            ?: "Unable to reach BISE Larkana results portal. Please check your internet connection."
                                    }
                                }
                            }
                            loadUrl(BiseResultsPortal.OFFICIAL_RESULTS_URL)
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("results_webview")
                )

                if (!pageErrorMessage.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        StudyCard3D(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Could Not Load Portal",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = pageErrorMessage!!,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { navigateInApp(BiseResultsPortal.OFFICIAL_RESULTS_URL) },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Retry Portal")
                                    }
                                    OutlinedButton(
                                        onClick = { navigateInApp(BiseResultsPortal.OFFICIAL_SITE_URL) },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("BISE Main Site")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAnalysisDialog) {
        AiResultAnalysisDialog(
            isLoading = isAnalyzingResult,
            result = analysisResult,
            studentName = studentName,
            studentPhotoUrl = studentPhotoUrl,
            onDownloadPdf = analysisResult?.takeIf { !it.extractionFailed }?.let { output ->
                { exportAnalysisPdf(output) }
            },
            isDownloadingPdf = isDownloadingPdf,
            onUploadFallback = {
                showAnalysisDialog = false
                if (onOpenUploadFallback != null) {
                    onOpenUploadFallback()
                } else {
                    Toast.makeText(
                        context,
                        "Open Smart Result Analyzer from Study Hub to upload a PDF or screenshot.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onDismiss = { showAnalysisDialog = false }
        )
    }
}

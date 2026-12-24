package com.example.data.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.model.BiseGradingScheme
import com.example.data.model.CertificateRecord
import com.example.data.model.ResultAnalysisRecord
import com.example.data.model.ResultInputSource
import com.example.data.result.BiseGradingEngine
import com.example.data.result.EvaluatedResultReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportOutcome(
    val fileName: String,
    val shareUri: Uri,
    val savedLocationLabel: String,
    val mimeType: String
)

object DocumentExportHelper {

    private fun dateFormatted(ms: Long): String =
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(ms))

    private fun shortDateFormatted(ms: Long): String =
        SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(ms))

    private fun sanitizeFileToken(raw: String): String =
        raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "larkana_study" }

    private fun createExportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply {
            mkdirs()
            listFiles()?.forEach { old ->
                if (System.currentTimeMillis() - old.lastModified() > 24 * 60 * 60 * 1000L) {
                    old.delete()
                }
            }
        }

    private fun saveToDownloadsOrAppFiles(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String
    ): Pair<Uri, String> {
        val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", sourceFile)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/LarkanaBoardStudy")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val itemUri = resolver.insert(collection, values)
            if (itemUri != null) {
                runCatching {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        sourceFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                }.onSuccess {
                    return shareUri to "Downloads/LarkanaBoardStudy/$displayName"
                }.onFailure {
                    resolver.delete(itemUri, null, null)
                }
            }
        }
        val permanentDir = File(context.filesDir, "exports").apply { mkdirs() }
        val permanentCopy = File(permanentDir, displayName)
        sourceFile.copyTo(permanentCopy, overwrite = true)
        return shareUri to "App Exports/$displayName"
    }

    fun launchShareIntent(context: Context, outcome: ExportOutcome, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = outcome.mimeType
            putExtra(Intent.EXTRA_STREAM, outcome.shareUri)
            putExtra(Intent.EXTRA_SUBJECT, outcome.fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    data class PublicPdfSaveResult(
        val uri: Uri?,
        val savedLocationLabel: String,
        val isPublicDownloads: Boolean,
        val displayName: String
    )

    fun buildTextbookPdfFileName(
        title: String,
        classLabel: String,
        mediumLabel: String,
        stbbBookId: Int? = null
    ): String {
        val base = sanitizeFileToken(title)
        val cls = sanitizeFileToken(classLabel).take(12)
        val med = sanitizeFileToken(mediumLabel).take(10)
        val suffix = stbbBookId?.let { "_$it" }.orEmpty()
        return "${base}_${cls}_${med}${suffix}.pdf"
    }

    suspend fun savePdfToPublicDownloads(
        context: Context,
        sourceFile: File,
        displayName: String
    ): Result<PublicPdfSaveResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(sourceFile.exists() && sourceFile.length() > 0L) {
                "Source PDF file does not exist or is empty."
            }
            val safeDisplayName = if (displayName.endsWith(".pdf", ignoreCase = true)) {
                displayName
            } else {
                "$displayName.pdf"
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeDisplayName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/LarkanaBoardStudy")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val itemUri = resolver.insert(collection, values)
                if (itemUri != null) {
                    val writeResult = runCatching {
                        resolver.openOutputStream(itemUri)?.use { out ->
                            sourceFile.inputStream().use { input -> input.copyTo(out) }
                        } ?: throw IllegalStateException("Could not open Downloads output stream.")
                        val readyValues = ContentValues().apply {
                            put(MediaStore.Downloads.IS_PENDING, 0)
                        }
                        resolver.update(itemUri, readyValues, null, null)
                    }
                    if (writeResult.isSuccess) {
                        return@runCatching PublicPdfSaveResult(
                            uri = itemUri,
                            savedLocationLabel = "Downloads/LarkanaBoardStudy/$safeDisplayName",
                            isPublicDownloads = true,
                            displayName = safeDisplayName
                        )
                    } else {
                        runCatching { resolver.delete(itemUri, null, null) }
                    }
                }
            }

            // Scoped fallback for API 24–28 or if MediaStore insert fails
            val appDownloads = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?.let { File(it, "LarkanaBoardStudy") }
                ?: File(context.filesDir, "stbb_textbooks")
            appDownloads.mkdirs()
            val copyFile = File(appDownloads, safeDisplayName)
            if (copyFile.absolutePath != sourceFile.absolutePath) {
                sourceFile.copyTo(copyFile, overwrite = true)
            }
            val providerUri = runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", sourceFile)
            }.getOrNull()
            PublicPdfSaveResult(
                uri = providerUri,
                savedLocationLabel = "App Downloads/$safeDisplayName",
                isPublicDownloads = false,
                displayName = safeDisplayName
            )
        }
    }

    fun getShareablePdfUri(
        context: Context,
        localFile: File,
        publicUri: Uri? = null
    ): Uri? {
        if (publicUri != null) return publicUri
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", localFile)
        }.getOrNull()
    }

    fun openPdfExternally(
        context: Context,
        localFile: File,
        displayName: String,
        publicUri: Uri? = null
    ): Result<Unit> = runCatching {
        val targetUri = getShareablePdfUri(context, localFile, publicUri)
            ?: throw IllegalStateException("Could not create a readable link for $displayName.")
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(targetUri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Open $displayName").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun sharePdfFile(
        context: Context,
        localFile: File,
        displayName: String,
        publicUri: Uri? = null
    ): Result<Unit> = runCatching {
        val targetUri = getShareablePdfUri(context, localFile, publicUri)
            ?: throw IllegalStateException("Could not share $displayName.")
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, targetUri)
            putExtra(Intent.EXTRA_SUBJECT, displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share $displayName").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun openDownloadsApp(context: Context): Result<Unit> = runCatching {
        val intent = Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    suspend fun exportResultAnalysisPdf(
        context: Context,
        studentName: String,
        record: ResultAnalysisRecord,
        report: EvaluatedResultReport
    ): Result<ExportOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "${sanitizeFileToken(record.title)}_analysis_${System.currentTimeMillis() % 100000}.pdf"
            val outFile = File(createExportsDir(context), fileName)

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(234, 88, 12) }
            val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(22, 163, 74) }
            val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 13f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 10f
            }
            val whiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(255, 240, 230)
                textSize = 11f
            }
            val dividerPaint = Paint().apply {
                color = Color.rgb(226, 232, 240)
                strokeWidth = 1f
            }

            canvas.drawRoundRect(RectF(28f, 24f, 567f, 108f), 14f, 14f, headerPaint)
            canvas.drawText("Larkana Board Study — Smart Result Analysis", 44f, 56f, whiteTitle)
            canvas.drawText(
                "Student: ${studentName.ifBlank { "BISE Student" }}  •  Class ${record.classCode}  •  ${dateFormatted(record.createdAtMs)}",
                44f,
                78f,
                whiteSub
            )
            canvas.drawText(
                "Policy: ${report.scheme.title}  |  Source: ${ResultInputSource.fromName(record.inputSourceName).label}",
                44f,
                95f,
                whiteSub
            )

            var y = 136f
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }
            canvas.drawRoundRect(RectF(28f, y - 16f, 567f, y + 54f), 10f, 10f, cardPaint)
            canvas.drawText(
                "Overall Score: ${BiseGradingEngine.formatNumber(report.totalObtained)} / ${BiseGradingEngine.formatNumber(report.totalMaximum)} (${BiseGradingEngine.formatNumber(report.overallPercentage)}%)",
                42f,
                y + 6f,
                boldPaint
            )
            canvas.drawText(
                "Grade: ${report.overallGrade}  •  Status: ${if (report.overallPassed) "Pass" else "Needs Improvement"}",
                42f,
                y + 26f,
                if (report.overallPassed) greenPaint.apply { textSize = 12f; typeface = Typeface.DEFAULT_BOLD } else headerPaint.apply { textSize = 12f; typeface = Typeface.DEFAULT_BOLD }
            )
            canvas.drawText(report.overallRemarks.take(78), 42f, y + 43f, mutedPaint)

            y += 82f
            canvas.drawText("Subject-Wise Breakdown", 32f, y, boldPaint)
            y += 12f
            canvas.drawLine(32f, y, 563f, y, dividerPaint)
            y += 18f

            canvas.drawText("Subject", 36f, y, boldPaint)
            canvas.drawText("Marks", 285f, y, boldPaint)
            canvas.drawText("Percent", 390f, y, boldPaint)
            canvas.drawText("Grade", 475f, y, boldPaint)
            canvas.drawText("Status", 522f, y, boldPaint)
            y += 10f
            canvas.drawLine(32f, y, 563f, y, dividerPaint)
            y += 18f

            report.subjectDiagnostics.take(14).forEach { row ->
                canvas.drawText(row.subjectName.take(28), 36f, y, darkPaint)
                canvas.drawText(
                    "${BiseGradingEngine.formatNumber(row.obtainedMarks)} / ${BiseGradingEngine.formatNumber(row.totalMarks)}",
                    285f,
                    y,
                    darkPaint
                )
                canvas.drawText("${BiseGradingEngine.formatNumber(row.percentage)}%", 390f, y, darkPaint)
                canvas.drawText(row.grade, 478f, y, boldPaint)
                canvas.drawText(if (row.passed) "Pass" else "Low", 522f, y, darkPaint)
                y += 22f
            }

            y += 12f
            canvas.drawLine(32f, y, 563f, y, dividerPaint)
            y += 22f
            canvas.drawText("Study Recommendations", 32f, y, boldPaint)
            y += 18f
            wrapTextLines(report.summaryRecommendation, 86).forEach { line ->
                canvas.drawText(line, 36f, y, darkPaint)
                y += 16f
            }
            report.weakSubjects.take(4).forEach { weak ->
                wrapTextLines("• ${weak.subjectName}: ${weak.recommendation}", 86).forEach { line ->
                    if (y < 785f) {
                        canvas.drawText(line, 36f, y, mutedPaint)
                        y += 14f
                    }
                }
            }

            canvas.drawText(
                "Note: Personal study diagnostic report generated in Larkana Board Study (not an official BISE Larkana certificate).",
                32f,
                812f,
                mutedPaint
            )

            doc.finishPage(page)
            outFile.outputStream().use { doc.writeTo(it) }
            doc.close()

            val (shareUri, savedLocation) = saveToDownloadsOrAppFiles(context, outFile, fileName, "application/pdf")
            ExportOutcome(fileName, shareUri, savedLocation, "application/pdf")
        }
    }

    suspend fun exportCapturedResultPdf(
        context: Context,
        result: com.example.data.model.AiResultAnalysisOutput,
        classLevelTitle: String
    ): Result<ExportOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val rollToken = result.detectedRollNumber?.takeIf { it.isNotBlank() } ?: "result"
            val fileName = "bise_larkana_${sanitizeFileToken(rollToken)}_${System.currentTimeMillis() % 100000}.pdf"
            val outFile = File(createExportsDir(context), fileName)

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 64, 175) }
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(5, 150, 105) }
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            }
            val whiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(219, 234, 254)
                textSize = 10.5f
            }
            val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 12.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 11f
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 9.5f
            }

            // Header banner
            canvas.drawRoundRect(RectF(28f, 24f, 567f, 112f), 14f, 14f, headerPaint)
            canvas.drawText("BISE Larkana — Result Summary Sheet", 44f, 56f, whiteTitle)
            canvas.drawText(
                "Student: ${result.studentName.ifBlank { "Student" }}  •  $classLevelTitle  •  Captured ${dateFormatted(System.currentTimeMillis())}",
                44f,
                78f,
                whiteSub
            )
            val metaLine = buildList {
                result.detectedBoardName?.let { add(it) }
                result.detectedSession?.let { add(it) }
                result.detectedRollNumber?.let { add("Roll No: $it") }
            }.joinToString("  |  ").ifBlank { "Captured from results.biselrk.edu.pk" }
            canvas.drawText(metaLine, 44f, 96f, whiteSub)

            var y = 136f
            // Summary metrics box (ONLY fields actually present!)
            canvas.drawRoundRect(RectF(28f, y - 10f, 567f, y + 62f), 10f, 10f, cardPaint)
            canvas.drawRoundRect(RectF(28f, y - 10f, 567f, y + 62f), 10f, 10f, borderPaint)

            val marksText = when {
                result.detectedTotalObtained != null && result.verifiedMaxMarks != null ->
                    "Marks: ${BiseGradingEngine.formatNumber(result.detectedTotalObtained)} / ${BiseGradingEngine.formatNumber(result.verifiedMaxMarks)}"
                result.detectedTotalObtained != null ->
                    "Marks Obtained: ${BiseGradingEngine.formatNumber(result.detectedTotalObtained)} (Max marks not listed)"
                else -> "Total Marks: Not explicitly shown on extracted page"
            }
            canvas.drawText(marksText, 44f, y + 14f, boldPaint)

            val secondLine = buildList {
                result.verifiedPercentage?.let { add("Verified Percentage: $it%") }
                result.detectedGrade?.let { add("Grade: $it") }
                result.detectedStatus?.let { add("Status: $it") }
            }.joinToString("   •   ").ifBlank { "Percentage/Grade omitted (not explicitly listed on page)" }
            canvas.drawText(secondLine, 44f, y + 36f, if (result.detectedStatus.equals("Pass", true) || result.detectedStatus.equals("Passed", true)) accentPaint.apply { textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD } else bodyPaint)
            canvas.drawText("Only values actually present on the official portal page are included.", 44f, y + 53f, mutedPaint)

            y += 88f
            if (result.detectedSubjects.isNotEmpty()) {
                canvas.drawText("Extracted Subject Breakdown", 32f, y, boldPaint)
                y += 14f
                canvas.drawLine(32f, y, 563f, y, borderPaint)
                y += 16f
                canvas.drawText("Subject", 36f, y, boldPaint)
                canvas.drawText("Obtained", 295f, y, boldPaint)
                canvas.drawText("Max", 385f, y, boldPaint)
                canvas.drawText("Status/Grade", 460f, y, boldPaint)
                y += 8f
                canvas.drawLine(32f, y, 563f, y, borderPaint)
                y += 16f
                result.detectedSubjects.take(12).forEach { row ->
                    if (y < 690f) {
                        canvas.drawText(row.subjectName.take(30), 36f, y, bodyPaint)
                        canvas.drawText(row.obtainedMarks?.let { BiseGradingEngine.formatNumber(it) } ?: "—", 300f, y, bodyPaint)
                        canvas.drawText(row.maxMarks?.let { BiseGradingEngine.formatNumber(it) } ?: "—", 388f, y, bodyPaint)
                        canvas.drawText(row.statusOrGrade ?: "—", 465f, y, bodyPaint)
                        y += 19f
                    }
                }
                y += 10f
            }

            if (result.explanation.isNotBlank()) {
                canvas.drawText(if (result.usedAiSummary) "AI Result Summary & Insights" else "Verified Result Summary", 32f, y, boldPaint)
                y += 16f
                wrapTextLines(result.explanation, 86).take(6).forEach { line ->
                    if (y < 760f) {
                        canvas.drawText(line, 36f, y, bodyPaint)
                        y += 15f
                    }
                }
                y += 8f
            }

            if (result.strengths.isNotEmpty() && y < 740f) {
                canvas.drawText("Strengths:", 32f, y, boldPaint)
                y += 15f
                result.strengths.take(3).forEach { item ->
                    wrapTextLines("• $item", 86).take(2).forEach { line ->
                        if (y < 765f) { canvas.drawText(line, 36f, y, bodyPaint); y += 14f }
                    }
                }
                y += 6f
            }
            if (result.areasToImprove.isNotEmpty() && y < 750f) {
                canvas.drawText("Areas to Improve:", 32f, y, boldPaint)
                y += 15f
                result.areasToImprove.take(3).forEach { item ->
                    wrapTextLines("• $item", 86).take(2).forEach { line ->
                        if (y < 775f) { canvas.drawText(line, 36f, y, bodyPaint); y += 14f }
                    }
                }
                y += 6f
            }

            // Raw snippet footer when no subject table was available
            if (result.detectedSubjects.isEmpty() && y < 650f && result.extractedText.isNotBlank()) {
                canvas.drawText("Captured Portal Text Snippet", 32f, y, boldPaint)
                y += 14f
                result.extractedText.lines().map { it.trim() }.filter { it.isNotBlank() }.take(10).forEach { line ->
                    if (y < 775f) {
                        canvas.drawText(line.take(92), 36f, y, mutedPaint)
                        y += 12.5f
                    }
                }
            }

            canvas.drawLine(32f, 796f, 563f, 796f, borderPaint)
            canvas.drawText(
                "Generated by Larkana Board Study from visible official portal text. Not an official BISE Larkana certificate or gazette.",
                32f,
                812f,
                mutedPaint
            )

            doc.finishPage(page)
            outFile.outputStream().use { doc.writeTo(it) }
            doc.close()

            val (shareUri, savedLocation) = saveToDownloadsOrAppFiles(context, outFile, fileName, "application/pdf")
            ExportOutcome(fileName, shareUri, savedLocation, "application/pdf")
        }
    }

    suspend fun exportResultAnalysisPng(
        context: Context,
        studentName: String,
        record: ResultAnalysisRecord,
        report: EvaluatedResultReport
    ): Result<ExportOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "${sanitizeFileToken(record.title)}_summary_${System.currentTimeMillis() % 100000}.png"
            val outFile = File(createExportsDir(context), fileName)

            val width = 1080
            val height = (660 + (report.subjectDiagnostics.size * 58)).coerceIn(820, 1750)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.rgb(248, 250, 252))

            val orangePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(234, 88, 12) }
            val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(22, 163, 74) }
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(226, 232, 240)
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 36f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(255, 237, 213)
                textSize = 23f
            }
            val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 28f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 24f
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 20f
            }

            canvas.drawRoundRect(RectF(40f, 36f, width - 40f, 210f), 28f, 28f, orangePaint)
            canvas.drawText("Larkana Board Study • Result Summary", 76f, 100f, titlePaint)
            canvas.drawText(
                "${studentName.ifBlank { "BISE Student" }}  •  Class ${record.classCode}  •  ${report.scheme.title}",
                76f,
                142f,
                subPaint
            )
            canvas.drawText("Generated ${shortDateFormatted(record.createdAtMs)}", 76f, 178f, subPaint)

            canvas.drawRoundRect(RectF(40f, 236f, width - 40f, 390f), 24f, 24f, cardPaint)
            canvas.drawRoundRect(RectF(40f, 236f, width - 40f, 390f), 24f, 24f, borderPaint)
            canvas.drawText(
                "Total: ${BiseGradingEngine.formatNumber(report.totalObtained)} / ${BiseGradingEngine.formatNumber(report.totalMaximum)} (${BiseGradingEngine.formatNumber(report.overallPercentage)}%)",
                76f,
                296f,
                headingPaint
            )
            canvas.drawText(
                "Grade: ${report.overallGrade}   •   ${if (report.overallPassed) "Pass Standard Met" else "Needs Improvement"}",
                76f,
                342f,
                Paint(headingPaint).apply { color = if (report.overallPassed) Color.rgb(22, 163, 74) else Color.rgb(234, 88, 12) }
            )

            var y = 450f
            canvas.drawText("Subject Breakdown", 52f, y, headingPaint)
            y += 28f
            report.subjectDiagnostics.forEach { row ->
                canvas.drawRoundRect(RectF(40f, y, width - 40f, y + 48f), 14f, 14f, cardPaint)
                canvas.drawText(row.subjectName.take(26), 64f, y + 32f, bodyPaint)
                canvas.drawText(
                    "${BiseGradingEngine.formatNumber(row.obtainedMarks)}/${BiseGradingEngine.formatNumber(row.totalMarks)} (${BiseGradingEngine.formatNumber(row.percentage)}%)",
                    560f,
                    y + 32f,
                    bodyPaint
                )
                canvas.drawText(
                    row.grade,
                    930f,
                    y + 32f,
                    Paint(bodyPaint).apply {
                        typeface = Typeface.DEFAULT_BOLD
                        color = if (row.passed) Color.rgb(22, 163, 74) else Color.rgb(220, 38, 38)
                    }
                )
                y += 58f
            }

            y += 28f
            wrapTextLines(report.summaryRecommendation, 68).take(3).forEach { line ->
                canvas.drawText(line, 48f, y, mutedPaint)
                y += 26f
            }
            canvas.drawText(
                "Independent student study report • Not an official BISE Larkana certificate",
                48f,
                (height - 32).toFloat(),
                mutedPaint
            )

            outFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()

            val (shareUri, savedLocation) = saveToDownloadsOrAppFiles(context, outFile, fileName, "image/png")
            ExportOutcome(fileName, shareUri, savedLocation, "image/png")
        }
    }

    suspend fun exportCertificatePdf(
        context: Context,
        certificate: CertificateRecord
    ): Result<ExportOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "${sanitizeFileToken(certificate.courseTitle)}_certificate.pdf"
            val outFile = File(createExportsDir(context), fileName)

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(842, 595, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            canvas.drawColor(Color.rgb(255, 251, 235))
            val goldStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(217, 119, 6)
                style = Paint.Style.STROKE
                strokeWidth = 6f
            }
            val greenStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(22, 163, 74)
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            canvas.drawRect(24f, 24f, 818f, 571f, goldStroke)
            canvas.drawRect(36f, 36f, 806f, 559f, greenStroke)

            val centerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(234, 88, 12)
                textSize = 26f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val subHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(22, 163, 74)
                textSize = 14f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val studentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 32f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val bodyCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(51, 65, 85)
                textSize = 15f
                textAlign = Paint.Align.CENTER
            }
            val disclaimerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 10.5f
                textAlign = Paint.Align.CENTER
            }

            canvas.drawText("MARFANI TECHNOLOGIES • LARKANA BOARD STUDY", 421f, 92f, subHeader)
            canvas.drawText("Certificate of Independent Study Completion", 421f, 134f, centerTitle)
            canvas.drawText("This is awarded to", 421f, 192f, bodyCenter)
            canvas.drawText(certificate.studentName.ifBlank { "BISE Student" }, 421f, 242f, studentPaint)
            canvas.drawLine(210f, 256f, 632f, 256f, greenStroke)
            canvas.drawText(
                "for successfully completing the self-paced STBB study track:",
                421f,
                298f,
                bodyCenter
            )
            canvas.drawText(
                certificate.courseTitle,
                421f,
                334f,
                Paint(centerTitle).apply { textSize = 21f; color = Color.rgb(15, 23, 42) }
            )
            canvas.drawText(
                "${certificate.classTitle} • ${certificate.academicGroupTitle} • Completion: ${certificate.completionPercent}%",
                421f,
                372f,
                bodyCenter
            )
            canvas.drawText(
                "Issued on ${shortDateFormatted(certificate.issuedAtMs)}  •  ID: ${certificate.verificationCode}",
                421f,
                444f,
                subHeader
            )
            canvas.drawText(
                "Independent Study Certificate: Issued by Marfani Technologies (Larkana Board Study) to recognize app progress.",
                421f,
                516f,
                disclaimerPaint
            )
            canvas.drawText(
                "Not an official academic certificate or transcript issued by BISE Larkana, STBB, or Google.",
                421f,
                532f,
                disclaimerPaint
            )

            doc.finishPage(page)
            outFile.outputStream().use { doc.writeTo(it) }
            doc.close()

            val (shareUri, savedLocation) = saveToDownloadsOrAppFiles(context, outFile, fileName, "application/pdf")
            ExportOutcome(fileName, shareUri, savedLocation, "application/pdf")
        }
    }

    suspend fun exportCertificatePng(
        context: Context,
        certificate: CertificateRecord
    ): Result<ExportOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "${sanitizeFileToken(certificate.courseTitle)}_certificate.png"
            val outFile = File(createExportsDir(context), fileName)

            val width = 1400
            val height = 980
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.rgb(255, 251, 235))

            val goldStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(217, 119, 6)
                style = Paint.Style.STROKE
                strokeWidth = 12f
            }
            val greenStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(22, 163, 74)
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
            canvas.drawRect(36f, 36f, width - 36f, height - 36f, goldStroke)
            canvas.drawRect(58f, 58f, width - 58f, height - 58f, greenStroke)

            val centerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(234, 88, 12)
                textSize = 46f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val subHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(22, 163, 74)
                textSize = 26f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val studentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 56f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val bodyCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(51, 65, 85)
                textSize = 28f
                textAlign = Paint.Align.CENTER
            }
            val disclaimerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 20f
                textAlign = Paint.Align.CENTER
            }

            canvas.drawText("MARFANI TECHNOLOGIES • LARKANA BOARD STUDY", width / 2f, 150f, subHeader)
            canvas.drawText("Certificate of Independent Study Completion", width / 2f, 224f, centerTitle)
            canvas.drawText("Awarded to", width / 2f, 315f, bodyCenter)
            canvas.drawText(certificate.studentName.ifBlank { "BISE Student" }, width / 2f, 398f, studentPaint)
            canvas.drawLine(320f, 425f, width - 320f, 425f, greenStroke)
            canvas.drawText("for completing the self-paced curriculum track", width / 2f, 494f, bodyCenter)
            canvas.drawText(
                certificate.courseTitle,
                width / 2f,
                556f,
                Paint(centerTitle).apply { textSize = 38f; color = Color.rgb(15, 23, 42) }
            )
            canvas.drawText(
                "${certificate.classTitle}  •  ${certificate.academicGroupTitle}  •  ${certificate.completionPercent}% Completed",
                width / 2f,
                620f,
                bodyCenter
            )
            canvas.drawText(
                "Issued ${shortDateFormatted(certificate.issuedAtMs)}  •  Code: ${certificate.verificationCode}",
                width / 2f,
                730f,
                subHeader
            )
            canvas.drawText(
                "Independent Study Certificate issued by Marfani Technologies — Not an official BISE Larkana or Google certificate.",
                width / 2f,
                878f,
                disclaimerPaint
            )

            outFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()

            val (shareUri, savedLocation) = saveToDownloadsOrAppFiles(context, outFile, fileName, "image/png")
            ExportOutcome(fileName, shareUri, savedLocation, "image/png")
        }
    }

    suspend fun copyUserPdfToLocal(
        context: Context,
        sourceUri: Uri,
        targetNameHint: String
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val resolvedName = resolveDisplayName(context, sourceUri)
                ?: "${sanitizeFileToken(targetNameHint)}.pdf"
            val pdfDir = File(context.filesDir, "pdfs").apply { mkdirs() }
            val safeFile = File(pdfDir, "${sanitizeFileToken(targetNameHint)}_${System.currentTimeMillis()}.pdf")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                safeFile.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Could not open selected PDF file.")
            check(safeFile.length() > 0L) { "Selected PDF file is empty." }
            safeFile.absolutePath to resolvedName
        }
    }

    fun resolveDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: uri.lastPathSegment
    }.getOrNull()

    suspend fun getPdfPageCount(pdfFile: File): Int = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        }.getOrDefault(0)
    }

    suspend fun renderPdfPageBitmap(
        pdfFile: File,
        pageIndex: Int,
        maxWidthPx: Int = 1080
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val safeIdx = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                    renderer.openPage(safeIdx).use { page ->
                        val scale = maxWidthPx.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val w = (page.width * scale).toInt().coerceAtLeast(200)
                        val h = (page.height * scale).toInt().coerceAtLeast(200)
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }
    }

    private fun wrapTextLines(text: String, maxCharsPerLine: Int): List<String> {
        if (text.length <= maxCharsPerLine) return listOf(text)
        val words = text.split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            if (current.isEmpty()) {
                current.append(word)
            } else if (current.length + 1 + word.length <= maxCharsPerLine) {
                current.append(' ').append(word)
            } else {
                lines.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }
}

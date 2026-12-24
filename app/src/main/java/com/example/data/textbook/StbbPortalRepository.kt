package com.example.data.textbook

import android.content.Context
import android.net.Uri
import com.example.data.curriculum.StbbOfficialCatalog
import com.example.data.export.DocumentExportHelper
import com.example.data.model.ClassLevel
import com.example.data.model.TextbookMedium
import com.example.data.model.TextbookResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class StbbDownloadResult(
    val absolutePath: String,
    val bytesWritten: Long,
    val publicDownloadsUri: Uri? = null,
    val savedLocationLabel: String = "App Offline Storage",
    val savedToPublicDownloads: Boolean = false
)

data class StbbLiveSyncResult(
    val books: List<TextbookResource>,
    val syncedFromLivePortal: Boolean,
    val statusMessage: String
)

/**
 * Respectful HTTP client for the official Sindh Textbook Board eBooks portal
 * (https://ebooks.stbb.edu.pk/).
 *
 * Uses per-session cookies (`PHPSESSID`) and fetches fresh expiring `pdf_proxy.php`
 * links from the book's official `book.php?id=<ID>` page immediately before downloading.
 * Never bypasses server restrictions or fabricates download URLs.
 */
object StbbPortalRepository {

    const val OFFICIAL_ORIGIN = "https://ebooks.stbb.edu.pk"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 45_000
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"

    private val BOOK_CARD_REGEX = Regex(
        """<a[^>]+href=["'](https://ebooks\.stbb\.edu\.pk/book\.php\?id=(\d+))["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )
    private val IMG_SRC_REGEX = Regex(
        """<img[^>]+src=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val PDF_PROXY_DOWNLOAD_REGEX = Regex(
        """https://ebooks\.stbb\.edu\.pk/pdf_proxy\.php\?[^"'<>\s]+download=1""",
        RegexOption.IGNORE_CASE
    )
    private val PDF_PROXY_INLINE_REGEX = Regex(
        """https://ebooks\.stbb\.edu\.pk/pdf_proxy\.php\?[^"'<>\s]+""",
        RegexOption.IGNORE_CASE
    )
    private val TAG_SPLIT_REGEX = Regex("""</?(?:div|span|h\d|p)[^>]*>""", RegexOption.IGNORE_CASE)
    private val ANY_TAG_REGEX = Regex("""<[^>]+>""")

    /**
     * Parses a fresh `pdf_proxy.php` URL strictly on the official STBB host from a book page HTML.
     * Prefers the `&download=1` variant.
     */
    fun extractFreshPdfProxyUrl(bookPageHtml: String): String? {
        val raw = PDF_PROXY_DOWNLOAD_REGEX.find(bookPageHtml)?.value
            ?: PDF_PROXY_INLINE_REGEX.find(bookPageHtml)?.value?.let {
                if (it.contains("download=")) it else "$it&download=1"
            }
            ?: return null
        val decoded = raw.replace("&amp;", "&").trim()
        return decoded.takeIf { it.startsWith("$OFFICIAL_ORIGIN/pdf_proxy.php?") }
    }

    /**
     * Parses book entries from an official `class.php?id=<CID>&page=<N>` HTML page,
     * de-duplicating strictly by `stbbBookId`.
     */
    fun parseClassPageHtml(
        html: String,
        classLevel: ClassLevel
    ): List<TextbookResource> {
        val fallbackById = StbbOfficialCatalog.allVerifiedBooks.associateBy { it.stbbBookId }
        val seen = mutableSetOf<Int>()
        val results = mutableListOf<TextbookResource>()

        for (match in BOOK_CARD_REGEX.findAll(html)) {
            val pageUrl = match.groupValues[1]
            val bookId = match.groupValues[2].toIntOrNull() ?: continue
            if (!seen.add(bookId)) continue

            val inner = match.groupValues[3]
            val existing = fallbackById[bookId]
            val parts = TAG_SPLIT_REGEX.split(inner)
                .map { segment ->
                    ANY_TAG_REGEX.replace(segment, "")
                        .replace("&amp;", "&")
                        .replace("&#039;", "'")
                        .replace("&quot;", "\"")
                        .replace(Regex("""\s+"""), " ")
                        .trim()
                }
                .filter { it.isNotBlank() && it != "📖" }

            val rawMedium = parts.getOrNull(0).orEmpty()
            val rawTitle = parts.getOrNull(1).orEmpty().ifBlank { existing?.title ?: "STBB Textbook #$bookId" }
            val medium = inferMedium(rawMedium, rawTitle, existing?.medium)
            val coverUrl = IMG_SRC_REGEX.find(inner)?.groupValues?.getOrNull(1)
                ?.takeIf { it.startsWith(OFFICIAL_ORIGIN) }
                ?: existing?.coverUrl

            val canonicalSubject = existing?.subjectName?.ifBlank { inferSubjectName(rawTitle) }
                ?: inferSubjectName(rawTitle)

            if (existing != null) {
                results.add(
                    existing.copy(
                        title = rawTitle,
                        medium = medium,
                        officialPortalUrl = pageUrl,
                        coverUrl = coverUrl,
                        subjectName = canonicalSubject
                    )
                )
            } else {
                val codePrefix = canonicalSubject.uppercase(Locale.US).filter { it.isLetter() }.take(3).ifBlank { "STB" }
                results.add(
                    TextbookResource(
                        id = "stbb_$bookId",
                        subjectId = "${codePrefix.lowercase(Locale.US)}_${classLevel.code}",
                        title = rawTitle,
                        textbookCode = "STBB-$codePrefix-${classLevel.code}-${medium.name.take(2)}-$bookId",
                        classLevel = classLevel,
                        applicableGroups = com.example.data.model.AcademicGroup.entries.toSet(),
                        medium = medium,
                        chaptersCount = 0,
                        officialPortalUrl = pageUrl,
                        sourceAttribution = "Official STBB eBooks Portal (ID #$bookId)",
                        stbbBookId = bookId,
                        subjectName = canonicalSubject,
                        coverUrl = coverUrl,
                        isPdfAvailable = true
                    )
                )
            }
        }
        return results
    }

    internal fun inferMedium(
        rawMedium: String,
        title: String,
        existingMedium: TextbookMedium? = null
    ): TextbookMedium {
        val m = rawMedium.lowercase(Locale.US)
        if ("urdu" in m) return TextbookMedium.URDU
        if ("sindhi" in m) return TextbookMedium.SINDHI
        if ("english" in m) return TextbookMedium.ENGLISH

        val t = title.lowercase(Locale.US)
        val hasSindhiSpecificChars = title.any { ch ->
            ch in "ٻڀٺٿٽڄڃڇڌڊڍڙڪڳڱڻ"
        }
        if (hasSindhiSpecificChars) return TextbookMedium.SINDHI

        return when {
            "riazi urdu" in t || "mutala" in t || "asan urdu" in t ||
                "urdu lazmi" in t || "gulzar-e-urdu" in t ||
                "asaan sindhi" in t || "asan sindhi" in t -> TextbookMedium.URDU
            "sindhi lazmi" in t || "mazhabi taleemat" in t || "salees urdu" in t -> TextbookMedium.SINDHI
            existingMedium != null -> existingMedium
            title.any { it in '\u0600'..'\u06FF' } -> TextbookMedium.URDU
            else -> TextbookMedium.ENGLISH
        }
    }

    internal fun inferSubjectName(title: String): String {
        val lower = title.lowercase(Locale.US)
        return when {
            "biology" in lower -> "Biology"
            "chemistry" in lower -> "Chemistry"
            "physics" in lower -> "Physics"
            "computer" in lower -> "Computer Science"
            "math" in lower || "riazi" in lower -> "Mathematics"
            "pakistan" in lower || "pak studies" in lower || "mutala" in lower -> "Pakistan Studies"
            "islamiyat" in lower || "islamiat" in lower -> "Islamiyat"
            "religious" in lower || "mazhabi" in lower -> "Religious Studies"
            "sindhi" in lower -> "Sindhi"
            "urdu" in lower -> "Urdu"
            "english" in lower -> "English"
            else -> title.replace(Regex("""\b(IX|X|XI|XII|-)\b"""), "").trim().ifBlank { "General" }
        }
    }

    suspend fun fetchLiveClassBooks(classLevel: ClassLevel): StbbLiveSyncResult =
        withContext(Dispatchers.IO) {
            val classId = StbbOfficialCatalog.stbbClassIdMap[classLevel]
                ?: return@withContext StbbLiveSyncResult(
                    books = StbbOfficialCatalog.allVerifiedBooks.filter { it.classLevel == classLevel },
                    syncedFromLivePortal = false,
                    statusMessage = "Using verified offline catalog snapshot."
                )

            val collected = linkedMapOf<Int, TextbookResource>()
            val errors = mutableListOf<String>()

            // Respect pagination (Class IX spans 2 pages on STBB). Stop once no new books appear.
            for (page in 1..3) {
                val url = "$OFFICIAL_ORIGIN/class.php?id=$classId&page=$page"
                try {
                    val html = fetchHtmlSimple(url)
                    val parsed = parseClassPageHtml(html, classLevel)
                    val added = parsed.count { book ->
                        val bid = book.stbbBookId
                        if (bid != null && bid !in collected) {
                            collected[bid] = book
                            true
                        } else {
                            false
                        }
                    }
                    if (added == 0 || !html.contains("page=${page + 1}")) {
                        break
                    }
                } catch (e: Exception) {
                    if (page == 1) errors.add(e.message ?: "Unable to reach STBB portal.")
                    break
                }
            }

            if (collected.isNotEmpty()) {
                StbbLiveSyncResult(
                    books = collected.values.toList(),
                    syncedFromLivePortal = true,
                    statusMessage = "Synced ${collected.size} live books from STBB for ${classLevel.title}."
                )
            } else {
                StbbLiveSyncResult(
                    books = StbbOfficialCatalog.allVerifiedBooks.filter { it.classLevel == classLevel },
                    syncedFromLivePortal = false,
                    statusMessage = "STBB live portal unavailable (${errors.firstOrNull() ?: "offline"}). Showing verified catalog."
                )
            }
        }

    /**
     * Downloads the official STBB textbook PDF atomically into app-private storage, keeping the
     * portal's own `PHPSESSID` session cookie strictly for that single download request.
     * Verifies HTTP 200 and `%PDF-` magic header before committing the file.
     */
    suspend fun downloadBookPdf(
        context: Context,
        book: TextbookResource,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _, _ -> }
    ): Result<StbbDownloadResult> = withContext(Dispatchers.IO) {
        val bookPageUrl = book.officialPortalUrl
        if (!bookPageUrl.startsWith("$OFFICIAL_ORIGIN/book.php?id=")) {
            return@withContext Result.failure(
                IllegalArgumentException("No verified STBB book page URL for ${book.title}.")
            )
        }

        runCatching {
            // Forward per-connection Set-Cookie headers manually so global CookieHandler is never mutated.
            val pageConn = (URL(bookPageUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
            }

            val bookHtml: String
            val sessionCookies: String
            try {
                val status = pageConn.responseCode
                if (status != HttpURLConnection.HTTP_OK) {
                    throw IllegalStateException("STBB portal returned HTTP $status for ${book.title}.")
                }
                val setCookieHeaders = pageConn.headerFields["Set-Cookie"].orEmpty()
                sessionCookies = setCookieHeaders
                    .map { it.substringBefore(";").trim() }
                    .filter { it.isNotBlank() }
                    .joinToString("; ")
                bookHtml = pageConn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                pageConn.disconnect()
            }

            val signedPdfUrl = extractFreshPdfProxyUrl(bookHtml)
                ?: throw IllegalStateException("STBB did not provide a downloadable PDF link on this book's page.")

            val pdfConn = (URL(signedPdfUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Referer", bookPageUrl)
                setRequestProperty("Accept", "application/pdf,*/*")
                if (sessionCookies.isNotBlank()) {
                    setRequestProperty("Cookie", sessionCookies)
                }
            }

            try {
                val status = pdfConn.responseCode
                if (status != HttpURLConnection.HTTP_OK) {
                    throw IllegalStateException("STBB PDF download denied or unavailable (HTTP $status). Try opening the official page.")
                }
                val contentType = pdfConn.contentType.orEmpty().lowercase(Locale.US)
                val totalBytes = pdfConn.contentLengthLong
                if (contentType.isNotBlank() && !contentType.contains("pdf") && !contentType.contains("octet-stream")) {
                    throw IllegalStateException("STBB returned $contentType instead of a PDF file. Please open the official page.")
                }

                val dir = File(context.filesDir, "stbb_textbooks").apply { mkdirs() }
                val safeId = book.stbbBookId?.toString() ?: book.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val partFile = File(dir, "stbb_$safeId.pdf.part")
                val finalFile = File(dir, "stbb_$safeId.pdf")
                if (partFile.exists()) partFile.delete()

                var downloaded = 0L
                val magicBuffer = ByteArray(5)
                var magicRead = 0

                pdfConn.inputStream.use { input ->
                    partFile.outputStream().use { output ->
                        val buffer = ByteArray(32 * 1024)
                        var lastEmitMs = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            if (magicRead < 5) {
                                val take = minOf(5 - magicRead, read)
                                System.arraycopy(buffer, 0, magicBuffer, magicRead, take)
                                magicRead += take
                                if (magicRead == 5) {
                                    val header = String(magicBuffer, Charsets.US_ASCII)
                                    if (!header.startsWith("%PDF-")) {
                                        throw IllegalStateException("Downloaded file is not a valid PDF document.")
                                    }
                                }
                            }
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs > 180L) {
                                lastEmitMs = now
                                val pct = if (totalBytes > 0L) {
                                    (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                onProgress(pct, downloaded, totalBytes)
                            }
                        }
                    }
                }

                if (downloaded < 512L) {
                    partFile.delete()
                    throw IllegalStateException("Downloaded file was incomplete or empty.")
                }
                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }
                val displayName = DocumentExportHelper.buildTextbookPdfFileName(
                    title = book.title,
                    classLabel = book.classLevel.title,
                    mediumLabel = book.medium.label,
                    stbbBookId = book.stbbBookId
                )
                val publicSave = DocumentExportHelper.savePdfToPublicDownloads(
                    context = context,
                    sourceFile = finalFile,
                    displayName = displayName
                ).getOrNull()

                onProgress(1f, downloaded, if (totalBytes > 0L) totalBytes else downloaded)
                StbbDownloadResult(
                    absolutePath = finalFile.absolutePath,
                    bytesWritten = downloaded,
                    publicDownloadsUri = publicSave?.uri,
                    savedLocationLabel = publicSave?.savedLocationLabel ?: "App Offline Storage",
                    savedToPublicDownloads = publicSave?.isPublicDownloads == true
                )
            } finally {
                pdfConn.disconnect()
            }
        }
    }

    private fun fetchHtmlSimple(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = 20_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "text/html,application/xhtml+xml")
        }
        return try {
            val status = conn.responseCode
            if (status != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("HTTP $status")
            }
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

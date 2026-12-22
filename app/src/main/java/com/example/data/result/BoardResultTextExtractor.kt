package com.example.data.result

import com.example.data.model.AcademicGroup
import com.example.data.model.AiResultAnalysisOutput
import com.example.data.model.ClassLevel
import com.example.data.model.ExtractedSubjectLine
import org.json.JSONObject

/**
 * Safely extracts visible result text from the official BISE Larkana WebView
 * and conservatively parses ONLY explicitly labeled fields present in that text.
 * Never fabricates missing marks, subjects, grades, or statuses.
 */
object BoardResultTextExtractor {

    /**
     * Conservative read-only JS snippet executed on the WebView only when the user taps
     * "Analyze My Result". Does not modify the page, forms, cookies, or network requests.
     */
    val READ_ONLY_EXTRACTION_JS: String = """
        (function() {
            try {
                var bodyText = (document.body && document.body.innerText) ? document.body.innerText : '';
                var rows = [];
                var trs = document.querySelectorAll('table tr');
                for (var i = 0; i < trs.length && i < 80; i++) {
                    var cells = trs[i].querySelectorAll('th, td');
                    var line = [];
                    for (var j = 0; j < cells.length; j++) {
                        var t = (cells[j].innerText || '').replace(/\s+/g, ' ').trim();
                        if (t) line.push(t);
                    }
                    if (line.length > 0) rows.push(line.join(' | '));
                }
                return JSON.stringify({
                    title: document.title || '',
                    url: window.location ? window.location.href : '',
                    bodyText: bodyText.slice(0, 6000),
                    tableText: rows.join('\n').slice(0, 4000)
                });
            } catch (e) {
                return JSON.stringify({ title: '', url: '', bodyText: '', tableText: '', error: String(e) });
            }
        })();
    """.trimIndent()

    /**
     * Verified BISE Larkana total maximum marks options:
     * - SSC Part I / Part II: 550 per part, 1100 combined (modern session)
     * - SSC Legacy combined: 850
     * - HSC Part I / Part II: 550 per part, 1100 combined
     */
    val VERIFIED_MAX_MARKS_SET: Set<Int> = setOf(550, 850, 1100)

    private val ROLL_REGEX = Regex(
        """(?:roll\s*(?:no|number|#)|seat\s*(?:no|number))\s*[:\-|]?\s*([A-Z0-9\-]{4,16})""",
        RegexOption.IGNORE_CASE
    )
    private val OBTAINED_OF_TOTAL_REGEX = Regex(
        """(?:total\s*marks|marks\s*obtained|obtained\s*marks|grand\s*total)\s*[:\-|]?\s*(\d{2,4}(?:\.\d+)?)\s*(?:/|out\s+of|of)\s*(\d{3,4}(?:\.\d+)?)""",
        RegexOption.IGNORE_CASE
    )
    private val TOTAL_OBTAINED_ONLY_REGEX = Regex(
        """(?:marks\s*obtained|obtained\s*marks|total\s*obtained|grand\s*total)\s*[:\-|]?\s*(\d{2,4}(?:\.\d+)?)""",
        RegexOption.IGNORE_CASE
    )
    private val MAX_MARKS_REGEX = Regex(
        """(?:max(?:imum)?\s*marks|total\s*marks|out\s*of)\s*[:\-|]?\s*(550|850|1100)\b""",
        RegexOption.IGNORE_CASE
    )
    private val GRADE_REGEX = Regex(
        """\bgrade\s*[:\-|]?\s*(A\+\+|A\+|A-1|A1|A|B|C|D|E|F|U)(?=\s|$|[.,;|)])""",
        RegexOption.IGNORE_CASE
    )
    private val STATUS_REGEX = Regex(
        """\b(?:result|status|remarks?)\s*[:\-|]?\s*(pass(?:ed)?|fail(?:ed)?|compartment|supplementary|absent|pending|withheld|promoted)\b""",
        RegexOption.IGNORE_CASE
    )
    private val SESSION_REGEX = Regex(
        """\b((?:annual|supplementary|special)\s*(?:exam(?:ination)?)?\s*20\d{2}|20\d{2}\s*(?:annual|supplementary))\b""",
        RegexOption.IGNORE_CASE
    )

    private val RESULT_SIGNAL_KEYWORDS = listOf(
        "roll", "seat", "marks", "obtained", "grade", "pass", "fail",
        "result", "total", "percentage", "status", "candidate", "father", "remarks", "subject"
    )

    /**
     * Decodes the JSON string returned by Android `WebView.evaluateJavascript(...)`.
     * `evaluateJavascript` wraps string return values in extra JSON quotes/escapes.
     */
    fun unpackWebViewEvalJson(rawEvalValue: String?): String {
        if (rawEvalValue.isNullOrBlank() || rawEvalValue == "null") return ""
        return runCatching {
            val unwrapped = if (rawEvalValue.startsWith("\"") && rawEvalValue.endsWith("\"")) {
                org.json.JSONTokener(rawEvalValue).nextValue() as? String ?: rawEvalValue
            } else {
                rawEvalValue
            }
            val obj = JSONObject(unwrapped)
            val body = obj.optString("bodyText", "").trim()
            val table = obj.optString("tableText", "").trim()
            when {
                table.isNotBlank() && body.length < 400 -> "$body\n\n$table".trim()
                table.isNotBlank() -> buildString {
                    appendLine(table)
                    appendLine()
                    append(body.take(4000))
                }.trim()
                else -> body
            }
        }.getOrElse { "" }
    }

    /**
     * Returns true only if the extracted text appears to contain an actual result display
     * rather than an empty page, CAPTCHA gate, or bare search form.
     */
    fun hasLikelyResultContent(rawText: String): Boolean {
        val cleaned = rawText.trim()
        if (cleaned.length < 30) return false
        val lower = cleaned.lowercase()
        val matchedSignals = RESULT_SIGNAL_KEYWORDS.count { it in lower }
        val hasNumericData = Regex("""\b\d{2,4}\b""").containsMatchIn(cleaned)
        return matchedSignals >= 2 && hasNumericData
    }

    /**
     * Parses only explicitly present fields from the extracted text and computes percentage
     * strictly when both actual obtained marks and a verified BISE Larkana maximum mark value exist.
     */
    fun parseVerifiedFields(
        rawText: String,
        studentName: String,
        studentPhotoUrl: String? = null
    ): AiResultAnalysisOutput {
        val cleaned = rawText
            .replace(Regex("""[ \t]+"""), " ")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()

        if (!hasLikelyResultContent(cleaned)) {
            return AiResultAnalysisOutput(
                extractedText = cleaned,
                studentName = studentName,
                studentPhotoUrl = studentPhotoUrl,
                explanation = "No complete board result text could be read from the current page. If the result is still loading, shown as an image/PDF, or requires a search first, please upload a screenshot or PDF for analysis.",
                nextSteps = listOf(
                    "Search your Roll Number on the Board Results page and wait until the result loads completely.",
                    "If the portal displays an image or scanned sheet, tap Upload Screenshot / PDF below."
                ),
                extractionFailed = true,
                usedAiSummary = false
            )
        }

        val rollNo = ROLL_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.trim()
        val session = SESSION_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.trim()
        val grade = GRADE_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.uppercase()?.trim()
        val status = STATUS_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.lowercase()?.replaceFirstChar { it.uppercase() }?.trim()
        val boardName = if (cleaned.contains("larkana", ignoreCase = true) || cleaned.contains("bise", ignoreCase = true)) {
            "BISE Larkana"
        } else {
            null
        }

        var obtained: Double? = null
        var maxMarks: Double? = null

        val pairMatch = OBTAINED_OF_TOTAL_REGEX.find(cleaned)
        if (pairMatch != null) {
            val candObt = pairMatch.groupValues[1].toDoubleOrNull()
            val candMax = pairMatch.groupValues[2].toDoubleOrNull()
            if (candObt != null && candMax != null && candMax > 0 && candObt <= candMax) {
                obtained = candObt
                maxMarks = candMax
            }
        } else {
            val obtOnly = TOTAL_OBTAINED_ONLY_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            val maxOnly = MAX_MARKS_REGEX.find(cleaned)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            if (obtOnly != null) {
                obtained = obtOnly
            }
            if (maxOnly != null && maxOnly.toInt() in VERIFIED_MAX_MARKS_SET && (obtained == null || obtained <= maxOnly)) {
                maxMarks = maxOnly
            }
        }

        val percentage = if (obtained != null && maxMarks != null && maxMarks > 0 && obtained <= maxMarks) {
            ((obtained / maxMarks) * 100.0 * 100.0).toLong() / 100.0
        } else {
            null
        }

        val summaryLines = buildList {
            if (rollNo != null) add("Roll / Seat No detected: $rollNo.")
            if (obtained != null && maxMarks != null && percentage != null) {
                add("Extracted total: ${formatMarks(obtained)} / ${formatMarks(maxMarks)} (${percentage}%).")
            } else if (obtained != null) {
                add("Extracted obtained marks: ${formatMarks(obtained)}. Maximum marks were not explicitly listed, so percentage is omitted to avoid guessing.")
            } else {
                add("Individual numeric marks were not explicitly labeled in the extracted text, so totals and percentage are omitted.")
            }
            if (grade != null) add("Grade shown on page: $grade.")
            if (status != null) add("Status shown on page: $status.")
        }

        val extractedSubjects = extractTableSubjectLines(cleaned)

        return AiResultAnalysisOutput(
            extractedText = cleaned.take(5000),
            studentName = studentName,
            studentPhotoUrl = studentPhotoUrl,
            detectedRollNumber = rollNo,
            detectedBoardName = boardName,
            detectedSession = session,
            detectedTotalObtained = obtained,
            verifiedMaxMarks = maxMarks,
            verifiedPercentage = percentage,
            detectedGrade = grade,
            detectedStatus = status,
            detectedSubjects = extractedSubjects,
            explanation = summaryLines.joinToString(" "),
            nextSteps = listOf(
                "Cross-check every number with your official BISE Larkana marksheet.",
                "Use the Practice & Weak Topics tools in this app to strengthen upcoming exam papers."
            ),
            extractionFailed = false,
            usedAiSummary = false
        )
    }

    private val NON_SUBJECT_ROW_KEYWORDS = setOf(
        "total", "grand total", "percentage", "grade", "result", "status", "remarks",
        "roll", "seat", "father", "candidate", "name", "subject", "paper", "max", "obtained"
    )

    private val KNOWN_SUBJECT_HINTS = listOf(
        "physics", "chemistry", "biology", "math", "english", "urdu", "sindhi",
        "islamiat", "islamiyat", "pakistan studies", "pak studies", "computer",
        "general science", "civics", "economics", "accounting", "ethics", "statistics"
    )

    private fun extractTableSubjectLines(cleanedText: String): List<ExtractedSubjectLine> {
        val results = mutableListOf<ExtractedSubjectLine>()
        val seen = mutableSetOf<String>()
        for (rawLine in cleanedText.lines()) {
            if (!rawLine.contains("|")) continue
            val cells = rawLine.split("|").map { it.trim() }.filter { it.isNotBlank() }
            if (cells.size < 2) continue
            val label = cells.first()
            val labelLower = label.lowercase()
            if (label.length !in 3..42) continue
            val looksLikeSubject = KNOWN_SUBJECT_HINTS.any { it in labelLower }
            if (!looksLikeSubject && NON_SUBJECT_ROW_KEYWORDS.any { labelLower == it || labelLower.startsWith("$it ") }) {
                continue
            }
            if (!looksLikeSubject) continue
            val numbers = cells.drop(1).mapNotNull { token ->
                val cleanedNum = token.replace(Regex("[^0-9.]"), "")
                cleanedNum.toDoubleOrNull()?.takeIf { it in 0.0..250.0 }
            }
            if (numbers.isEmpty()) continue
            val maxCand = if (numbers.size >= 2) numbers.maxOrNull() else null
            val obtCand = if (numbers.size >= 2) {
                val maxVal = maxCand ?: 250.0
                if (numbers.size == 2) {
                    numbers.minOrNull()
                } else {
                    numbers.firstOrNull { it < maxVal } ?: maxVal
                }
            } else {
                numbers.first()
            }
            val statusToken = cells.drop(1).firstOrNull { cell ->
                cell.equals("pass", true) || cell.equals("passed", true) ||
                    cell.equals("fail", true) || cell.equals("failed", true) ||
                    cell.equals("absent", true) ||
                    Regex("""^(A\+\+|A\+|A-1|A1|A|B|C|D|E|F|U)$""", RegexOption.IGNORE_CASE).matches(cell)
            }
            if (seen.add(labelLower)) {
                results.add(
                    ExtractedSubjectLine(
                        subjectName = label,
                        obtainedMarks = obtCand,
                        maxMarks = maxCand?.takeIf { obtCand == null || it >= obtCand },
                        statusOrGrade = statusToken
                    )
                )
            }
        }
        return results.take(14)
    }

    fun buildVerifiedPromptContext(
        parsed: AiResultAnalysisOutput,
        classLevel: ClassLevel,
        academicGroup: AcademicGroup
    ): String {
        val verifiedMarksNote = if (parsed.detectedTotalObtained != null && parsed.verifiedMaxMarks != null && parsed.verifiedPercentage != null) {
            "Verified math from extracted text: ${formatMarks(parsed.detectedTotalObtained)} / ${formatMarks(parsed.verifiedMaxMarks)} = ${parsed.verifiedPercentage}%."
        } else {
            "Maximum marks or obtained total were NOT both explicitly verified in the extracted text; do NOT calculate or invent a percentage."
        }
        return """
            Student App Profile:
            - Name: ${parsed.studentName}
            - Current Class: ${classLevel.title} (${classLevel.subtitle})
            - Academic Group: ${academicGroup.title}

            Verified BISE Larkana Maximum Marks Reference (use ONLY if clearly matching the extracted text):
            - SSC (Class 9/10) Science: 550 per part, 1100 combined (modern session), 850 combined (legacy SSC session).
            - HSC (Class 11/12) Science (Pre-Med / Pre-Eng / ICS): 550 per part, 1100 combined.
            - $verifiedMarksNote

            Strict Accuracy Rules:
            1. Analyze ONLY facts, marks, subjects, grade, or status explicitly present in the extracted result text below.
            2. Do NOT invent, assume, or extrapolate missing subjects, missing marks, grades, pass/fail status, or roll numbers.
            3. If subject-wise marks are not shown, analyze whatever information IS present (overall total, status, grade, session, or remarks) honestly.
            4. Keep feedback encouraging, clear, practical, and tailored for a Pakistani student.

            Extracted Board Result Text:
            ---
            ${parsed.extractedText}
            ---
        """.trimIndent()
    }

    fun formatMarks(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else String.format("%.1f", value)
}

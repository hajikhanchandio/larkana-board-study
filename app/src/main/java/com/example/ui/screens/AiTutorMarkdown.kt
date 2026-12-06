package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrandOrangeLight
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.JetBrainsMonoFontFamily

sealed interface TutorMarkdownBlock {
    data class Heading(val level: Int, val text: String) : TutorMarkdownBlock
    data class Paragraph(val text: String) : TutorMarkdownBlock
    data class BulletItem(val text: String) : TutorMarkdownBlock
    data class NumberedItem(val number: String, val text: String) : TutorMarkdownBlock
    data class CodeBlock(val language: String, val code: String) : TutorMarkdownBlock
    data class EquationBlock(val formula: String) : TutorMarkdownBlock
    data class TableBlock(val headers: List<String>, val rows: List<List<String>>) : TutorMarkdownBlock
    data object Divider : TutorMarkdownBlock
}

private val NUMBERED_ITEM_REGEX = Regex("^(\\d+)[.)]\\s+(.+)$")
private val TABLE_SEPARATOR_CELL_REGEX = Regex("^:?-{2,}:?$")
private val FRAC_REGEX = Regex("\\\\(?:d?frac)\\{([^{}]+)\\}\\{([^{}]+)\\}")
private val SQRT_REGEX = Regex("\\\\sqrt\\{([^{}]+)\\}")
private val MATH_TEXT_WRAPPER_REGEX = Regex("\\\\(?:text|mathrm|mathbf|mathit)\\{([^{}]+)\\}")
private val SUPERSCRIPT_BRACED_REGEX = Regex("\\^\\{([0-9+\\-n]+)\\}")
private val SUPERSCRIPT_SINGLE_REGEX = Regex("\\^([0-9n])")
private val SUBSCRIPT_BRACED_REGEX = Regex("_\\{([0-9+\\-]+)\\}")
private val SUBSCRIPT_SINGLE_REGEX = Regex("(?<=[A-Za-z0-9)])_([0-9])")
private val MULTI_SPACE_REGEX = Regex("\\s{2,}")

private val SUPERSCRIPT_MAP = mapOf(
    '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
    '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
    '+' to '⁺', '-' to '⁻', 'n' to 'ⁿ'
)

private val SUBSCRIPT_MAP = mapOf(
    '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
    '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
    '+' to '₊', '-' to '₋'
)

/**
 * Normalizes common LaTeX / mathematical notation into clean, readable Unicode equations
 * so board formulas render crisply inside Jetpack Compose Text without raw backslashes.
 */
fun formatMathText(raw: String): String {
    var s = raw.trim()
        .removePrefix("$$").removeSuffix("$$")
        .removePrefix("\\[").removeSuffix("\\]")
        .removePrefix("$").removeSuffix("$")
        .trim()

    // Convert simple fractions \frac{a}{b} -> (a) / (b) or a / b
    while (FRAC_REGEX.containsMatchIn(s)) {
        s = FRAC_REGEX.replace(s) { m ->
            val num = m.groupValues[1].trim()
            val den = m.groupValues[2].trim()
            val left = if (' ' in num || '+' in num || '-' in num) "($num)" else num
            val right = if (' ' in den || '+' in den || '-' in den) "($den)" else den
            "$left / $right"
        }
    }
    while (SQRT_REGEX.containsMatchIn(s)) {
        s = SQRT_REGEX.replace(s) { m -> "√(${m.groupValues[1].trim()})" }
    }

    val replacements = listOf(
        "\\times" to "×",
        "\\cdot" to "·",
        "\\div" to "÷",
        "\\pm" to "±",
        "\\mp" to "∓",
        "\\approx" to "≈",
        "\\neq" to "≠",
        "\\ne" to "≠",
        "\\leq" to "≤",
        "\\le" to "≤",
        "\\geq" to "≥",
        "\\ge" to "≥",
        "\\rightarrow" to "→",
        "\\to" to "→",
        "\\Rightarrow" to "⇒",
        "\\rightleftharpoons" to "⇌",
        "\\leftrightarrow" to "↔",
        "\\infty" to "∞",
        "\\degree" to "°",
        "\\circ" to "°",
        "\\Delta" to "Δ",
        "\\delta" to "δ",
        "\\theta" to "θ",
        "\\pi" to "π",
        "\\lambda" to "λ",
        "\\mu" to "μ",
        "\\omega" to "ω",
        "\\Omega" to "Ω",
        "\\alpha" to "α",
        "\\beta" to "β",
        "\\gamma" to "γ",
        "\\sigma" to "σ",
        "\\rho" to "ρ",
        "\\phi" to "φ",
        "\\sum" to "∑",
        "\\int" to "∫",
        "\\propto" to "∝",
        "\\therefore" to "∴",
        "\\because" to "∵",
        "\\left" to "",
        "\\right" to "",
        "\\," to " ",
        "\\;" to " ",
        "\\:" to " "
    )
    for ((token, replacement) in replacements) {
        s = s.replace(token, replacement)
    }

    // \text{...} or \mathrm{...} -> inner text
    s = s.replace(MATH_TEXT_WRAPPER_REGEX, "$1")

    // Simple exponents ^{2} or ^2 -> superscripts
    s = s.replace(SUPERSCRIPT_BRACED_REGEX) { m ->
        m.groupValues[1].map { SUPERSCRIPT_MAP[it] ?: it }.joinToString("")
    }
    s = s.replace(SUPERSCRIPT_SINGLE_REGEX) { m ->
        val ch = m.groupValues[1].first()
        (SUPERSCRIPT_MAP[ch] ?: ch).toString()
    }
    // Simple subscripts _{2} or _2 -> subscripts (e.g. H_2O -> H₂O)
    s = s.replace(SUBSCRIPT_BRACED_REGEX) { m ->
        m.groupValues[1].map { SUBSCRIPT_MAP[it] ?: it }.joinToString("")
    }
    s = s.replace(SUBSCRIPT_SINGLE_REGEX) { m ->
        val ch = m.groupValues[1].first()
        (SUBSCRIPT_MAP[ch] ?: ch).toString()
    }

    return s.replace(MULTI_SPACE_REGEX, " ").trim()
}

private fun isTableRowLine(line: String): Boolean {
    val t = line.trim()
    return t.contains('|') && t.length >= 3
}

private fun parseTableCells(line: String): List<String> {
    var trimmed = line.trim()
    if (trimmed.startsWith("|")) trimmed = trimmed.drop(1)
    if (trimmed.endsWith("|")) trimmed = trimmed.dropLast(1)
    return trimmed.split("|").map { it.trim() }
}

private fun isTableSeparatorLine(line: String): Boolean {
    if (!isTableRowLine(line)) return false
    val cells = parseTableCells(line)
    return cells.isNotEmpty() && cells.all { cell ->
        val c = cell.replace(" ", "")
        c.isNotEmpty() && TABLE_SEPARATOR_CELL_REGEX.matches(c)
    }
}

fun parseTutorMarkdownBlocks(markdown: String): List<TutorMarkdownBlock> {
    val lines = markdown.lines()
    val blocks = mutableListOf<TutorMarkdownBlock>()
    val paragraphBuffer = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraphBuffer.isNotEmpty()) {
            blocks.add(TutorMarkdownBlock.Paragraph(paragraphBuffer.joinToString("\n")))
            paragraphBuffer.clear()
        }
    }

    var idx = 0
    while (idx < lines.size) {
        val rawLine = lines[idx]
        val trimmed = rawLine.trim()

        when {
            trimmed.isEmpty() -> {
                flushParagraph()
            }

            trimmed.startsWith("```") -> {
                flushParagraph()
                val lang = trimmed.removePrefix("```").trim()
                val codeLines = mutableListOf<String>()
                idx++
                while (idx < lines.size && !lines[idx].trim().startsWith("```")) {
                    codeLines.add(lines[idx])
                    idx++
                }
                if (codeLines.isNotEmpty()) {
                    blocks.add(TutorMarkdownBlock.CodeBlock(lang, codeLines.joinToString("\n")))
                }
            }

            trimmed.startsWith("$$") || trimmed.startsWith("\\[") -> {
                flushParagraph()
                val closingToken = if (trimmed.startsWith("$$")) "$$" else "\\]"
                val mathLines = mutableListOf<String>()
                val singleLine = trimmed.length > 4 && trimmed.endsWith(closingToken)
                if (singleLine) {
                    mathLines.add(trimmed)
                } else {
                    mathLines.add(trimmed)
                    idx++
                    while (idx < lines.size) {
                        val nextLine = lines[idx].trim()
                        mathLines.add(nextLine)
                        if (nextLine.endsWith(closingToken)) break
                        idx++
                    }
                }
                val formatted = formatMathText(mathLines.joinToString("\n"))
                if (formatted.isNotBlank()) {
                    blocks.add(TutorMarkdownBlock.EquationBlock(formatted))
                }
            }

            // Markdown table: header line followed by separator | --- | --- |
            isTableRowLine(trimmed) && idx + 1 < lines.size && isTableSeparatorLine(lines[idx + 1]) -> {
                flushParagraph()
                val headers = parseTableCells(trimmed)
                idx += 2 // skip header + separator
                val rows = mutableListOf<List<String>>()
                while (idx < lines.size) {
                    val rowLine = lines[idx].trim()
                    if (!isTableRowLine(rowLine) || rowLine.startsWith("```")) {
                        idx--
                        break
                    }
                    val cells = parseTableCells(rowLine)
                    val normalized = (0 until headers.size).map { col -> cells.getOrElse(col) { "" } }
                    rows.add(normalized)
                    idx++
                }
                if (headers.isNotEmpty()) {
                    blocks.add(TutorMarkdownBlock.TableBlock(headers, rows))
                }
            }

            trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                flushParagraph()
                blocks.add(TutorMarkdownBlock.Divider)
            }

            trimmed.startsWith("### ") -> {
                flushParagraph()
                blocks.add(TutorMarkdownBlock.Heading(3, trimmed.removePrefix("### ").trim()))
            }

            trimmed.startsWith("## ") -> {
                flushParagraph()
                blocks.add(TutorMarkdownBlock.Heading(2, trimmed.removePrefix("## ").trim()))
            }

            trimmed.startsWith("# ") -> {
                flushParagraph()
                blocks.add(TutorMarkdownBlock.Heading(1, trimmed.removePrefix("# ").trim()))
            }

            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                flushParagraph()
                blocks.add(TutorMarkdownBlock.BulletItem(trimmed.drop(2).trim()))
            }

            NUMBERED_ITEM_REGEX.matches(trimmed) -> {
                flushParagraph()
                val match = NUMBERED_ITEM_REGEX.find(trimmed)!!
                blocks.add(TutorMarkdownBlock.NumberedItem(match.groupValues[1], match.groupValues[2].trim()))
            }

            else -> {
                paragraphBuffer.add(trimmed)
            }
        }
        idx++
    }
    flushParagraph()
    return blocks
}

@Composable
fun RichTutorMessageContent(
    markdown: String,
    textColor: Color = DarkTextPrimary,
    accentColor: Color = BrandOrangeLight
) {
    val blocks = remember(markdown) { parseTutorMarkdownBlocks(markdown) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEach { block ->
            when (block) {
                is TutorMarkdownBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        2 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = parseInlineMarkdown(block.text, accentColor = accentColor),
                        style = style,
                        color = if (block.level <= 2) accentColor else textColor,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                is TutorMarkdownBlock.Paragraph -> {
                    Text(
                        text = parseInlineMarkdown(block.text, accentColor = accentColor),
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                        color = textColor
                    )
                }

                is TutorMarkdownBlock.BulletItem -> {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = parseInlineMarkdown(block.text, accentColor = accentColor),
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is TutorMarkdownBlock.NumberedItem -> {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "${block.number}.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            modifier = Modifier.widthIn(min = 22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = parseInlineMarkdown(block.text, accentColor = accentColor),
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is TutorMarkdownBlock.CodeBlock -> {
                    Surface(
                        color = Color(0xFF0F172A),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, DarkOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            if (block.language.isNotBlank()) {
                                Text(
                                    text = block.language.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DarkTextSecondary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF0B1120))
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            Text(
                                text = block.code,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    lineHeight = 19.sp
                                ),
                                color = DarkTextPrimary,
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            )
                        }
                    }
                }

                is TutorMarkdownBlock.EquationBlock -> {
                    Surface(
                        color = Color(0xFF0F172A),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = block.formula,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 24.sp
                            ),
                            color = DarkTextPrimary,
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }

                is TutorMarkdownBlock.TableBlock -> {
                    TutorMarkdownTable(
                        headers = block.headers,
                        rows = block.rows,
                        textColor = textColor,
                        accentColor = accentColor
                    )
                }

                TutorMarkdownBlock.Divider -> {
                    HorizontalDivider(color = DarkOutline.copy(alpha = 0.7f))
                }
            }
        }
    }
}

@Composable
private fun TutorMarkdownTable(
    headers: List<String>,
    rows: List<List<String>>,
    textColor: Color,
    accentColor: Color
) {
    val colCount = headers.size.coerceAtLeast(1)
    val colWidth = if (colCount <= 2) 150.dp else 124.dp

    Surface(
        color = Color(0xFF0F172A),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, DarkOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            // Header row
            Row(
                modifier = Modifier
                    .background(Color(0xFF172033))
                    .height(IntrinsicSize.Min)
            ) {
                headers.forEachIndexed { colIdx, header ->
                    Text(
                        text = parseInlineMarkdown(header, accentColor = accentColor),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier
                            .width(colWidth)
                            .fillMaxHeight()
                            .border(0.5.dp, DarkOutline.copy(alpha = 0.6f))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
            // Data rows
            rows.forEachIndexed { rowIdx, row ->
                val rowBg = if (rowIdx % 2 == 0) Color(0xFF111827) else Color(0xFF162032)
                Row(
                    modifier = Modifier
                        .background(rowBg)
                        .height(IntrinsicSize.Min)
                ) {
                    (0 until colCount).forEach { colIdx ->
                        val cell = row.getOrElse(colIdx) { "" }
                        Text(
                            text = parseInlineMarkdown(cell, accentColor = accentColor),
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = textColor,
                            modifier = Modifier
                                .width(colWidth)
                                .fillMaxHeight()
                                .border(0.5.dp, DarkOutline.copy(alpha = 0.45f))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun parseInlineMarkdown(
    text: String,
    accentColor: Color = BrandOrangeLight
): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            if (text.startsWith("**", i)) {
                val end = text.indexOf("**", i + 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(formatMathInlineIfNeeded(text.substring(i + 2, end)))
                    }
                    i = end + 2
                    continue
                }
            }
            if (text[i] == '*' && (i + 1 < text.length && text[i + 1] != ' ')) {
                val end = text.indexOf('*', i + 1)
                if (end != -1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(formatMathInlineIfNeeded(text.substring(i + 1, end)))
                    }
                    i = end + 1
                    continue
                }
            }
            if (text[i] == '`') {
                val end = text.indexOf('`', i + 1)
                if (end != -1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                    ) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                    continue
                }
            }
            if (text[i] == '$' && (i + 1 >= text.length || text[i + 1] != '$')) {
                val end = text.indexOf('$', i + 1)
                if (end > i + 1) {
                    val mathSnippet = text.substring(i + 1, end)
                    withStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                    ) {
                        append(formatMathText(mathSnippet))
                    }
                    i = end + 1
                    continue
                }
            }
            append(text[i])
            i++
        }
    }
}

private fun formatMathInlineIfNeeded(raw: String): String {
    return if ('\\' in raw || '^' in raw || '_' in raw) formatMathText(raw) else raw
}

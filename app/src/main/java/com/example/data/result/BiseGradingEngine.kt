package com.example.data.result

import com.example.data.model.AcademicGroup
import com.example.data.model.BiseGradingScheme
import com.example.data.model.ClassLevel
import com.example.data.model.QuizAttempt
import com.example.data.model.ResultAnalysisRecord
import com.example.data.model.ResultInputSource
import com.example.data.model.SubjectDiagnostic
import com.example.data.model.SubjectMarkEntry
import java.util.UUID
import kotlin.math.roundToInt

data class EvaluatedResultReport(
    val scheme: BiseGradingScheme,
    val totalObtained: Double,
    val totalMaximum: Double,
    val overallPercentage: Double,
    val overallGrade: String,
    val overallRemarks: String,
    val overallPassed: Boolean,
    val subjectDiagnostics: List<SubjectDiagnostic>,
    val weakSubjects: List<SubjectDiagnostic>,
    val summaryRecommendation: String
)

object BiseGradingEngine {

    fun validateEntries(entries: List<SubjectMarkEntry>): String? {
        if (entries.isEmpty()) return "Add at least one subject to calculate your result analysis."
        for (entry in entries) {
            if (entry.subjectName.isBlank()) {
                return "Every subject row must have a subject name."
            }
            if (entry.totalMarks <= 0.0) {
                return "Total marks for ${entry.subjectName} must be greater than 0."
            }
            if (entry.obtainedMarks < 0.0) {
                return "Obtained marks for ${entry.subjectName} cannot be negative."
            }
            if (entry.obtainedMarks > entry.totalMarks) {
                return "Obtained marks for ${entry.subjectName} cannot exceed total marks (${formatNumber(entry.totalMarks)})."
            }
        }
        return null
    }

    fun gradeFor(percentage: Double, scheme: BiseGradingScheme): Pair<String, String> {
        val pct = percentage.coerceIn(0.0, 100.0)
        return when (scheme) {
            BiseGradingScheme.IBCC_40 -> when {
                pct >= 96.0 -> "A++" to "Extraordinary"
                pct >= 91.0 -> "A+" to "Exceptional"
                pct >= 86.0 -> "A" to "Outstanding"
                pct >= 81.0 -> "B++" to "Excellent"
                pct >= 76.0 -> "B+" to "Very Good"
                pct >= 71.0 -> "B" to "Good"
                pct >= 61.0 -> "C+" to "Fairly Good"
                pct >= 51.0 -> "C" to "Above Average"
                pct >= 40.0 -> "D" to "Emerging (Pass)"
                else -> "U" to "Ungraded (Below 40% Pass)"
            }
            BiseGradingScheme.LEGACY_33 -> when {
                pct >= 80.0 -> "A-1" to "Outstanding"
                pct >= 70.0 -> "A" to "Excellent"
                pct >= 60.0 -> "B" to "Very Good"
                pct >= 50.0 -> "C" to "Good"
                pct >= 40.0 -> "D" to "Satisfactory"
                pct >= 33.0 -> "E" to "Minimum Pass"
                else -> "F" to "Needs Retake (Below 33%)"
            }
        }
    }

    fun evaluate(
        entries: List<SubjectMarkEntry>,
        scheme: BiseGradingScheme
    ): EvaluatedResultReport {
        val validEntries = entries.filter { it.subjectName.isNotBlank() && it.totalMarks > 0.0 }
        val totalObtained = validEntries.sumOf { it.obtainedMarks.coerceIn(0.0, it.totalMarks) }
        val totalMax = validEntries.sumOf { it.totalMarks }.coerceAtLeast(1.0)
        val overallPct = roundTwoDecimals((totalObtained / totalMax) * 100.0)

        val diagnostics = validEntries.map { entry ->
            val safeObtained = entry.obtainedMarks.coerceIn(0.0, entry.totalMarks)
            val pct = roundTwoDecimals((safeObtained / entry.totalMarks) * 100.0)
            val (grade, _) = gradeFor(pct, scheme)
            val passed = pct >= scheme.passingPercent
            val recommendation = when {
                !passed -> "Priority review needed: Below ${scheme.passingPercent.toInt()}% (${scheme.title}). Revisit STBB chapter summaries and Section B/C past-paper questions."
                pct < 60.0 -> "Room to improve: Practice timed MCQs and structured numericals to move into B/C+ brackets."
                pct < 80.0 -> "Solid foundation: Solve recent past papers to target 80%+ distinction."
                else -> "Strong mastery: Maintain accuracy with weekly timed mocks."
            }
            SubjectDiagnostic(
                subjectName = entry.subjectName.trim(),
                obtainedMarks = safeObtained,
                totalMarks = entry.totalMarks,
                percentage = pct,
                grade = grade,
                passed = passed,
                recommendation = recommendation
            )
        }

        val allSubjectsPassed = diagnostics.isNotEmpty() && diagnostics.all { it.passed }
        val overallPassed = overallPct >= scheme.passingPercent && allSubjectsPassed
        val (rawGrade, rawRemarks) = gradeFor(overallPct, scheme)
        val overallGrade = if (allSubjectsPassed) rawGrade else if (scheme == BiseGradingScheme.IBCC_40) "U" else "F"
        val overallRemarks = if (allSubjectsPassed) {
            rawRemarks
        } else {
            val failedNames = diagnostics.filterNot { it.passed }.joinToString(", ") { it.subjectName }
            "Attention required in: $failedNames"
        }

        val weakSubjects = diagnostics.filter { !it.passed || it.percentage < 60.0 }
            .sortedBy { it.percentage }
        val summaryRecommendation = when {
            diagnostics.isEmpty() -> "Add subjects to see diagnostic study guidance."
            !allSubjectsPassed -> "Focus first on ${weakSubjects.take(2).joinToString(" & ") { it.subjectName }} to clear the ${scheme.passingPercent.toInt()}% passing threshold under ${scheme.title}."
            weakSubjects.isNotEmpty() -> "Boost ${weakSubjects.joinToString(", ") { it.subjectName }} with chapter notes and 20-question MCQ drills."
            else -> "Consistent performance across all subjects! Keep revising past papers and full-syllabus mocks."
        }

        return EvaluatedResultReport(
            scheme = scheme,
            totalObtained = roundTwoDecimals(totalObtained),
            totalMaximum = roundTwoDecimals(totalMax),
            overallPercentage = overallPct,
            overallGrade = overallGrade,
            overallRemarks = overallRemarks,
            overallPassed = overallPassed,
            subjectDiagnostics = diagnostics,
            weakSubjects = weakSubjects,
            summaryRecommendation = summaryRecommendation
        )
    }

    fun buildRecord(
        title: String,
        classLevel: ClassLevel,
        group: AcademicGroup,
        scheme: BiseGradingScheme,
        inputSource: ResultInputSource,
        entries: List<SubjectMarkEntry>,
        uploadedDocName: String = ""
    ): ResultAnalysisRecord {
        val report = evaluate(entries, scheme)
        val weakSummary = if (report.weakSubjects.isEmpty()) {
            "No weak subjects flagged (all ≥ 60%)"
        } else {
            report.weakSubjects.joinToString(", ") { "${it.subjectName} (${formatNumber(it.percentage)}%)" }
        }
        return ResultAnalysisRecord(
            id = "res_${UUID.randomUUID().toString().take(10)}",
            title = title.trim().ifBlank { "${classLevel.title} Result Analysis" },
            classCode = classLevel.code,
            academicGroupCode = group.code,
            gradingSchemeCode = scheme.code,
            inputSourceName = inputSource.name,
            subjects = entries,
            totalObtained = report.totalObtained,
            totalMaximum = report.totalMaximum,
            overallPercentage = report.overallPercentage,
            overallGrade = report.overallGrade,
            overallPassed = report.overallPassed,
            weakSubjectsSummary = weakSummary,
            uploadedDocName = uploadedDocName
        )
    }

    fun entriesFromQuizAttempts(attempts: List<QuizAttempt>): List<SubjectMarkEntry> {
        if (attempts.isEmpty()) return emptyList()
        return attempts.groupBy { it.subjectName.ifBlank { "General Subject" } }
            .entries
            .mapIndexed { idx, (subjectName, list) ->
                val obtained = list.sumOf { it.score }.toDouble()
                val total = list.sumOf { it.totalQuestions }.coerceAtLeast(1L).toDouble()
                SubjectMarkEntry(
                    id = "quiz_subj_$idx",
                    subjectName = subjectName,
                    obtainedMarks = obtained,
                    totalMarks = total
                )
            }
            .sortedBy { it.subjectName }
    }

    fun roundTwoDecimals(value: Double): Double =
        (value * 100.0).roundToInt() / 100.0

    fun formatNumber(value: Double): String {
        val rounded = roundTwoDecimals(value)
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else String.format("%.1f", rounded)
    }
}

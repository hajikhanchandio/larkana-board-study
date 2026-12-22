package com.example.data.preferences

import com.example.data.model.CertificateRecord
import com.example.data.model.ClassHistoryEntry
import com.example.data.model.ResultAnalysisRecord
import com.example.data.model.StudentAcademicExtras
import com.example.data.model.SubjectMarkEntry
import org.json.JSONArray
import org.json.JSONObject

object ExpansionJsonCodec {

    fun encodeResultAnalyses(list: List<ResultAnalysisRecord>): String {
        val arr = JSONArray()
        list.take(30).forEach { record ->
            val subjectsArr = JSONArray()
            record.subjects.forEach { entry ->
                subjectsArr.put(JSONObject().apply {
                    put("id", entry.id)
                    put("subjectName", entry.subjectName)
                    put("obtainedMarks", entry.obtainedMarks)
                    put("totalMarks", entry.totalMarks)
                    if (entry.theoryObtained != null) put("theoryObtained", entry.theoryObtained)
                    if (entry.practicalObtained != null) put("practicalObtained", entry.practicalObtained)
                })
            }
            arr.put(JSONObject().apply {
                put("id", record.id)
                put("title", record.title)
                put("classCode", record.classCode)
                put("academicGroupCode", record.academicGroupCode)
                put("gradingSchemeCode", record.gradingSchemeCode)
                put("inputSourceName", record.inputSourceName)
                put("subjects", subjectsArr)
                put("totalObtained", record.totalObtained)
                put("totalMaximum", record.totalMaximum)
                put("overallPercentage", record.overallPercentage)
                put("overallGrade", record.overallGrade)
                put("overallPassed", record.overallPassed)
                put("weakSubjectsSummary", record.weakSubjectsSummary)
                put("uploadedDocName", record.uploadedDocName)
                put("createdAtMs", record.createdAtMs)
            })
        }
        return arr.toString()
    }

    fun decodeResultAnalyses(raw: String?): List<ResultAnalysisRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val subjectsArr = obj.optJSONArray("subjects") ?: JSONArray()
                val subjects = (0 until subjectsArr.length()).mapNotNull { sIdx ->
                    val sObj = subjectsArr.optJSONObject(sIdx) ?: return@mapNotNull null
                    SubjectMarkEntry(
                        id = sObj.optString("id", "s_$sIdx"),
                        subjectName = sObj.optString("subjectName", "Subject"),
                        obtainedMarks = sObj.optDouble("obtainedMarks", 0.0),
                        totalMarks = sObj.optDouble("totalMarks", 100.0),
                        theoryObtained = if (sObj.has("theoryObtained")) sObj.optDouble("theoryObtained") else null,
                        practicalObtained = if (sObj.has("practicalObtained")) sObj.optDouble("practicalObtained") else null
                    )
                }
                ResultAnalysisRecord(
                    id = obj.getString("id"),
                    title = obj.optString("title", "Result Analysis"),
                    classCode = obj.optString("classCode", "9"),
                    academicGroupCode = obj.optString("academicGroupCode", "SCIENCE_BIO"),
                    gradingSchemeCode = obj.optString("gradingSchemeCode", "IBCC_40"),
                    inputSourceName = obj.optString("inputSourceName", "MANUAL_MARKSHEET"),
                    subjects = subjects,
                    totalObtained = obj.optDouble("totalObtained", 0.0),
                    totalMaximum = obj.optDouble("totalMaximum", 100.0),
                    overallPercentage = obj.optDouble("overallPercentage", 0.0),
                    overallGrade = obj.optString("overallGrade", "-"),
                    overallPassed = obj.optBoolean("overallPassed", false),
                    weakSubjectsSummary = obj.optString("weakSubjectsSummary", ""),
                    uploadedDocName = obj.optString("uploadedDocName", ""),
                    createdAtMs = obj.optLong("createdAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeCertificates(list: List<CertificateRecord>): String {
        val arr = JSONArray()
        list.take(40).forEach { cert ->
            arr.put(JSONObject().apply {
                put("id", cert.id)
                put("courseId", cert.courseId)
                put("courseTitle", cert.courseTitle)
                put("studentName", cert.studentName)
                put("classTitle", cert.classTitle)
                put("academicGroupTitle", cert.academicGroupTitle)
                put("completionPercent", cert.completionPercent)
                put("averageScorePercent", cert.averageScorePercent)
                put("issuedAtMs", cert.issuedAtMs)
                put("verificationCode", cert.verificationCode)
            })
        }
        return arr.toString()
    }

    fun decodeCertificates(raw: String?): List<CertificateRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                CertificateRecord(
                    id = obj.getString("id"),
                    courseId = obj.getString("courseId"),
                    courseTitle = obj.optString("courseTitle", "Course"),
                    studentName = obj.optString("studentName", "Student"),
                    classTitle = obj.optString("classTitle", "Class 9"),
                    academicGroupTitle = obj.optString("academicGroupTitle", "Science"),
                    completionPercent = obj.optInt("completionPercent", 100),
                    averageScorePercent = obj.optInt("averageScorePercent", 0),
                    issuedAtMs = obj.optLong("issuedAtMs", 0L),
                    verificationCode = obj.optString("verificationCode", "LBS-CERT")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeLongMap(map: Map<String, Long>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    fun decodeLongMap(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    put(key, obj.optLong(key, 0L))
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun encodeStringMap(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    fun decodeStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = obj.optString(key, "")
                    if (value.isNotBlank()) put(key, value)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun encodeAcademicExtras(extras: StudentAcademicExtras): String {
        return JSONObject().apply {
            put("firstName", extras.firstName)
            put("lastName", extras.lastName)
            put("rollNumber", extras.rollNumber)
            put("formNumber", extras.formNumber)
            put("institution", extras.institution)
            put("onboardingCompleted", extras.onboardingCompleted)
        }.toString()
    }

    fun decodeAcademicExtras(raw: String?): StudentAcademicExtras {
        if (raw.isNullOrBlank()) return StudentAcademicExtras()
        return runCatching {
            val obj = JSONObject(raw)
            StudentAcademicExtras(
                firstName = obj.optString("firstName", ""),
                lastName = obj.optString("lastName", ""),
                rollNumber = obj.optString("rollNumber", ""),
                formNumber = obj.optString("formNumber", ""),
                institution = obj.optString("institution", ""),
                onboardingCompleted = obj.optBoolean("onboardingCompleted", false)
            )
        }.getOrDefault(StudentAcademicExtras())
    }

    fun encodeClassHistory(list: List<ClassHistoryEntry>): String {
        val arr = JSONArray()
        list.take(20).forEach { entry ->
            arr.put(JSONObject().apply {
                put("fromClassCode", entry.fromClassCode)
                put("toClassCode", entry.toClassCode)
                put("academicGroupCode", entry.academicGroupCode)
                put("promotedAtMs", entry.promotedAtMs)
                put("confirmedByStudent", entry.confirmedByStudent)
            })
        }
        return arr.toString()
    }

    fun decodeClassHistory(raw: String?): List<ClassHistoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                ClassHistoryEntry(
                    fromClassCode = obj.optString("fromClassCode", "9"),
                    toClassCode = obj.optString("toClassCode", "10"),
                    academicGroupCode = obj.optString("academicGroupCode", "SCIENCE_BIO"),
                    promotedAtMs = obj.optLong("promotedAtMs", 0L),
                    confirmedByStudent = obj.optBoolean("confirmedByStudent", true)
                )
            }
        }.getOrDefault(emptyList())
    }
}

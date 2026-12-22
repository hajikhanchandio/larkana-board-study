package com.example.data.preferences

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.firebase.LocalProfilePhotoHelper
import com.example.data.model.AcademicGroup
import com.example.data.model.BookmarkItem
import com.example.data.model.CertificateRecord
import com.example.data.model.ClassHistoryEntry
import com.example.data.model.ClassLevel
import com.example.data.model.ContinueLearningRecord
import com.example.data.model.EnglishLessonRecord
import com.example.data.model.ExamPrepTask
import com.example.data.model.PreferredLanguage
import com.example.data.model.QuizAttempt
import com.example.data.model.ResultAnalysisRecord
import com.example.data.model.SavedQuestionItem
import com.example.data.model.StudentAcademicExtras
import com.example.data.model.StudentProfile
import com.example.data.model.StudyToolsSnapshot
import com.example.data.model.ThemeMode
import com.example.data.model.TutorChatMessageRecord
import com.example.data.model.TutorChatSession
import com.example.data.model.VoiceGender
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date

private val Context.studentPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "larkana_board_prefs"
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DAILY_REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val PREFERRED_VOICE_GENDER = stringPreferencesKey("preferred_voice_gender")
        val LOCAL_PROFILE_PHOTO_PATH = stringPreferencesKey("local_profile_photo_path")
        val COMPLETED_CHAPTER_IDS = stringSetPreferencesKey("completed_chapter_ids")
        val RECENT_SUBJECT_IDS = stringPreferencesKey("recent_subject_ids")
        val CONTINUE_LEARNING_JSON = stringPreferencesKey("continue_learning_json")
        val ENGLISH_LESSONS_JSON = stringPreferencesKey("english_lessons_json")
        val SAVED_QUESTIONS_JSON = stringPreferencesKey("saved_questions_json")
        val SAVED_ANALYSES_JSON = stringPreferencesKey("saved_analyses_json")
        val COMPLETED_COURSE_LESSON_IDS = stringSetPreferencesKey("completed_course_lesson_ids")
        val UNLOCKED_BADGE_DATES_JSON = stringPreferencesKey("unlocked_badge_dates_json")
        val ISSUED_CERTIFICATES_JSON = stringPreferencesKey("issued_certificates_json")
        val DOWNLOADED_TEXTBOOK_PATHS_JSON = stringPreferencesKey("downloaded_textbook_paths_json")
        val ACADEMIC_EXTRAS_JSON = stringPreferencesKey("academic_extras_json")
        val CLASS_HISTORY_JSON = stringPreferencesKey("class_history_json")

        // Guest-mode local preferences (used when user has not signed in with Google)
        val GUEST_DISPLAY_NAME = stringPreferencesKey("guest_display_name")
        val GUEST_SELECTED_CLASS = stringPreferencesKey("guest_selected_class")
        val GUEST_ACADEMIC_GROUP = stringPreferencesKey("guest_academic_group")
        val GUEST_DISTRICT = stringPreferencesKey("guest_district")
        val GUEST_DAILY_GOAL_MCQS = longPreferencesKey("guest_daily_goal_mcqs")
        val GUEST_TOTAL_MCQS_SOLVED = longPreferencesKey("guest_total_mcqs_solved")
        val GUEST_TOTAL_CORRECT_MCQS = longPreferencesKey("guest_total_correct_mcqs")
        val GUEST_TOTAL_TESTS_TAKEN = longPreferencesKey("guest_total_tests_taken")
        val GUEST_ATTEMPTS_JSON = stringPreferencesKey("guest_attempts_json")
        val GUEST_BOOKMARKS_JSON = stringPreferencesKey("guest_bookmarks_json")
        val GUEST_TASKS_JSON = stringPreferencesKey("guest_tasks_json")
        val GUEST_TUTOR_CHATS_JSON = stringPreferencesKey("guest_tutor_chats_json")
    }

    val hasCompletedOnboarding: Flow<Boolean> = context.studentPrefsDataStore.data
        .map { prefs -> prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false }

    val themeMode: Flow<ThemeMode> = context.studentPrefsDataStore.data
        .map { prefs -> ThemeMode.fromRaw(prefs[Keys.THEME_MODE]) }

    val dailyReminderEnabled: Flow<Boolean> = context.studentPrefsDataStore.data
        .map { prefs -> prefs[Keys.DAILY_REMINDER_ENABLED] ?: true }

    val studyToolsSnapshot: Flow<StudyToolsSnapshot> = context.studentPrefsDataStore.data
        .map { prefs ->
            val photoPath = prefs[Keys.LOCAL_PROFILE_PHOTO_PATH]
                ?.takeIf { it.isNotBlank() && File(it).exists() }
            val recentList = prefs[Keys.RECENT_SUBJECT_IDS]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                .orEmpty()
            val textbookPaths = ExpansionJsonCodec.decodeStringMap(prefs[Keys.DOWNLOADED_TEXTBOOK_PATHS_JSON])
                .filterValues { File(it).exists() }
            StudyToolsSnapshot(
                preferredLanguage = PreferredLanguage.fromCode(prefs[Keys.PREFERRED_LANGUAGE]),
                preferredVoiceGender = VoiceGender.fromCode(prefs[Keys.PREFERRED_VOICE_GENDER]),
                localPhotoPath = photoPath,
                completedChapterIds = prefs[Keys.COMPLETED_CHAPTER_IDS].orEmpty(),
                recentSubjectIds = recentList,
                continueLearning = decodeContinueLearning(prefs[Keys.CONTINUE_LEARNING_JSON]),
                englishLessons = decodeEnglishLessons(prefs[Keys.ENGLISH_LESSONS_JSON]),
                savedQuestions = decodeSavedQuestions(prefs[Keys.SAVED_QUESTIONS_JSON]),
                savedAnalyses = ExpansionJsonCodec.decodeResultAnalyses(prefs[Keys.SAVED_ANALYSES_JSON]),
                completedCourseLessonIds = prefs[Keys.COMPLETED_COURSE_LESSON_IDS].orEmpty(),
                unlockedBadgeDates = ExpansionJsonCodec.decodeLongMap(prefs[Keys.UNLOCKED_BADGE_DATES_JSON]),
                issuedCertificates = ExpansionJsonCodec.decodeCertificates(prefs[Keys.ISSUED_CERTIFICATES_JSON]),
                downloadedTextbookPaths = textbookPaths,
                academicExtras = ExpansionJsonCodec.decodeAcademicExtras(prefs[Keys.ACADEMIC_EXTRAS_JSON]),
                classHistory = ExpansionJsonCodec.decodeClassHistory(prefs[Keys.CLASS_HISTORY_JSON])
            )
        }

    val guestProfile: Flow<StudentProfile> = context.studentPrefsDataStore.data
        .map { prefs ->
            val cls = ClassLevel.fromCode(prefs[Keys.GUEST_SELECTED_CLASS])
            val grp = AcademicGroup.fromCode(prefs[Keys.GUEST_ACADEMIC_GROUP], cls)
            val localPhoto = prefs[Keys.LOCAL_PROFILE_PHOTO_PATH]
                ?.takeIf { it.isNotBlank() && File(it).exists() }
            StudentProfile(
                id = "guest",
                userId = "guest",
                displayName = prefs[Keys.GUEST_DISPLAY_NAME]?.takeIf { it.isNotBlank() } ?: "Guest Student",
                email = null,
                photoUrl = localPhoto,
                selectedClass = cls.code,
                academicGroup = grp.code,
                district = prefs[Keys.GUEST_DISTRICT] ?: "Larkana",
                dailyGoalMcqs = (prefs[Keys.GUEST_DAILY_GOAL_MCQS] ?: 20L).coerceIn(5L, 100L),
                streakDays = 1L,
                totalMcqsSolved = (prefs[Keys.GUEST_TOTAL_MCQS_SOLVED] ?: 0L).coerceAtLeast(0L),
                totalCorrectMcqs = (prefs[Keys.GUEST_TOTAL_CORRECT_MCQS] ?: 0L).coerceAtLeast(0L),
                totalTestsTaken = (prefs[Keys.GUEST_TOTAL_TESTS_TAKEN] ?: 0L).coerceAtLeast(0L)
            )
        }

    val guestAttempts: Flow<List<QuizAttempt>> = context.studentPrefsDataStore.data
        .map { prefs -> decodeGuestAttempts(prefs[Keys.GUEST_ATTEMPTS_JSON]) }

    val guestBookmarks: Flow<List<BookmarkItem>> = context.studentPrefsDataStore.data
        .map { prefs -> decodeGuestBookmarks(prefs[Keys.GUEST_BOOKMARKS_JSON]) }

    val guestTasks: Flow<List<ExamPrepTask>> = context.studentPrefsDataStore.data
        .map { prefs -> decodeGuestTasks(prefs[Keys.GUEST_TASKS_JSON]) }

    val guestTutorChats: Flow<List<TutorChatSession>> = context.studentPrefsDataStore.data
        .map { prefs -> decodeGuestTutorChats(prefs[Keys.GUEST_TUTOR_CHATS_JSON]) }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.studentPrefsDataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_ONBOARDING] = completed
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.studentPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setDailyReminderEnabled(enabled: Boolean) {
        context.studentPrefsDataStore.edit { prefs ->
            prefs[Keys.DAILY_REMINDER_ENABLED] = enabled
        }
    }

    suspend fun setPreferredLanguage(language: PreferredLanguage) {
        context.studentPrefsDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_LANGUAGE] = language.code
        }
    }

    suspend fun setPreferredVoiceGender(gender: VoiceGender) {
        context.studentPrefsDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_VOICE_GENDER] = gender.code
        }
    }

    private fun scopedAcademicExtrasKey(scopeKey: String?): Preferences.Key<String> {
        val safeUid = normalizeScope(scopeKey)
        return if (safeUid == null) {
            Keys.ACADEMIC_EXTRAS_JSON
        } else {
            stringPreferencesKey("academic_extras_json_$safeUid")
        }
    }

    private fun scopedClassHistoryKey(scopeKey: String?): Preferences.Key<String> {
        val safeUid = normalizeScope(scopeKey)
        return if (safeUid == null) {
            Keys.CLASS_HISTORY_JSON
        } else {
            stringPreferencesKey("class_history_json_$safeUid")
        }
    }

    fun observeAcademicExtras(scopeKey: String?): Flow<StudentAcademicExtras> {
        val key = scopedAcademicExtrasKey(scopeKey)
        return context.studentPrefsDataStore.data.map { prefs ->
            ExpansionJsonCodec.decodeAcademicExtras(prefs[key])
        }
    }

    suspend fun saveAcademicExtras(extras: StudentAcademicExtras, scopeKey: String? = null) {
        val sanitized = extras.copy(
            firstName = extras.firstName.trim().take(40),
            lastName = extras.lastName.trim().take(40),
            rollNumber = extras.rollNumber.trim().take(24),
            formNumber = extras.formNumber.trim().take(24),
            institution = extras.institution.trim().take(80)
        )
        val key = scopedAcademicExtrasKey(scopeKey)
        context.studentPrefsDataStore.edit { prefs ->
            prefs[key] = ExpansionJsonCodec.encodeAcademicExtras(sanitized)
            if (normalizeScope(scopeKey) != null) {
                prefs[Keys.ACADEMIC_EXTRAS_JSON] = ExpansionJsonCodec.encodeAcademicExtras(sanitized)
            }
        }
    }

    fun observeClassHistory(scopeKey: String?): Flow<List<ClassHistoryEntry>> {
        val key = scopedClassHistoryKey(scopeKey)
        return context.studentPrefsDataStore.data.map { prefs ->
            ExpansionJsonCodec.decodeClassHistory(prefs[key])
        }
    }

    suspend fun recordClassPromotion(entry: ClassHistoryEntry, scopeKey: String? = null) {
        val key = scopedClassHistoryKey(scopeKey)
        context.studentPrefsDataStore.edit { prefs ->
            val current = ExpansionJsonCodec.decodeClassHistory(prefs[key])
            val updated = (listOf(entry) + current).take(20)
            val encoded = ExpansionJsonCodec.encodeClassHistory(updated)
            prefs[key] = encoded
            if (normalizeScope(scopeKey) != null) {
                prefs[Keys.CLASS_HISTORY_JSON] = encoded
            }
        }
    }

    private fun normalizeScope(scopeKey: String?): String? =
        scopeKey?.trim()
            ?.replace(Regex("[^a-zA-Z0-9_\\-]"), "")
            ?.takeIf { it.isNotBlank() && it != "guest" }

    private fun scopedPhotoKey(scopeKey: String?): Preferences.Key<String> {
        val safeUid = normalizeScope(scopeKey)
        return if (safeUid == null) {
            Keys.LOCAL_PROFILE_PHOTO_PATH
        } else {
            stringPreferencesKey("local_profile_photo_path_$safeUid")
        }
    }

    private fun scopedAvatarDir(scopeKey: String?): File {
        val safeUid = normalizeScope(scopeKey)
        return if (safeUid == null) {
            File(context.filesDir, "avatars")
        } else {
            File(context.filesDir, "avatars/$safeUid")
        }
    }

    fun observeLocalProfilePhoto(scopeKey: String?): Flow<String?> {
        val key = scopedPhotoKey(scopeKey)
        return context.studentPrefsDataStore.data.map { prefs ->
            prefs[key]?.takeIf { it.isNotBlank() && File(it).exists() }
        }
    }

    suspend fun savePickedProfilePhoto(uri: Uri, scopeKey: String? = null): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val destDir = scopedAvatarDir(scopeKey).apply { mkdirs() }
                // Delete only files in this scope directory so other user subdirectories stay intact
                destDir.listFiles { file -> file.isFile }?.forEach { it.delete() }
                val destFile = File(destDir, "student_avatar_${System.currentTimeMillis()}.jpg")

                val optimizedBytes = LocalProfilePhotoHelper.prepareProfilePhotoBytes(context, uri).getOrNull()
                if (optimizedBytes != null && optimizedBytes.isNotEmpty()) {
                    destFile.writeBytes(optimizedBytes)
                } else {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    } ?: throw IllegalStateException("Could not read selected image.")
                }

                check(destFile.length() > 0L) { "Selected image file was empty." }
                val key = scopedPhotoKey(scopeKey)
                context.studentPrefsDataStore.edit { prefs ->
                    prefs[key] = destFile.absolutePath
                }
                destFile.absolutePath
            }
        }

    suspend fun clearLocalProfilePhoto(scopeKey: String? = null) {
        withContext(Dispatchers.IO) {
            scopedAvatarDir(scopeKey)
                .listFiles { file -> file.isFile }
                ?.forEach { it.delete() }
        }
        val key = scopedPhotoKey(scopeKey)
        context.studentPrefsDataStore.edit { prefs ->
            prefs.remove(key)
        }
    }

    suspend fun toggleChapterCompleted(chapterId: String): Boolean {
        var nowCompleted = false
        context.studentPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.COMPLETED_CHAPTER_IDS].orEmpty().toMutableSet()
            nowCompleted = if (chapterId in current) {
                current.remove(chapterId)
                false
            } else {
                current.add(chapterId)
                true
            }
            prefs[Keys.COMPLETED_CHAPTER_IDS] = current
        }
        return nowCompleted
    }

    suspend fun recordChapterStudy(
        subjectId: String,
        subjectName: String,
        chapterId: String,
        chapterTitle: String,
        classCode: String
    ) {
        context.studentPrefsDataStore.edit { prefs ->
            val currentRecent = prefs[Keys.RECENT_SUBJECT_IDS]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() && it != subjectId }
                .orEmpty()
            val updatedRecent = (listOf(subjectId) + currentRecent).take(8)
            prefs[Keys.RECENT_SUBJECT_IDS] = updatedRecent.joinToString(",")
            prefs[Keys.CONTINUE_LEARNING_JSON] = encodeContinueLearning(
                ContinueLearningRecord(
                    subjectId = subjectId,
                    subjectName = subjectName,
                    chapterId = chapterId,
                    chapterTitle = chapterTitle,
                    classCode = classCode,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun recordEnglishLesson(record: EnglishLessonRecord) {
        context.studentPrefsDataStore.edit { prefs ->
            val existing = decodeEnglishLessons(prefs[Keys.ENGLISH_LESSONS_JSON])
                .filterNot { it.id == record.id }
            val updated = (listOf(record) + existing).take(40)
            prefs[Keys.ENGLISH_LESSONS_JSON] = encodeEnglishLessons(updated)
        }
    }

    suspend fun saveQuestion(item: SavedQuestionItem) {
        context.studentPrefsDataStore.edit { prefs ->
            val existing = decodeSavedQuestions(prefs[Keys.SAVED_QUESTIONS_JSON])
                .filterNot {
                    it.id == item.id ||
                        it.question.equals(item.question, ignoreCase = true)
                }
            val updated = (listOf(item) + existing).take(100)
            prefs[Keys.SAVED_QUESTIONS_JSON] = encodeSavedQuestions(updated)
        }
    }

    suspend fun removeSavedQuestion(questionId: String) {
        context.studentPrefsDataStore.edit { prefs ->
            val updated = decodeSavedQuestions(prefs[Keys.SAVED_QUESTIONS_JSON])
                .filterNot { it.id == questionId }
            prefs[Keys.SAVED_QUESTIONS_JSON] = encodeSavedQuestions(updated)
        }
    }

    suspend fun saveResultAnalysis(record: ResultAnalysisRecord) {
        context.studentPrefsDataStore.edit { prefs ->
            val existing = ExpansionJsonCodec.decodeResultAnalyses(prefs[Keys.SAVED_ANALYSES_JSON])
                .filterNot { it.id == record.id }
            val updated = (listOf(record) + existing).take(30)
            prefs[Keys.SAVED_ANALYSES_JSON] = ExpansionJsonCodec.encodeResultAnalyses(updated)
        }
    }

    suspend fun deleteResultAnalysis(recordId: String) {
        context.studentPrefsDataStore.edit { prefs ->
            val updated = ExpansionJsonCodec.decodeResultAnalyses(prefs[Keys.SAVED_ANALYSES_JSON])
                .filterNot { it.id == recordId }
            prefs[Keys.SAVED_ANALYSES_JSON] = ExpansionJsonCodec.encodeResultAnalyses(updated)
        }
    }

    suspend fun toggleCourseLessonCompleted(lessonId: String): Boolean {
        var nowDone = false
        context.studentPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.COMPLETED_COURSE_LESSON_IDS].orEmpty().toMutableSet()
            nowDone = if (lessonId in current) {
                current.remove(lessonId)
                false
            } else {
                current.add(lessonId)
                true
            }
            prefs[Keys.COMPLETED_COURSE_LESSON_IDS] = current
        }
        return nowDone
    }

    suspend fun markCourseLessonCompleted(lessonId: String) {
        context.studentPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.COMPLETED_COURSE_LESSON_IDS].orEmpty().toMutableSet()
            if (current.add(lessonId)) {
                prefs[Keys.COMPLETED_COURSE_LESSON_IDS] = current
            }
        }
    }

    suspend fun recordUnlockedBadgeIds(badgeIds: List<String>) {
        if (badgeIds.isEmpty()) return
        context.studentPrefsDataStore.edit { prefs ->
            val current = ExpansionJsonCodec.decodeLongMap(prefs[Keys.UNLOCKED_BADGE_DATES_JSON]).toMutableMap()
            var changed = false
            val now = System.currentTimeMillis()
            badgeIds.forEach { id ->
                if (!current.containsKey(id)) {
                    current[id] = now
                    changed = true
                }
            }
            if (changed) {
                prefs[Keys.UNLOCKED_BADGE_DATES_JSON] = ExpansionJsonCodec.encodeLongMap(current)
            }
        }
    }

    suspend fun saveCertificate(certificate: CertificateRecord) {
        context.studentPrefsDataStore.edit { prefs ->
            val existing = ExpansionJsonCodec.decodeCertificates(prefs[Keys.ISSUED_CERTIFICATES_JSON])
                .filterNot { it.courseId == certificate.courseId }
            val updated = (listOf(certificate) + existing).take(40)
            prefs[Keys.ISSUED_CERTIFICATES_JSON] = ExpansionJsonCodec.encodeCertificates(updated)
        }
    }

    suspend fun saveTextbookLocalPdfPath(textbookId: String, absolutePath: String) {
        context.studentPrefsDataStore.edit { prefs ->
            val current = ExpansionJsonCodec.decodeStringMap(prefs[Keys.DOWNLOADED_TEXTBOOK_PATHS_JSON]).toMutableMap()
            current[textbookId] = absolutePath
            prefs[Keys.DOWNLOADED_TEXTBOOK_PATHS_JSON] = ExpansionJsonCodec.encodeStringMap(current)
        }
    }

    suspend fun clearTextbookLocalPdfPath(textbookId: String) {
        context.studentPrefsDataStore.edit { prefs ->
            val current = ExpansionJsonCodec.decodeStringMap(prefs[Keys.DOWNLOADED_TEXTBOOK_PATHS_JSON]).toMutableMap()
            current.remove(textbookId)
            prefs[Keys.DOWNLOADED_TEXTBOOK_PATHS_JSON] = ExpansionJsonCodec.encodeStringMap(current)
        }
    }

    suspend fun updateGuestClassAndGroup(classLevel: ClassLevel, group: AcademicGroup) {
        val validGroup = AcademicGroup.fromCode(group.code, classLevel)
        context.studentPrefsDataStore.edit { prefs ->
            prefs[Keys.GUEST_SELECTED_CLASS] = classLevel.code
            prefs[Keys.GUEST_ACADEMIC_GROUP] = validGroup.code
        }
    }

    suspend fun updateGuestProfileDetails(displayName: String, district: String, dailyGoalMcqs: Int) {
        val safeName = displayName.trim().take(80).ifBlank { "Guest Student" }
        val safeDistrict = district.trim().take(60).ifBlank { "Larkana" }
        val safeGoal = dailyGoalMcqs.coerceIn(5, 100).toLong()
        context.studentPrefsDataStore.edit { prefs ->
            prefs[Keys.GUEST_DISPLAY_NAME] = safeName
            prefs[Keys.GUEST_DISTRICT] = safeDistrict
            prefs[Keys.GUEST_DAILY_GOAL_MCQS] = safeGoal
        }
    }

    suspend fun recordGuestQuizTotals(score: Int, totalQuestions: Int) {
        val safeTotal = totalQuestions.coerceIn(1, 200).toLong()
        val safeScore = score.coerceIn(0, safeTotal.toInt()).toLong()
        context.studentPrefsDataStore.edit { prefs ->
            prefs[Keys.GUEST_TOTAL_MCQS_SOLVED] = (prefs[Keys.GUEST_TOTAL_MCQS_SOLVED] ?: 0L) + safeTotal
            prefs[Keys.GUEST_TOTAL_CORRECT_MCQS] = (prefs[Keys.GUEST_TOTAL_CORRECT_MCQS] ?: 0L) + safeScore
            prefs[Keys.GUEST_TOTAL_TESTS_TAKEN] = (prefs[Keys.GUEST_TOTAL_TESTS_TAKEN] ?: 0L) + 1L
        }
    }

    suspend fun saveGuestAttempt(attempt: QuizAttempt) {
        context.studentPrefsDataStore.edit { prefs ->
            val current = decodeGuestAttempts(prefs[Keys.GUEST_ATTEMPTS_JSON])
            val updated = (listOf(attempt) + current).take(50)
            prefs[Keys.GUEST_ATTEMPTS_JSON] = encodeGuestAttempts(updated)
        }
    }

    suspend fun saveGuestBookmarks(bookmarks: List<BookmarkItem>) {
        context.studentPrefsDataStore.edit { prefs ->
            prefs[Keys.GUEST_BOOKMARKS_JSON] = encodeGuestBookmarks(bookmarks.take(100))
        }
    }

    suspend fun saveGuestTasks(tasks: List<ExamPrepTask>) {
        context.studentPrefsDataStore.edit { prefs ->
            prefs[Keys.GUEST_TASKS_JSON] = encodeGuestTasks(tasks.take(100))
        }
    }

    suspend fun saveGuestTutorChats(chats: List<TutorChatSession>) {
        context.studentPrefsDataStore.edit { prefs ->
            prefs[Keys.GUEST_TUTOR_CHATS_JSON] = encodeGuestTutorChats(chats.take(40))
        }
    }

    private fun encodeContinueLearning(record: ContinueLearningRecord): String {
        return JSONObject().apply {
            put("subjectId", record.subjectId)
            put("subjectName", record.subjectName)
            put("chapterId", record.chapterId)
            put("chapterTitle", record.chapterTitle)
            put("classCode", record.classCode)
            put("updatedAtMs", record.updatedAtMs)
        }.toString()
    }

    private fun decodeContinueLearning(raw: String?): ContinueLearningRecord? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            ContinueLearningRecord(
                subjectId = obj.getString("subjectId"),
                subjectName = obj.getString("subjectName"),
                chapterId = obj.getString("chapterId"),
                chapterTitle = obj.getString("chapterTitle"),
                classCode = obj.optString("classCode", ClassLevel.CLASS_9.code),
                updatedAtMs = obj.optLong("updatedAtMs", 0L)
            )
        }.getOrNull()
    }

    private fun encodeEnglishLessons(list: List<EnglishLessonRecord>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("topic", item.topic)
                put("level", item.level)
                put("classCode", item.classCode)
                put("turnsCompleted", item.turnsCompleted)
                put("mistakesCorrected", item.mistakesCorrected)
                put("lastFeedbackSummary", item.lastFeedbackSummary)
                put("timestampMs", item.timestampMs)
            })
        }
        return arr.toString()
    }

    private fun decodeEnglishLessons(raw: String?): List<EnglishLessonRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                EnglishLessonRecord(
                    id = obj.getString("id"),
                    topic = obj.getString("topic"),
                    level = obj.getString("level"),
                    classCode = obj.optString("classCode", "9"),
                    turnsCompleted = obj.optInt("turnsCompleted", 0),
                    mistakesCorrected = obj.optInt("mistakesCorrected", 0),
                    lastFeedbackSummary = obj.optString("lastFeedbackSummary", ""),
                    timestampMs = obj.optLong("timestampMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeSavedQuestions(list: List<SavedQuestionItem>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("subjectId", item.subjectId)
                put("subjectName", item.subjectName)
                put("classCode", item.classCode)
                put("question", item.question)
                put("options", JSONArray(item.options))
                put("correctIndex", item.correctIndex)
                put("explanation", item.explanation)
                put("savedAtMs", item.savedAtMs)
            })
        }
        return arr.toString()
    }

    private fun decodeSavedQuestions(raw: String?): List<SavedQuestionItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val optsArr = obj.optJSONArray("options") ?: return@mapNotNull null
                val opts = (0 until optsArr.length()).map { optsArr.getString(it) }
                SavedQuestionItem(
                    id = obj.getString("id"),
                    subjectId = obj.optString("subjectId", ""),
                    subjectName = obj.optString("subjectName", ""),
                    classCode = obj.optString("classCode", "9"),
                    question = obj.getString("question"),
                    options = opts,
                    correctIndex = obj.optInt("correctIndex", 0),
                    explanation = obj.optString("explanation", ""),
                    savedAtMs = obj.optLong("savedAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeGuestAttempts(list: List<QuizAttempt>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("userId", item.userId)
                put("subjectId", item.subjectId)
                put("subjectName", item.subjectName)
                put("chapterTitle", item.chapterTitle)
                put("classLevel", item.classLevel)
                put("mode", item.mode)
                put("score", item.score)
                put("totalQuestions", item.totalQuestions)
                put("durationSeconds", item.durationSeconds)
                put("createdAtMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        return arr.toString()
    }

    private fun decodeGuestAttempts(raw: String?): List<QuizAttempt> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val ms = obj.optLong("createdAtMs", 0L)
                QuizAttempt(
                    id = obj.getString("id"),
                    userId = obj.optString("userId", "guest"),
                    subjectId = obj.optString("subjectId", "general"),
                    subjectName = obj.optString("subjectName", "Subject"),
                    chapterTitle = obj.optString("chapterTitle", "Practice"),
                    classLevel = obj.optString("classLevel", "9"),
                    mode = obj.optString("mode", "PRACTICE"),
                    score = obj.optLong("score", 0L),
                    totalQuestions = obj.optLong("totalQuestions", 1L),
                    durationSeconds = obj.optLong("durationSeconds", 0L),
                    createdAt = if (ms > 0L) Timestamp(Date(ms)) else null
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeGuestBookmarks(list: List<BookmarkItem>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("userId", item.userId)
                put("itemType", item.itemType)
                put("title", item.title)
                put("subtitle", item.subtitle)
                put("content", item.content)
                put("subjectId", item.subjectId)
                put("classLevel", item.classLevel)
                put("createdAtMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        return arr.toString()
    }

    private fun decodeGuestBookmarks(raw: String?): List<BookmarkItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val ms = obj.optLong("createdAtMs", 0L)
                BookmarkItem(
                    id = obj.getString("id"),
                    userId = obj.optString("userId", "guest"),
                    itemType = obj.optString("itemType", "NOTE"),
                    title = obj.getString("title"),
                    subtitle = obj.optString("subtitle", "BISE Larkana"),
                    content = obj.optString("content", ""),
                    subjectId = obj.optString("subjectId", "general"),
                    classLevel = obj.optString("classLevel", "9"),
                    createdAt = if (ms > 0L) Timestamp(Date(ms)) else null
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeGuestTasks(list: List<ExamPrepTask>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("userId", item.userId)
                put("title", item.title)
                put("subjectName", item.subjectName)
                put("classLevel", item.classLevel)
                put("done", item.done)
            })
        }
        return arr.toString()
    }

    private fun decodeGuestTasks(raw: String?): List<ExamPrepTask> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                ExamPrepTask(
                    id = obj.getString("id"),
                    userId = obj.optString("userId", "guest"),
                    title = obj.getString("title"),
                    subjectName = obj.optString("subjectName", "General"),
                    classLevel = obj.optString("classLevel", "9"),
                    done = obj.optBoolean("done", false)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeGuestTutorChats(list: List<TutorChatSession>): String {
        val arr = JSONArray()
        list.forEach { session ->
            val msgArr = JSONArray()
            session.messages.takeLast(80).forEach { msg ->
                msgArr.put(JSONObject().apply {
                    put("id", msg.id)
                    put("role", msg.role)
                    put("text", msg.text)
                    put("timestampMs", msg.timestampMs)
                    if (msg.attachmentUri.isNotBlank()) {
                        put("attachmentUri", msg.attachmentUri)
                    }
                })
            }
            arr.put(JSONObject().apply {
                put("id", session.id)
                put("userId", session.userId)
                put("title", session.title)
                put("subjectId", session.subjectId)
                put("subjectName", session.subjectName)
                put("preferredLanguage", session.preferredLanguage)
                put("preview", session.preview)
                put("messageCount", session.messageCount)
                put("messages", msgArr)
                put("createdAtMs", session.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                put("updatedAtMs", session.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        return arr.toString()
    }

    private fun decodeGuestTutorChats(raw: String?): List<TutorChatSession> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val msgsArr = obj.optJSONArray("messages")
                val messages = if (msgsArr != null) {
                    (0 until msgsArr.length()).mapNotNull { mIdx ->
                        val mObj = msgsArr.optJSONObject(mIdx) ?: return@mapNotNull null
                        TutorChatMessageRecord(
                            id = mObj.optString("id", ""),
                            role = mObj.optString("role", "user"),
                            text = mObj.optString("text", ""),
                            timestampMs = mObj.optLong("timestampMs", 0L),
                            attachmentUri = mObj.optString("attachmentUri", "")
                        )
                    }
                } else {
                    emptyList()
                }
                val createdMs = obj.optLong("createdAtMs", 0L)
                val updatedMs = obj.optLong("updatedAtMs", createdMs)
                TutorChatSession(
                    id = obj.getString("id"),
                    userId = obj.optString("userId", "guest"),
                    title = obj.optString("title", "AI Tutor Chat"),
                    subjectId = obj.optString("subjectId", ""),
                    subjectName = obj.optString("subjectName", ""),
                    preferredLanguage = obj.optString("preferredLanguage", PreferredLanguage.ENGLISH.code),
                    preview = obj.optString("preview", ""),
                    messageCount = obj.optLong("messageCount", messages.size.toLong()),
                    messages = messages,
                    createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else null,
                    updatedAt = if (updatedMs > 0L) Timestamp(Date(updatedMs)) else null
                )
            }.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
        }.getOrDefault(emptyList())
    }
}

package com.example.data.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.AcademicGroup
import com.example.data.model.BookmarkItem
import com.example.data.model.BookmarkType
import com.example.data.model.ClassLevel
import com.example.data.model.ExamPrepTask
import com.example.data.model.PreferredLanguage
import com.example.data.model.QuizAttempt
import com.example.data.model.QuizMode
import com.example.data.model.StudentProfile
import com.example.data.model.TutorChatMessageRecord
import com.example.data.model.TutorChatSession
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import java.util.UUID
import com.example.ui.auth.AdminAuthConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreStudentRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Student must be signed in before accessing Firestore.")
        }
        return uid
    }

    fun observeProfile(userId: String): Flow<StudentProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        StudentProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileInitialized(
        displayName: String?,
        email: String?,
        photoUrl: String?
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val safeName = displayName?.trim()?.take(80).takeIf { !it.isNullOrBlank() } ?: "BISE Student"
            val safeEmail = email?.trim()?.take(120)?.takeIf { it.isNotBlank() }
            val safePhoto = photoUrl?.trim()?.take(500)?.takeIf { it.isNotBlank() }
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "photoUrl" to safePhoto,
                    "selectedClass" to ClassLevel.CLASS_9.code,
                    "academicGroup" to AcademicGroup.SCIENCE_BIO.code,
                    "district" to "Larkana",
                    "dailyGoalMcqs" to 20L,
                    "streakDays" to 1L,
                    "totalMcqsSolved" to 0L,
                    "totalCorrectMcqs" to 0L,
                    "totalTestsTaken" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                runCatching {
                    docRef.set(payload).await()
                }.onFailure { setErr ->
                    Log.w("FirestoreStudentRepository", "Concurrent profile initialization set failed; applying update", setErr)
                    val fallbackUpdates = mapOf<String, Any?>(
                        "displayName" to safeName,
                        "email" to safeEmail,
                        "photoUrl" to safePhoto,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    docRef.update(fallbackUpdates).await()
                }
            } else {
                val existingName = snapshot.getString("displayName")?.trim().orEmpty()
                val existingEmail = snapshot.getString("email")?.trim().orEmpty()
                val existingPhoto = snapshot.getString("photoUrl")?.trim().orEmpty()
                val updates = mutableMapOf<String, Any>()
                if ((existingName.isBlank() || existingName == "BISE Student") && safeName != "BISE Student") {
                    updates["displayName"] = safeName
                }
                if (existingEmail.isBlank() && !safeEmail.isNullOrBlank()) {
                    updates["email"] = safeEmail
                }
                if (!safePhoto.isNullOrBlank() &&
                    (existingPhoto.isBlank() ||
                        (existingPhoto.startsWith("https://lh3.googleusercontent.com") && existingPhoto != safePhoto))
                ) {
                    updates["photoUrl"] = safePhoto
                }
                if (updates.isNotEmpty()) {
                    updates["updatedAt"] = FieldValue.serverTimestamp()
                    docRef.update(updates).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateStudentClassAndGroup(
        classLevel: ClassLevel,
        academicGroup: AcademicGroup
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val validGroup = AcademicGroup.fromCode(academicGroup.code, classLevel)
            docRef.update(
                mapOf(
                    "selectedClass" to classLevel.code,
                    "academicGroup" to validGroup.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateStudentProfileDetails(
        displayName: String,
        district: String,
        dailyGoalMcqs: Int
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().take(80)
            require(safeName.isNotBlank()) { "Name cannot be empty" }
            val safeDistrict = district.trim().take(60)
            val clampedGoal = dailyGoalMcqs.coerceIn(5, 100).toLong()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "displayName" to safeName,
                    "district" to safeDistrict,
                    "dailyGoalMcqs" to clampedGoal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePhotoUrl(
        photoUrl: String?,
        fallbackDisplayName: String? = null,
        fallbackEmail: String? = null
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val trimmedUrl = photoUrl?.trim()?.takeIf { it.isNotBlank() }
            if (trimmedUrl != null) {
                require(trimmedUrl.length <= StudentPhotoPaths.MAX_PHOTO_URL_LENGTH) {
                    "Profile photo URL exceeds maximum allowed length."
                }
            }
            val exists = docRef.get().await().exists()
            if (!exists) {
                ensureProfileInitialized(
                    displayName = fallbackDisplayName,
                    email = fallbackEmail,
                    photoUrl = trimmedUrl
                ).getOrThrow()
            } else {
                val updates = if (trimmedUrl != null) {
                    mapOf(
                        "photoUrl" to trimmedUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                } else {
                    mapOf(
                        "photoUrl" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchAllStudentProfilesForAdmin(limitCount: Long = 150L): Result<List<StudentProfile>> {
        val currentUser = auth.currentUser
        if (currentUser == null || !AdminAuthConfig.isAuthorizedAdmin(currentUser.email, currentUser.isEmailVerified)) {
            return Result.failure(
                SecurityException("Authorized verified administrator sign-in is required to review student profiles.")
            )
        }
        return try {
            val snapshot = db.collection("users")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(limitCount.coerceIn(1L, 300L))
                .get()
                .await()
            val profiles = snapshot.toObjects(
                StudentProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(profiles)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users")
            Result.failure(e)
        }
    }

    fun observeQuizAttempts(userId: String): Flow<List<QuizAttempt>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val colPath = "users/$uid/quizAttempts"
        emitAll(
            db.collection("users").document(uid).collection("quizAttempts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        QuizAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, colPath)
                    }
                    throw error
                }
        )
    }

    suspend fun recordQuizAttempt(
        subjectId: String,
        subjectName: String,
        chapterTitle: String,
        classLevel: ClassLevel,
        mode: QuizMode,
        score: Int,
        totalQuestions: Int,
        durationSeconds: Int
    ): Result<Unit> {
        var docPath = "users/unknown/quizAttempts"
        return try {
            val uid = requireUserId()
            val safeTotal = totalQuestions.coerceIn(1, 200)
            val safeScore = score.coerceIn(0, safeTotal)
            val safeDuration = durationSeconds.coerceIn(0, 14400)
            val attemptRef = db.collection("users").document(uid).collection("quizAttempts").document()
            docPath = attemptRef.path

            val payload = mapOf(
                "userId" to uid,
                "subjectId" to subjectId.trim().take(60).ifBlank { "general" },
                "subjectName" to subjectName.trim().take(80).ifBlank { "Subject" },
                "chapterTitle" to chapterTitle.trim().take(120).ifBlank { "Practice Quiz" },
                "classLevel" to classLevel.code,
                "mode" to mode.name,
                "score" to safeScore.toLong(),
                "totalQuestions" to safeTotal.toLong(),
                "durationSeconds" to safeDuration.toLong(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            attemptRef.set(payload).await()

            val userRef = db.collection("users").document(uid)
            userRef.update(
                mapOf(
                    "totalMcqsSolved" to FieldValue.increment(safeTotal.toLong()),
                    "totalCorrectMcqs" to FieldValue.increment(safeScore.toLong()),
                    "totalTestsTaken" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeBookmarks(userId: String): Flow<List<BookmarkItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val colPath = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BookmarkItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, colPath)
                    }
                    throw error
                }
        )
    }

    suspend fun addBookmark(
        type: BookmarkType,
        title: String,
        subtitle: String,
        content: String,
        subjectId: String,
        classLevel: ClassLevel
    ): Result<Unit> {
        var docPath = "users/unknown/bookmarks"
        return try {
            val uid = requireUserId()
            val bmRef = db.collection("users").document(uid).collection("bookmarks").document()
            docPath = bmRef.path
            val payload = mapOf(
                "userId" to uid,
                "itemType" to type.name,
                "title" to title.trim().take(140).ifBlank { "Saved Study Item" },
                "subtitle" to subtitle.trim().take(140).ifBlank { "BISE Larkana" },
                "content" to content.trim().take(5000).ifBlank { "Saved note" },
                "subjectId" to subjectId.trim().take(60).ifBlank { "general" },
                "classLevel" to classLevel.code,
                "createdAt" to FieldValue.serverTimestamp()
            )
            bmRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBookmark(bookmarkId: String): Result<Unit> {
        var docPath = "users/unknown/bookmarks/$bookmarkId"
        return try {
            val uid = requireUserId()
            require(bookmarkId.isNotBlank()) { "Bookmark ID cannot be blank" }
            val bmRef = db.collection("users").document(uid).collection("bookmarks").document(bookmarkId)
            docPath = bmRef.path
            bmRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeExamPrepTasks(userId: String): Flow<List<ExamPrepTask>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val colPath = "users/$uid/studyGoals"
        emitAll(
            db.collection("users").document(uid).collection("studyGoals")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExamPrepTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, colPath)
                    }
                    throw error
                }
        )
    }

    suspend fun addExamPrepTask(
        title: String,
        subjectName: String,
        classLevel: ClassLevel
    ): Result<Unit> {
        var docPath = "users/unknown/studyGoals"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().take(140)
            require(safeTitle.isNotBlank()) { "Revision task title cannot be blank" }
            val goalRef = db.collection("users").document(uid).collection("studyGoals").document()
            docPath = goalRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "subjectName" to subjectName.trim().take(80).ifBlank { "General" },
                "classLevel" to classLevel.code,
                "done" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            goalRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleExamPrepTask(taskId: String, done: Boolean): Result<Unit> {
        var docPath = "users/unknown/studyGoals/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID cannot be blank" }
            val goalRef = db.collection("users").document(uid).collection("studyGoals").document(taskId)
            docPath = goalRef.path
            goalRef.update(
                mapOf(
                    "done" to done,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExamPrepTask(taskId: String): Result<Unit> {
        var docPath = "users/unknown/studyGoals/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID cannot be blank" }
            val goalRef = db.collection("users").document(uid).collection("studyGoals").document(taskId)
            docPath = goalRef.path
            goalRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeTutorChats(userId: String): Flow<List<TutorChatSession>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val colPath = "users/$uid/tutorChats"
        emitAll(
            db.collection("users").document(uid).collection("tutorChats")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TutorChatSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, colPath)
                        throw error
                    }
                    // User signed out while listener was active; emit empty cleanly
                    emit(emptyList())
                }
        )
    }

    suspend fun saveTutorChat(session: TutorChatSession): Result<TutorChatSession> {
        var docPath = "users/unknown/tutorChats"
        return try {
            val uid = requireUserId()
            val safeId = session.id.trim()
                .takeIf { it.isNotBlank() && it.length <= 128 && it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
                ?: "chat_${UUID.randomUUID()}"
            val chatRef = db.collection("users").document(uid).collection("tutorChats").document(safeId)
            docPath = chatRef.path

            val safeTitle = session.title.trim().take(120).ifBlank { "AI Tutor Chat" }
            val safeSubjectId = session.subjectId.trim().take(60)
            val safeSubjectName = session.subjectName.trim().take(80)
            val safeLang = PreferredLanguage.fromCode(session.preferredLanguage).code
            val safePreview = session.preview.trim().take(200)
            val trimmedMessages = session.messages.takeLast(80).map { msg ->
                TutorChatMessageRecord(
                    id = msg.id.trim().take(80).ifBlank { UUID.randomUUID().toString() },
                    role = if (msg.role == "user") "user" else "assistant",
                    text = msg.text.take(12_000),
                    timestampMs = msg.timestampMs.coerceAtLeast(0L),
                    attachmentUri = msg.attachmentUri.trim().take(300)
                )
            }
            val messageMaps = trimmedMessages.map { msg ->
                buildMap<String, Any> {
                    put("id", msg.id)
                    put("role", msg.role)
                    put("text", msg.text)
                    put("timestampMs", msg.timestampMs)
                    if (msg.attachmentUri.isNotBlank()) {
                        put("attachmentUri", msg.attachmentUri)
                    }
                }
            }

            val exists = chatRef.get().await().exists()
            if (exists) {
                chatRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "subjectId" to safeSubjectId,
                        "subjectName" to safeSubjectName,
                        "preferredLanguage" to safeLang,
                        "preview" to safePreview,
                        "messageCount" to trimmedMessages.size.toLong(),
                        "messages" to messageMaps,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                chatRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "subjectId" to safeSubjectId,
                        "subjectName" to safeSubjectName,
                        "preferredLanguage" to safeLang,
                        "preview" to safePreview,
                        "messageCount" to trimmedMessages.size.toLong(),
                        "messages" to messageMaps,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(
                session.copy(
                    id = safeId,
                    userId = uid,
                    title = safeTitle,
                    subjectId = safeSubjectId,
                    subjectName = safeSubjectName,
                    preferredLanguage = safeLang,
                    preview = safePreview,
                    messageCount = trimmedMessages.size.toLong(),
                    messages = trimmedMessages
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun renameTutorChat(chatId: String, newTitle: String): Result<Unit> {
        var docPath = "users/unknown/tutorChats/$chatId"
        return try {
            val uid = requireUserId()
            require(chatId.isNotBlank()) { "Chat ID cannot be blank" }
            val safeTitle = newTitle.trim().take(120)
            require(safeTitle.isNotBlank()) { "Chat title cannot be blank" }
            val chatRef = db.collection("users").document(uid).collection("tutorChats").document(chatId)
            docPath = chatRef.path
            chatRef.update(
                mapOf(
                    "title" to safeTitle,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTutorChat(chatId: String): Result<Unit> {
        var docPath = "users/unknown/tutorChats/$chatId"
        return try {
            val uid = requireUserId()
            require(chatId.isNotBlank()) { "Chat ID cannot be blank" }
            val chatRef = db.collection("users").document(uid).collection("tutorChats").document(chatId)
            docPath = chatRef.path
            chatRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAllTutorChats(): Result<Unit> {
        var colPath = "users/unknown/tutorChats"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("tutorChats")
            colPath = colRef.path
            val snapshot = colRef.get().await()
            snapshot.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colPath)
            Result.failure(e)
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.FirestoreStudentRepository
import com.example.data.model.AcademicGroup
import com.example.data.model.ClassLevel
import com.example.data.model.StudentProfile
import com.example.ui.auth.AdminAuthConfig
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LarkanaTopBar
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.StudentAvatar
import com.example.ui.components.StudyCard3D
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AdminPanelScreen(
    repository: FirestoreStudentRepository,
    adminEmail: String?,
    isEmailVerified: Boolean,
    onBack: () -> Unit
) {
    val isAuthorized = AdminAuthConfig.isAuthorizedAdmin(adminEmail, isEmailVerified)
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(isAuthorized) }
    var students by remember { mutableStateOf<List<StudentProfile>>(emptyList()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isPermissionDenied by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedClassFilter by remember { mutableStateOf<String?>(null) }
    var inspectingStudent by remember { mutableStateOf<StudentProfile?>(null) }

    fun loadStudents() {
        if (!isAuthorized) return
        scope.launch {
            isLoading = true
            errorMessage = null
            isPermissionDenied = false
            val res = repository.fetchAllStudentProfilesForAdmin()
            isLoading = false
            res.onSuccess { list ->
                students = list
            }.onFailure { err ->
                val firestoreErr = generateSequence(err) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    isPermissionDenied = true
                    errorMessage =
                        "Firestore rules on the server currently deny listing all student profiles. Add admin read permission for ${AdminAuthConfig.AUTHORIZED_ADMIN_EMAIL} in Firebase Console."
                } else {
                    errorMessage = err.message ?: "Failed to load student profiles."
                }
            }
        }
    }

    LaunchedEffect(isAuthorized) {
        if (isAuthorized) {
            loadStudents()
        }
    }

    Scaffold(
        topBar = {
            LarkanaTopBar(
                title = "Admin Review Panel",
                subtitle = if (isAuthorized) "Authorized: ${adminEmail.orEmpty()}" else "Restricted Access",
                onBackClick = onBack,
                actions = {
                    if (isAuthorized) {
                        IconButton(
                            onClick = { loadStudents() },
                            modifier = Modifier.testTag("admin_refresh_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh student list")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (!isAuthorized) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        icon = Icons.Filled.Lock,
                        title = "Authorized Owner Access Only",
                        subtitle = "Sign in with a verified administrator account to review student profiles.",
                        modifier = Modifier.widthIn(max = 520.dp).testTag("admin_unauthorized_card")
                    )
                }
                return@Box
            }

            val filtered = remember(students, searchQuery, selectedClassFilter) {
                val query = searchQuery.trim().lowercase()
                students.filter { student ->
                    val matchesClass = selectedClassFilter == null || student.selectedClass == selectedClassFilter
                    val matchesQuery = query.isEmpty() ||
                        student.displayName.lowercase().contains(query) ||
                        student.email.orEmpty().lowercase().contains(query) ||
                        student.district.orEmpty().lowercase().contains(query) ||
                        student.userId.lowercase().contains(query)
                    matchesClass && matchesQuery
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    StudyCard3D(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth().testTag("admin_privacy_notice_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PrivacyTip,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Privacy & Visual Review Guidelines",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Student profile records and any available Google profile photos are private and shown read-only to the authorized administrator. A profile photo alone does not prove a student's identity, and no facial recognition or biometric checks are used.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item {
                    val withPhoto = students.count { !it.photoUrl.isNullOrBlank() }
                    val withoutPhoto = students.size - withPhoto
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AdminStatPill(
                            value = "${students.size}",
                            label = "Students",
                            modifier = Modifier.weight(1f)
                        )
                        AdminStatPill(
                            value = "$withPhoto",
                            label = "With Photo",
                            modifier = Modifier.weight(1f)
                        )
                        AdminStatPill(
                            value = "$withoutPhoto",
                            label = "Default Avatar",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search name, email, or district") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("admin_search_input")
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedClassFilter == null,
                                    onClick = { selectedClassFilter = null },
                                    label = { Text("All Classes") }
                                )
                            }
                            items(ClassLevel.entries, key = { it.code }) { cls ->
                                FilterChip(
                                    selected = selectedClassFilter == cls.code,
                                    onClick = {
                                        selectedClassFilter = if (selectedClassFilter == cls.code) null else cls.code
                                    },
                                    label = { Text(cls.title) }
                                )
                            }
                        }
                    }
                }

                when {
                    isLoading -> {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().height(220.dp)) {
                                LoadingStateBox("Loading student profiles...")
                            }
                        }
                    }
                    errorMessage != null -> {
                        item {
                            StudyCard3D(
                                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth().testTag("admin_error_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = if (isPermissionDenied) {
                                            "Firestore Console Admin Rule Required"
                                        } else {
                                            "Unable to Load Student Directory"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedButton(
                                        onClick = { loadStudents() },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }
                    filtered.isEmpty() -> {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.AdminPanelSettings,
                                title = "No Matching Student Profiles",
                                subtitle = if (students.isEmpty()) {
                                    "No student records have been synced yet."
                                } else {
                                    "Try clearing your search or class filter."
                                }
                            )
                        }
                    }
                    else -> {
                        items(filtered, key = { it.userId.ifBlank { it.id } }) { student ->
                            AdminStudentRowCard(
                                student = student,
                                onClick = { inspectingStudent = student }
                            )
                        }
                    }
                }
            }
        }
    }

    inspectingStudent?.let { student ->
        AdminStudentDetailDialog(
            student = student,
            onDismiss = { inspectingStudent = null }
        )
    }
}

@Composable
private fun AdminStatPill(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AdminStudentRowCard(
    student: StudentProfile,
    onClick: () -> Unit
) {
    val cls = ClassLevel.fromCode(student.selectedClass)
    val grp = AcademicGroup.fromCode(student.academicGroup, cls)
    val hasPhoto = !student.photoUrl.isNullOrBlank()

    StudyCard3D(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_student_card_${student.userId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudentAvatar(
                photoUrl = student.photoUrl,
                displayName = student.displayName.ifBlank { "BISE Student" },
                size = 56.dp
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = student.displayName.ifBlank { "BISE Student" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = student.email?.takeIf { it.isNotBlank() } ?: "Email not recorded",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${cls.title} • ${grp.title} • ${student.district?.ifBlank { "Larkana" } ?: "Larkana"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = if (hasPhoto) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = CircleShape
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (hasPhoto) Icons.Filled.CheckCircle else Icons.Filled.NoPhotography,
                                contentDescription = null,
                                tint = if (hasPhoto) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (hasPhoto) "Google Photo" else "Default Avatar",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasPhoto) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "${student.totalMcqsSolved} MCQs • ${student.totalTestsTaken} Tests",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminStudentDetailDialog(
    student: StudentProfile,
    onDismiss: () -> Unit
) {
    val cls = ClassLevel.fromCode(student.selectedClass)
    val grp = AcademicGroup.fromCode(student.academicGroup, cls)
    val accuracyPercent = if (student.totalMcqsSolved > 0) {
        ((student.totalCorrectMcqs * 100L) / student.totalMcqsSolved).toInt()
    } else 0
    val updatedLabel = remember(student.updatedAt) {
        student.updatedAt?.toDate()?.let { date ->
            SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault()).format(date)
        } ?: "Unknown"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Student Profile Review",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudentAvatar(
                    photoUrl = student.photoUrl,
                    displayName = student.displayName.ifBlank { "BISE Student" },
                    size = 112.dp
                )
                Text(
                    text = student.displayName.ifBlank { "BISE Student" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (!student.email.isNullOrBlank()) {
                    Text(
                        text = student.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        AdminDetailRow("Class", "${cls.title} (${cls.subtitle})")
                        AdminDetailRow("Group", grp.title)
                        AdminDetailRow("District", student.district?.ifBlank { "Larkana" } ?: "Larkana")
                        AdminDetailRow("Daily Goal", "${student.dailyGoalMcqs} MCQs/day")
                        AdminDetailRow("Performance", "${student.totalMcqsSolved} MCQs • $accuracyPercent% accuracy")
                        AdminDetailRow("Tests Taken", "${student.totalTestsTaken}")
                        AdminDetailRow("Last Active", updatedLabel)
                        AdminDetailRow("Account ID", student.userId.take(18) + if (student.userId.length > 18) "..." else "")
                    }
                }
                Text(
                    text = "Visual review only: profile photo does not prove identity.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun AdminDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AcademicGroup
import com.example.data.model.ClassLevel
import com.example.data.model.StudentAcademicExtras

/**
 * Circular student avatar with a polished bottom-right camera/edit overlay badge.
 * Uses a minimum 48.dp touch target for accessibility.
 */
@Composable
fun AvatarWithEditOverlay(
    photoUrl: String?,
    displayName: String,
    isUpdating: Boolean,
    enabled: Boolean = true,
    size: Dp = 84.dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size + 6.dp)
            .semantics { contentDescription = "Profile photo for $displayName" },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .border(
                    width = 2.5.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.secondary
                        )
                    ),
                    shape = CircleShape
                )
                .clickable(enabled = enabled && !isUpdating, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            StudentAvatar(
                photoUrl = photoUrl,
                displayName = displayName,
                size = size - 5.dp,
                modifier = Modifier.testTag("profile_student_avatar")
            )
            if (isUpdating) {
                Box(
                    modifier = Modifier
                        .size(size)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // Bottom-right camera/edit overlay badge with accessible 48.dp touch target
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(enabled = enabled && !isUpdating, onClick = onClick)
                .testTag("profile_change_photo_button"),
            contentAlignment = Alignment.BottomEnd
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface),
                shadowElevation = 4.dp,
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.PhotoCamera,
                        contentDescription = "Change profile photo",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Splits a full Google display name into editable (firstName, lastName) parts.
 */
fun splitStudentName(fullName: String): Pair<String, String> {
    val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "" to ""
        parts.size == 1 -> parts[0] to ""
        else -> parts.first() to parts.drop(1).joinToString(" ")
    }
}

fun nextClassLevelOrNull(current: ClassLevel): ClassLevel? = when (current) {
    ClassLevel.CLASS_9 -> ClassLevel.CLASS_10
    ClassLevel.CLASS_10 -> ClassLevel.CLASS_11
    ClassLevel.CLASS_11 -> ClassLevel.CLASS_12
    ClassLevel.CLASS_12 -> null
}

/**
 * Explicit student confirmation dialog for promoting to the next class.
 * Never auto-promotes and always preserves prior progress.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PromoteClassConfirmationDialog(
    currentClass: ClassLevel,
    currentGroup: AcademicGroup,
    onConfirmPromotion: (targetClass: ClassLevel, targetGroup: AcademicGroup) -> Unit,
    onDismiss: () -> Unit
) {
    val targetClass = nextClassLevelOrNull(currentClass) ?: return
    val availableGroups = remember(targetClass) { AcademicGroup.availableFor(targetClass) }
    var selectedGroup by remember(targetClass, currentGroup) {
        mutableStateOf(AcademicGroup.fromCode(currentGroup.code, targetClass))
    }
    var confirmedCompletion by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.ArrowUpward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Promote to ${targetClass.title}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Move from ${currentClass.title} to ${targetClass.title} (${targetClass.subtitle}). All previous quiz attempts, bookmarks, certificates, and completed chapters stay safely saved in your history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Select ${targetClass.title} Academic Group:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableGroups.forEach { grp ->
                        FilterChip(
                            selected = selectedGroup == grp,
                            onClick = { selectedGroup = grp },
                            label = { Text(grp.title) },
                            modifier = Modifier.testTag("promote_group_${grp.code.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f))
                        .clickable { confirmedCompletion = !confirmedCompletion }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = confirmedCompletion,
                        onCheckedChange = { confirmedCompletion = it },
                        modifier = Modifier.testTag("promote_confirm_checkbox")
                    )
                    Text(
                        text = "I confirm I have completed ${currentClass.title} and want to promote to ${targetClass.title}.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmPromotion(targetClass, selectedGroup) },
                enabled = confirmedCompletion,
                modifier = Modifier.testTag("promote_confirm_button")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Confirm Promotion")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Post-sign-in / editable academic onboarding dialog.
 * Collects First Name, Last Name, Class (9–12), Academic Group, and optional Roll/Form Number.
 * Explicitly does NOT collect CNIC.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AcademicOnboardingDialog(
    initialFullName: String,
    initialExtras: StudentAcademicExtras,
    initialClass: ClassLevel,
    initialGroup: AcademicGroup,
    isFirstTimeAfterSignIn: Boolean,
    onSave: (extras: StudentAcademicExtras, classLevel: ClassLevel, group: AcademicGroup) -> Unit,
    onDismiss: () -> Unit
) {
    val split = remember(initialFullName) { splitStudentName(initialFullName) }
    var firstName by remember(initialExtras, split) {
        mutableStateOf(initialExtras.firstName.ifBlank { split.first })
    }
    var lastName by remember(initialExtras, split) {
        mutableStateOf(initialExtras.lastName.ifBlank { split.second })
    }
    var rollNumber by remember(initialExtras) { mutableStateOf(initialExtras.rollNumber) }
    var formNumber by remember(initialExtras) { mutableStateOf(initialExtras.formNumber) }
    var institution by remember(initialExtras) { mutableStateOf(initialExtras.institution) }
    var selectedClass by remember(initialClass) { mutableStateOf(initialClass) }
    var selectedGroup by remember(initialClass, initialGroup) {
        mutableStateOf(AcademicGroup.fromCode(initialGroup.code, initialClass))
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = 680.dp)
                .testTag("academic_onboarding_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.School,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFirstTimeAfterSignIn) "Complete Student Profile" else "Edit Academic Profile",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Confirm your name, class & group (you can edit anytime).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = firstName,
                        onValueChange = {
                            firstName = it
                            validationError = null
                        },
                        label = { Text("First Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_first_name_input")
                    )
                    OutlinedTextField(
                        value = lastName,
                        onValueChange = { lastName = it },
                        label = { Text("Last Name") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_last_name_input")
                    )
                }

                Text(
                    text = "Current Board Class",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ClassLevel.entries.forEach { level ->
                        FilterChip(
                            selected = selectedClass == level,
                            onClick = {
                                selectedClass = level
                                selectedGroup = AcademicGroup.fromCode(selectedGroup.code, level)
                            },
                            label = { Text(level.title) },
                            modifier = Modifier.testTag("onboarding_class_${level.code}")
                        )
                    }
                }

                Text(
                    text = "Academic Group",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AcademicGroup.availableFor(selectedClass).forEach { grp ->
                        FilterChip(
                            selected = selectedGroup == grp,
                            onClick = { selectedGroup = grp },
                            label = { Text(grp.title) },
                            modifier = Modifier.testTag("onboarding_group_${grp.code.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = rollNumber,
                        onValueChange = { rollNumber = it },
                        label = { Text("Roll No (Optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_roll_input")
                    )
                    OutlinedTextField(
                        value = formNumber,
                        onValueChange = { formNumber = it },
                        label = { Text("Form No (Optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_form_input")
                    )
                }

                OutlinedTextField(
                    value = institution,
                    onValueChange = { institution = it },
                    label = { Text("School / College (Optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_institution_input")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Privacy-first: We never collect CNIC numbers.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isFirstTimeAfterSignIn) "Later" else "Cancel")
                    }
                    Button(
                        onClick = {
                            if (firstName.trim().length < 2) {
                                validationError = "Please enter your first name."
                                return@Button
                            }
                            onSave(
                                StudentAcademicExtras(
                                    firstName = firstName.trim(),
                                    lastName = lastName.trim(),
                                    rollNumber = rollNumber.trim(),
                                    formNumber = formNumber.trim(),
                                    institution = institution.trim(),
                                    onboardingCompleted = true
                                ),
                                selectedClass,
                                selectedGroup
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_save_button")
                    ) {
                        Text("Save Details")
                    }
                }
            }
        }
    }
}

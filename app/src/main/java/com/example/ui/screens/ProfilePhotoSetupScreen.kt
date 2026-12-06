package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.SubcomposeAsyncImage
import com.example.data.firebase.LocalProfilePhotoHelper
import com.example.data.preferences.UserPreferencesRepository
import com.example.ui.theme.BrandOrangeLight
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.DarkTextSecondary
import com.example.ui.theme.ErrorRedDark
import com.example.ui.theme.FreshGreenLight
import kotlinx.coroutines.launch

class ProfilePhotoPickerController(
    private val context: Context,
    private val launchGallery: () -> Unit,
    private val launchCameraWithPermissionCheck: () -> Unit
) {
    fun pickFromGallery() = launchGallery()
    fun captureFromCamera() = launchCameraWithPermissionCheck()
}

@Composable
fun rememberProfilePhotoPickerController(
    onImageSelected: (Uri) -> Unit,
    onError: (String) -> Unit
): ProfilePhotoPickerController {
    val context = LocalContext.current
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImageSelected(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (saved && uri != null) {
            onImageSelected(uri)
        }
    }

    fun startCameraCapture() {
        LocalProfilePhotoHelper.createCameraTempUri(context)
            .onSuccess { tempUri ->
                pendingCameraUri = tempUri
                cameraLauncher.launch(tempUri)
            }
            .onFailure { err ->
                onError(err.message ?: "Camera is unavailable on this device. Please choose a photo from Gallery.")
            }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startCameraCapture()
        } else {
            onError("Camera permission denied. Allow Camera in Settings or choose a photo from Gallery.")
        }
    }

    return remember(context) {
        ProfilePhotoPickerController(
            context = context,
            launchGallery = {
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            launchCameraWithPermissionCheck = {
                val hasCamera = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
                if (!hasCamera) {
                    onError("No camera detected on this device. Please choose a photo from Gallery.")
                } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    startCameraCapture()
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            }
        )
    }
}

@Composable
fun PhotoSourceChoiceDialog(
    hasExistingPhoto: Boolean,
    onDismiss: () -> Unit,
    onChooseCamera: () -> Unit,
    onChooseGallery: () -> Unit,
    onRemovePhoto: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (hasExistingPhoto) "Update Profile Photo" else "Add Profile Photo",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose a photo from Camera or Gallery for your optional device-only profile preview.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        onDismiss()
                        onChooseCamera()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("photo_dialog_camera_button")
                ) {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Take Photo with Camera")
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onChooseGallery()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("photo_dialog_gallery_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Choose from Gallery")
                }
                if (hasExistingPhoto) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onRemovePhoto()
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("photo_dialog_remove_button")
                    ) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Remove Current Photo", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ProfilePhotoSetupScreen(
    studentName: String,
    studentEmail: String?,
    initialPhotoUrl: String?,
    userId: String,
    preferencesRepo: UserPreferencesRepository,
    onCompleted: (savedLocalPath: String?, removedExistingPhoto: Boolean) -> Unit,
    onSkip: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var stagedLocalUri by remember { mutableStateOf<Uri?>(null) }
    var activeCloudUrl by remember(initialPhotoUrl) { mutableStateOf(initialPhotoUrl) }
    var removedByUser by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = !isProcessing) {
        onSkip()
    }

    val pickerController = rememberProfilePhotoPickerController(
        onImageSelected = { uri ->
            stagedLocalUri = uri
            removedByUser = false
            errorMessage = null
            successMessage = "Preview ready. Tap Save Preview & Continue to keep it on this device."
        },
        onError = { msg ->
            errorMessage = msg
        }
    )

    val previewModel: Any? = when {
        removedByUser -> null
        stagedLocalUri != null -> stagedLocalUri
        !activeCloudUrl.isNullOrBlank() -> activeCloudUrl
        else -> null
    }
    val hasAnyPhoto = previewModel != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF090E1A),
                        DarkBackground,
                        Color(0xFF0F172A)
                    )
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = FreshGreenLight.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, FreshGreenLight.copy(alpha = 0.35f)),
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = FreshGreenLight,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (!initialPhotoUrl.isNullOrBlank()) "Google Profile Photo" else "Optional Device Preview",
                            style = MaterialTheme.typography.labelMedium,
                            color = FreshGreenLight,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                TextButton(
                    onClick = onSkip,
                    enabled = !isProcessing,
                    modifier = Modifier.testTag("photo_setup_skip_top_button")
                ) {
                    Text("Skip for now", color = DarkTextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = if (!initialPhotoUrl.isNullOrBlank()) "Your Profile Photo" else "Optional Profile Photo",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = DarkTextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (!initialPhotoUrl.isNullOrBlank()) {
                    "Welcome, ${studentName.ifBlank { "Student" }}! Your Google account photo is shown automatically. Keep it, choose a device-only preview, or skip."
                } else {
                    "Welcome, ${studentName.ifBlank { "Student" }}! Choose an optional device-only profile photo preview, or skip for now to use your default avatar."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = DarkTextSecondary,
                textAlign = TextAlign.Center
            )
            if (!studentEmail.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = studentEmail,
                    style = MaterialTheme.typography.labelMedium,
                    color = BrandOrangeLight
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                border = BorderStroke(1.dp, DarkOutline.copy(alpha = 0.85f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(164.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        BrandOrangeLight.copy(alpha = 0.28f),
                                        FreshGreenLight.copy(alpha = 0.24f)
                                    )
                                )
                            )
                            .border(2.5.dp, BrandOrangeLight.copy(alpha = 0.7f), CircleShape)
                            .testTag("photo_setup_preview_box")
                    ) {
                        if (previewModel != null) {
                            SubcomposeAsyncImage(
                                model = previewModel,
                                contentDescription = "Selected profile photo preview",
                                contentScale = ContentScale.Crop,
                                loading = {
                                    CircularProgressIndicator(color = BrandOrangeLight)
                                },
                                error = {
                                    DefaultDarkPhotoPlaceholder(studentName = studentName)
                                },
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            DefaultDarkPhotoPlaceholder(studentName = studentName)
                        }

                        if (isProcessing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = BrandOrangeLight)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pickerController.captureFromCamera() },
                            enabled = !isProcessing,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BrandOrangeLight.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandOrangeLight),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("photo_setup_camera_button")
                        ) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (hasAnyPhoto) "Retake" else "Camera", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { pickerController.pickFromGallery() },
                            enabled = !isProcessing,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, DarkOutline),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkTextPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("photo_setup_gallery_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (hasAnyPhoto) "Change" else "Gallery", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    AnimatedVisibility(visible = hasAnyPhoto && !isProcessing) {
                        TextButton(
                            onClick = {
                                stagedLocalUri = null
                                activeCloudUrl = null
                                removedByUser = true
                                errorMessage = null
                                successMessage = null
                            },
                            modifier = Modifier.testTag("photo_setup_remove_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = ErrorRedDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Remove Selected Photo", color = ErrorRedDark)
                        }
                    }

                    AnimatedVisibility(
                        visible = !errorMessage.isNullOrBlank(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            color = ErrorRedDark.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ErrorRedDark.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("photo_setup_error_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = ErrorRedDark)
                                Text(errorMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = ErrorRedDark)
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = !successMessage.isNullOrBlank() && errorMessage.isNullOrBlank(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            color = FreshGreenLight.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, FreshGreenLight.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("photo_setup_success_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = FreshGreenLight)
                                Text(successMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = FreshGreenLight)
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (isProcessing) return@Button
                            errorMessage = null
                            val localUri = stagedLocalUri
                            scope.launch {
                                when {
                                    localUri != null -> {
                                        isProcessing = true
                                        val res = preferencesRepo.savePickedProfilePhoto(localUri, userId)
                                        isProcessing = false
                                        res.onSuccess { savedPath ->
                                            onCompleted(savedPath, false)
                                        }.onFailure { err ->
                                            errorMessage = err.message ?: "Could not save local photo preview."
                                        }
                                    }
                                    removedByUser -> {
                                        isProcessing = true
                                        preferencesRepo.clearLocalProfilePhoto(userId)
                                        isProcessing = false
                                        onCompleted(null, !initialPhotoUrl.isNullOrBlank())
                                    }
                                    !activeCloudUrl.isNullOrBlank() -> {
                                        onCompleted(null, false)
                                    }
                                    else -> {
                                        onSkip()
                                    }
                                }
                            }
                        },
                        enabled = !isProcessing,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandOrangeLight,
                            contentColor = Color(0xFF1E0B03)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("photo_setup_save_continue_button")
                    ) {
                        val label = when {
                            isProcessing -> "Saving Preview..."
                            stagedLocalUri != null -> "Save Preview & Continue"
                            !activeCloudUrl.isNullOrBlank() && !removedByUser -> "Keep Photo & Continue"
                            else -> "Continue Without Photo"
                        }
                        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onSkip,
                        enabled = !isProcessing,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, DarkOutline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkTextSecondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("photo_setup_skip_button")
                    ) {
                        Text("Skip for now")
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Device-only preview: photos picked here stay saved privately on this device (no cloud upload required). Google Sign-In automatically shows your Google profile photo.",
                style = MaterialTheme.typography.bodySmall,
                color = DarkTextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DefaultDarkPhotoPlaceholder(studentName: String) {
    val initial = studentName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S"
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkSurfaceVariant),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Person,
            contentDescription = "Default student avatar",
            tint = BrandOrangeLight,
            modifier = Modifier.size(56.dp)
        )
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = DarkTextPrimary
        )
    }
}

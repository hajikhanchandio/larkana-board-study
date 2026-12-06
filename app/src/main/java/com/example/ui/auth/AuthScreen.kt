package com.example.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.example.R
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

enum class AuthModeTab {
    LOGIN,
    SIGN_UP
}

@Composable
fun AuthScreen(
    initialMode: AuthModeTab = AuthModeTab.LOGIN,
    onAuthSuccess: (isNewRegistration: Boolean, fullName: String?) -> Unit,
    onContinueAsGuest: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null
) {
    val scrollState = rememberScrollState()
    val scrollScope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF090E1A),
                        DarkBackground,
                        Color(0xFF0E172A)
                    )
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (onBack != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("auth_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = DarkTextPrimary
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = DarkSurfaceVariant,
                border = BorderStroke(1.dp, BrandOrangeLight.copy(alpha = 0.45f)),
                shadowElevation = 12.dp,
                modifier = Modifier.size(84.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_larkana_emblem),
                    contentDescription = "Larkana Board Study Emblem",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Larkana Board Study",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = DarkTextPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Surface(
                color = BrandOrangeLight.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, BrandOrangeLight.copy(alpha = 0.35f)),
                shape = CircleShape
            ) {
                Text(
                    text = "BISE Larkana • Student Cloud Account",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrandOrangeLight,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            DarkAuthCard(
                initialMode = initialMode,
                onAuthSuccess = onAuthSuccess,
                onContinueAsGuest = onContinueAsGuest,
                onErrorDisplayed = {
                    scrollScope.launch { scrollState.animateScrollTo(0) }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
fun DarkAuthCard(
    initialMode: AuthModeTab = AuthModeTab.LOGIN,
    onAuthSuccess: (isNewRegistration: Boolean, fullName: String?) -> Unit,
    onContinueAsGuest: (() -> Unit)? = null,
    onErrorDisplayed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val composeScope = rememberCoroutineScope()
    val authScope = (context.findActivity() as? LifecycleOwner)?.lifecycleScope ?: composeScope
    var activeTab by remember(initialMode) { mutableStateOf(initialMode) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrBlank()) {
            onErrorDisplayed()
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = DarkTextPrimary,
        unfocusedTextColor = DarkTextPrimary,
        focusedBorderColor = BrandOrangeLight,
        unfocusedBorderColor = DarkOutline,
        focusedLabelColor = BrandOrangeLight,
        unfocusedLabelColor = DarkTextSecondary,
        focusedLeadingIconColor = BrandOrangeLight,
        unfocusedLeadingIconColor = DarkTextSecondary,
        focusedTrailingIconColor = DarkTextSecondary,
        unfocusedTrailingIconColor = DarkTextSecondary,
        cursorColor = BrandOrangeLight,
        focusedContainerColor = Color(0xFF0D1526),
        unfocusedContainerColor = Color(0xFF0D1526)
    )

    fun submitEmailAuth() {
        if (isSubmitting) return
        errorMessage = null
        successMessage = null
        authScope.launch {
            isSubmitting = true
            val result = if (activeTab == AuthModeTab.LOGIN) {
                signInWithEmailPassword(email = email, password = password, context = context)
            } else {
                signUpWithEmailPassword(
                    fullName = fullName,
                    email = email,
                    password = password,
                    confirmPassword = confirmPassword,
                    context = context
                )
            }
            isSubmitting = false
            result.onSuccess { outcome ->
                val cleanName = if (activeTab == AuthModeTab.SIGN_UP) {
                    fullName.trim().takeIf { it.isNotBlank() } ?: outcome.displayName
                } else {
                    outcome.displayName
                }
                onAuthSuccess(outcome.isNewUser, cleanName)
            }.onFailure { err ->
                errorMessage = err.message ?: "Authentication failed. Please try again."
            }
        }
    }

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = BorderStroke(1.dp, DarkOutline.copy(alpha = 0.85f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Segmented Login / Sign Up Switcher
            Surface(
                color = Color(0xFF0B1220),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DarkOutline.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isLogin = activeTab == AuthModeTab.LOGIN
                    Button(
                        onClick = {
                            activeTab = AuthModeTab.LOGIN
                            errorMessage = null
                            successMessage = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLogin) BrandOrangeLight else Color.Transparent,
                            contentColor = if (isLogin) Color(0xFF1E0B03) else DarkTextSecondary
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("auth_tab_login")
                    ) {
                        Text("Sign In", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            activeTab = AuthModeTab.SIGN_UP
                            errorMessage = null
                            successMessage = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (!isLogin) BrandOrangeLight else Color.Transparent,
                            contentColor = if (!isLogin) Color(0xFF1E0B03) else DarkTextSecondary
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("auth_tab_signup")
                    ) {
                        Text("Sign Up", fontWeight = FontWeight.Bold)
                    }
                }
            }

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "auth_header_copy"
            ) { mode ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (mode == AuthModeTab.LOGIN) "Welcome Back, Student" else "Create Student Account",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = DarkTextPrimary
                    )
                    Text(
                        text = if (mode == AuthModeTab.LOGIN) {
                            "Sign in to load your cloud profile, quiz history, and bookmarks."
                        } else {
                            "Register to sync progress across sessions and set up your student profile."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkTextSecondary
                    )
                }
            }

            AnimatedVisibility(
                visible = !errorMessage.isNullOrBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    color = ErrorRedDark.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ErrorRedDark.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("auth_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = ErrorRedDark,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorRedDark
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !successMessage.isNullOrBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    color = FreshGreenLight.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, FreshGreenLight.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("auth_success_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = FreshGreenLight,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = successMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = FreshGreenLight
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = activeTab == AuthModeTab.SIGN_UP,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Student Full Name") },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("auth_fullname_input")
                )
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email Address") },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth().testTag("auth_email_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password (min 6 characters)") },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier.testTag("auth_toggle_password_visibility")
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                        )
                    }
                },
                singleLine = true,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = if (activeTab == AuthModeTab.SIGN_UP) ImeAction.Next else ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (activeTab == AuthModeTab.LOGIN) submitEmailAuth() }
                ),
                modifier = Modifier.fillMaxWidth().testTag("auth_password_input")
            )

            AnimatedVisibility(
                visible = activeTab == AuthModeTab.SIGN_UP,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Confirm Password") },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitEmailAuth() }),
                    modifier = Modifier.fillMaxWidth().testTag("auth_confirm_password_input")
                )
            }

            if (activeTab == AuthModeTab.LOGIN) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            if (isSubmitting) return@TextButton
                            errorMessage = null
                            successMessage = null
                            authScope.launch {
                                isSubmitting = true
                                val res = sendPasswordReset(email = email, context = context)
                                isSubmitting = false
                                res.onSuccess {
                                    successMessage = "Password reset link sent to ${AuthInputValidator.normalizeEmail(email)}."
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "Enter your email above to reset password."
                                }
                            }
                        },
                        modifier = Modifier.testTag("auth_forgot_password_button")
                    ) {
                        Text(
                            text = "Forgot Password?",
                            style = MaterialTheme.typography.labelLarge,
                            color = BrandOrangeLight
                        )
                    }
                }
            }

            Button(
                onClick = { submitEmailAuth() },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandOrangeLight,
                    contentColor = Color(0xFF1E0B03)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("auth_submit_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color(0xFF1E0B03),
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (activeTab == AuthModeTab.LOGIN) "Signing In..." else "Creating Account...",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        text = if (activeTab == AuthModeTab.LOGIN) "Sign In with Email" else "Create Account",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = DarkOutline)
                Text(
                    text = "OR",
                    style = MaterialTheme.typography.labelSmall,
                    color = DarkTextSecondary,
                    fontWeight = FontWeight.SemiBold
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = DarkOutline)
            }

            GoogleSignInButton(
                onAuthSuccess = { isNew ->
                    errorMessage = null
                    successMessage = null
                    onAuthSuccess(isNew, null)
                },
                onAuthError = { msg ->
                    successMessage = null
                    errorMessage = msg
                },
                label = if (activeTab == AuthModeTab.LOGIN) "Sign in with Google" else "Sign up with Google",
                forceDarkSurface = true
            )

            if (onContinueAsGuest != null) {
                OutlinedButton(
                    onClick = onContinueAsGuest,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, DarkOutline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkTextPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("auth_guest_mode_button")
                ) {
                    Text(
                        text = "Continue in Guest Mode",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

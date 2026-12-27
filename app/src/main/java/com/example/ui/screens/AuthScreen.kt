package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.data.registerWithEmailPassword
import com.example.data.sendPasswordReset
import com.example.data.signInWithEmailPassword
import com.example.ui.components.ClearGlassBackdrop
import com.example.ui.components.ClearGlassButton
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.glassBorderBrush
import com.example.ui.components.glassFillBrush
import com.example.ui.theme.GoatTheme

private enum class AuthMode {
    SIGN_IN,
    REGISTER,
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var authMode by remember { mutableStateOf(AuthMode.SIGN_IN) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var isEmailLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var isCheckingSession by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val anyBusy = isEmailLoading || isGoogleLoading || isCheckingSession

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                isCheckingSession = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isCheckingSession = false
            },
        )
    }

    fun submitEmailForm() {
        focusManager.clearFocus()
        errorMessage = null
        statusMessage = null
        isEmailLoading = true
        if (authMode == AuthMode.SIGN_IN) {
            signInWithEmailPassword(
                email = email,
                password = password,
                scope = scope,
                onAuthSuccess = {
                    isEmailLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isEmailLoading = false
                    errorMessage = msg
                },
            )
        } else {
            registerWithEmailPassword(
                displayName = fullName,
                email = email,
                password = password,
                confirmPassword = confirmPassword,
                scope = scope,
                onAuthSuccess = {
                    isEmailLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isEmailLoading = false
                    errorMessage = msg
                },
            )
        }
    }

    val previewHero = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_auth_hero_1798303831303)
    } else {
        null
    }

    val previewIcon = if (LocalInspectionMode.current) {
        painterResource(R.drawable.ic_launcher_art_1798303831211)
    } else {
        null
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = GoatTheme.colors.border,
        focusedContainerColor = GoatTheme.colors.glassFillElevated,
        unfocusedContainerColor = GoatTheme.colors.glassFill,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    ClearGlassBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    AsyncImage(
                        model = R.drawable.ic_launcher_art_1798303831211,
                        contentDescription = stringResource(R.string.cd_goat_logo),
                        placeholder = previewIcon,
                        error = previewIcon,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                // Compact Hero Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .border(BorderStroke(1.dp, glassBorderBrush()), RoundedCornerShape(22.dp)),
                ) {
                    AsyncImage(
                        model = R.drawable.img_auth_hero_1798303831303,
                        contentDescription = stringResource(R.string.cd_brand_hero),
                        placeholder = previewHero,
                        error = previewHero,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(21f / 9f),
                        contentScale = ContentScale.Crop,
                    )
                }

                // Clear Glass Login / Register Card
                GlassSurfaceCard(
                    cornerRadius = 26.dp,
                    contentPadding = 18.dp,
                ) {
                    // Segmented Toggle: Sign In | Register
                    AuthModeSegmentedToggle(
                        selected = authMode,
                        enabled = !anyBusy,
                        onSelect = { mode ->
                            authMode = mode
                            errorMessage = null
                            statusMessage = null
                        },
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = if (authMode == AuthMode.SIGN_IN) "Welcome back" else "Create your Goat Account",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (authMode == AuthMode.SIGN_IN) {
                            "Sign in with your email and password or Google account."
                        } else {
                            "Register a new account with your email to get your permanent Goat ID."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    AnimatedVisibility(visible = authMode == AuthMode.REGISTER) {
                        Column {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = {
                                    fullName = it.take(80)
                                    errorMessage = null
                                },
                                label = { Text("Full Name") },
                                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                singleLine = true,
                                enabled = !anyBusy,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_name_input"),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it.take(120)
                            errorMessage = null
                            statusMessage = null
                        },
                        label = { Text("Email") },
                        leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                        singleLine = true,
                        enabled = !anyBusy,
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_email_input"),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorMessage = null
                        },
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.testTag("auth_password_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                )
                            }
                        },
                        supportingText = if (authMode == AuthMode.REGISTER) {
                            { Text("At least 8 characters") }
                        } else {
                            null
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !anyBusy,
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = if (authMode == AuthMode.REGISTER) ImeAction.Next else ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (authMode == AuthMode.SIGN_IN && !anyBusy) {
                                    submitEmailForm()
                                }
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_password_input"),
                    )

                    AnimatedVisibility(visible = authMode == AuthMode.REGISTER) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it
                                    errorMessage = null
                                },
                                label = { Text("Confirm Password") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                enabled = !anyBusy,
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (!anyBusy) submitEmailForm()
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_confirm_password_input"),
                            )
                        }
                    }

                    if (authMode == AuthMode.SIGN_IN) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            TextButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    errorMessage = null
                                    statusMessage = null
                                    isEmailLoading = true
                                    sendPasswordReset(
                                        email = email,
                                        scope = scope,
                                        onSuccess = { msg ->
                                            isEmailLoading = false
                                            statusMessage = msg
                                        },
                                        onError = { msg ->
                                            isEmailLoading = false
                                            errorMessage = msg
                                        },
                                    )
                                },
                                enabled = !anyBusy,
                                modifier = Modifier.testTag("auth_forgot_password_button"),
                            ) {
                                Text(
                                    text = "Forgot password?",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    if (errorMessage != null) {
                        val errShape = RoundedCornerShape(14.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(errShape)
                                .background(glassFillBrush(topAlpha = 0.24f, bottomAlpha = 0.12f, tint = GoatTheme.colors.danger))
                                .border(BorderStroke(1.dp, glassBorderBrush(GoatTheme.colors.danger)), errShape),
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                textAlign = TextAlign.Center,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    if (statusMessage != null) {
                        val okShape = RoundedCornerShape(14.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(okShape)
                                .background(glassFillBrush(topAlpha = 0.24f, bottomAlpha = 0.12f, tint = MaterialTheme.colorScheme.primary))
                                .border(BorderStroke(1.dp, glassBorderBrush(MaterialTheme.colorScheme.primary)), okShape),
                        ) {
                            Text(
                                text = statusMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                textAlign = TextAlign.Center,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    ClearGlassButton(
                        onClick = ::submitEmailForm,
                        enabled = !anyBusy,
                        accent = MaterialTheme.colorScheme.primary,
                        height = 52.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("email_auth_submit_button"),
                    ) {
                        if (isEmailLoading || isCheckingSession) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = LocalContentColor.current,
                                strokeWidth = 2.5.dp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = when {
                                    isCheckingSession -> "Checking account…"
                                    authMode == AuthMode.SIGN_IN -> "Signing in…"
                                    else -> "Creating account…"
                                },
                                fontWeight = FontWeight.Bold,
                            )
                        } else {
                            Text(
                                text = if (authMode == AuthMode.SIGN_IN) "Sign In" else "Create Account",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HorizontalDivider(
                            color = GoatTheme.colors.borderSubtle,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "OR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(
                            color = GoatTheme.colors.borderSubtle,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    ClearGlassButton(
                        onClick = {
                            focusManager.clearFocus()
                            errorMessage = null
                            statusMessage = null
                            isGoogleLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = {
                                    isGoogleLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isGoogleLoading = false
                                    errorMessage = msg
                                },
                                onAuthCancelled = {
                                    isGoogleLoading = false
                                },
                            )
                        },
                        enabled = !anyBusy,
                        accent = GoatTheme.colors.sky,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        height = 50.dp,
                        cornerRadius = 16.dp,
                        fillAlpha = 0.22f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_sign_in_button"),
                    ) {
                        if (isGoogleLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = LocalContentColor.current,
                                strokeWidth = 2.5.dp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Opening Google…",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Login,
                                contentDescription = null,
                                tint = GoatTheme.colors.sky,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.sign_in_google),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // Feature highlights
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    AuthFeatureRow(
                        icon = Icons.Filled.Badge,
                        accent = GoatTheme.colors.gold,
                        title = "Numeric Goat User ID",
                        subtitle = "A permanent 10-digit ID detected automatically for storing data",
                    )
                    AuthFeatureRow(
                        icon = Icons.Filled.Fingerprint,
                        accent = MaterialTheme.colorScheme.primary,
                        title = "Biometric Vault Lock",
                        subtitle = "Fingerprint or face recognition keeps your account protected",
                    )
                    AuthFeatureRow(
                        icon = Icons.Filled.Apps,
                        accent = GoatTheme.colors.sky,
                        title = "Auto-Detected Connected Apps",
                        subtitle = "Automatically see which apps use your account and revoke access anytime",
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthModeSegmentedToggle(
    selected: AuthMode,
    enabled: Boolean,
    onSelect: (AuthMode) -> Unit,
) {
    val isDark = GoatTheme.colors.isDark
    val capsuleShape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(capsuleShape)
            .background(GoatTheme.colors.glassFillSubtle)
            .border(BorderStroke(1.dp, glassBorderBrush()), capsuleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AuthMode.entries.forEach { mode ->
            val isSelected = selected == mode
            val pillShape = RoundedCornerShape(12.dp)
            val label = if (mode == AuthMode.SIGN_IN) "Sign In" else "Register"
            val tag = if (mode == AuthMode.SIGN_IN) "auth_mode_sign_in" else "auth_mode_register"
            val bg = if (isSelected) {
                Brush.linearGradient(
                    colors = if (isDark) {
                        listOf(
                            Color.White.copy(alpha = 0.28f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.34f),
                        )
                    } else {
                        listOf(
                            Color.White.copy(alpha = 0.78f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        )
                    },
                )
            } else {
                Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(pillShape)
                    .background(bg)
                    .then(
                        if (isSelected) {
                            Modifier.border(
                                BorderStroke(0.9.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                pillShape,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .clickable(enabled = enabled) { onSelect(mode) }
                    .testTag(tag),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) {
                        if (isDark) Color.White else MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(glassFillBrush(topAlpha = 0.16f, bottomAlpha = 0.05f))
            .border(BorderStroke(1.dp, glassBorderBrush()), shape),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val iconShape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(iconShape)
                    .background(accent.copy(alpha = 0.18f))
                    .border(BorderStroke(0.85.dp, accent.copy(alpha = 0.45f)), iconShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.checkEmailVerified
import com.example.data.sendVerificationEmail
import com.example.ui.components.ClearGlassBackdrop
import com.example.ui.components.ClearGlassButton
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.glassBorderBrush
import com.example.ui.components.glassFillBrush
import com.example.ui.theme.GoatTheme
import kotlinx.coroutines.delay

/**
 * Real Firebase Auth email verification gate for unverified email/password accounts.
 * Automatically re-checks server verification status when the user returns to the app.
 */
@Composable
fun EmailVerificationScreen(
    email: String,
    onVerified: () -> Unit,
    onSignOutRequested: () -> Unit,
) {
    BackHandler(enabled = true) {}

    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var isChecking by remember { mutableStateOf(false) }
    var isResending by remember { mutableStateOf(false) }
    var cooldownSeconds by remember { mutableIntStateOf(30) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>("We sent a verification link to your email inbox.") }

    // Cooldown countdown to avoid hitting Firebase email rate limits
    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000L)
            cooldownSeconds -= 1
        }
    }

    fun performVerificationCheck(silentIfNotVerified: Boolean = false) {
        if (isChecking) return
        isChecking = true
        if (!silentIfNotVerified) {
            errorMessage = null
            infoMessage = null
        }
        checkEmailVerified(
            scope = scope,
            onVerified = {
                isChecking = false
                onVerified()
            },
            onNotYetVerified = {
                isChecking = false
                if (!silentIfNotVerified) {
                    errorMessage = "Your email isn't verified yet. Tap the link in your inbox (or spam folder), then try again."
                }
            },
            onError = { msg ->
                isChecking = false
                if (!silentIfNotVerified) {
                    errorMessage = msg
                }
            },
        )
    }

    // Automatically re-check verification when returning from the email app or browser
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                performVerificationCheck(silentIfNotVerified = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    ClearGlassBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassSurfaceCard(
                cornerRadius = 28.dp,
                contentPadding = 26.dp,
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val accent = MaterialTheme.colorScheme.primary
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (GoatTheme.colors.isDark) 0.30f else 0.85f),
                                        accent.copy(alpha = 0.24f),
                                    ),
                                ),
                            )
                            .border(BorderStroke(1.2.dp, glassBorderBrush(accent)), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MarkEmailUnread,
                            contentDescription = "Email verification",
                            tint = if (GoatTheme.colors.isDark) Color.White else accent,
                            modifier = Modifier.size(40.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Verify Your Email",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = if (email.isNotBlank()) {
                            "Open the real verification link sent to\n$email\n(check Spam or Junk if you don't see it)."
                        } else {
                            "Open the verification link sent to your email address to activate your Goat Account."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    if (infoMessage != null) {
                        val okShape = RoundedCornerShape(14.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(okShape)
                                .background(glassFillBrush(topAlpha = 0.22f, bottomAlpha = 0.10f, tint = MaterialTheme.colorScheme.primary))
                                .border(BorderStroke(1.dp, glassBorderBrush(MaterialTheme.colorScheme.primary)), okShape),
                        ) {
                            Text(
                                text = infoMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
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
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    ClearGlassButton(
                        onClick = { performVerificationCheck(silentIfNotVerified = false) },
                        enabled = !isChecking && !isResending,
                        accent = MaterialTheme.colorScheme.primary,
                        height = 52.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_email_check_button"),
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = LocalContentColor.current,
                                strokeWidth = 2.5.dp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Checking…", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("I've Verified My Email", fontWeight = FontWeight.Bold)
                        }
                    }

                    ClearGlassButton(
                        onClick = {
                            errorMessage = null
                            infoMessage = null
                            isResending = true
                            sendVerificationEmail(
                                scope = scope,
                                onSuccess = { msg ->
                                    isResending = false
                                    infoMessage = msg
                                    cooldownSeconds = 60
                                },
                                onError = { msg ->
                                    isResending = false
                                    errorMessage = msg
                                },
                            )
                        },
                        enabled = !isResending && !isChecking && cooldownSeconds == 0,
                        accent = GoatTheme.colors.sky,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        height = 48.dp,
                        cornerRadius = 16.dp,
                        fillAlpha = 0.22f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_email_resend_button"),
                    ) {
                        if (isResending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = LocalContentColor.current,
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sending…")
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                tint = GoatTheme.colors.sky,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (cooldownSeconds > 0) {
                                    "Resend Email (${cooldownSeconds}s)"
                                } else {
                                    "Resend Verification Email"
                                },
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    TextButton(
                        onClick = onSignOutRequested,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("verify_email_sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sign Out / Switch Account",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

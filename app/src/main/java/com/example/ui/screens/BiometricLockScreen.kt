package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BiometricAuthHelper
import com.example.data.BiometricPromptOutcome
import com.example.ui.components.BiometricPulseOrb
import com.example.ui.components.ClearGlassBackdrop
import com.example.ui.components.ClearGlassButton
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.theme.GoatTheme

@Composable
fun BiometricLockScreen(
    accountLabel: String,
    onUnlocked: () -> Unit,
    onSignOutRequested: () -> Unit,
) {
    val context = LocalContext.current
    val capability = remember(context) { BiometricAuthHelper.checkCapability(context) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun triggerPrompt() {
        statusMessage = null
        BiometricAuthHelper.authenticate(
            context = context,
            title = "Unlock Goat Account",
            subtitle = "Confirm identity for $accountLabel",
            description = "Use fingerprint, facial recognition, or your device lock to access your Goat Account.",
        ) { outcome ->
            when (outcome) {
                BiometricPromptOutcome.Authenticated -> onUnlocked()
                is BiometricPromptOutcome.Cancelled -> statusMessage = "Verification cancelled. Tap below to try again."
                is BiometricPromptOutcome.Error -> statusMessage = outcome.message
            }
        }
    }

    LaunchedEffect(capability.canPrompt) {
        if (capability.canPrompt) {
            triggerPrompt()
        } else {
            statusMessage = capability.detail
        }
    }

    ClearGlassBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassSurfaceCard(
                cornerRadius = 28.dp,
                contentPadding = 28.dp,
                modifier = Modifier.widthIn(max = 420.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    BiometricPulseOrb(size = 164.dp)

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "Goat Vault Locked",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Verify your fingerprint or face to unlock $accountLabel and manage your profile and connected apps.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (statusMessage != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = statusMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = GoatTheme.colors.goldBright,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            if (capability.canPrompt) {
                ClearGlassButton(
                    onClick = ::triggerPrompt,
                    accent = MaterialTheme.colorScheme.primary,
                    height = 54.dp,
                    cornerRadius = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unlock_biometric_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.unlock_biometric),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                ClearGlassButton(
                    onClick = onUnlocked,
                    accent = MaterialTheme.colorScheme.primary,
                    height = 54.dp,
                    cornerRadius = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("continue_without_biometric_button"),
                ) {
                    Text(
                        text = "Continue to Account",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            TextButton(
                onClick = onSignOutRequested,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("lock_sign_out_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Switch Account",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
                }
            }
        }
    }
}

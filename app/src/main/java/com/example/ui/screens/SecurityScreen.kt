package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BiometricAuthHelper
import com.example.data.BiometricPromptOutcome
import com.example.data.BiometricScope
import com.example.data.SecurityEvent
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.ClearGlassButton
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SecurityEventRow
import com.example.ui.components.StatusPill
import com.example.ui.components.glassBorderBrush
import com.example.ui.components.glassFillBrush
import com.example.ui.theme.GoatTheme

@Composable
fun SecurityScreen(
    fallbackUserNumber: Long,
    profileState: UiState<UserProfile?>,
    eventsState: UiState<List<SecurityEvent>>,
    isBusy: Boolean,
    onUpdateBiometricSettings: (Boolean, BiometricScope, Boolean) -> Unit,
    onLockVaultNow: () -> Unit,
    onSignOut: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val capability = remember(context) { BiometricAuthHelper.checkCapability(context) }

    val profile = (profileState as? UiState.Success)?.data
    val userNumber = profile?.effectiveUserNumber?.takeIf { it > 0L } ?: fallbackUserNumber
    val biometricEnabled = profile?.biometricEnabled == true
    val currentScope = profile?.parsedScope ?: BiometricScope.ALL_APPS
    val requireSensitive = profile?.requireBiometricForPairing ?: true
    val events = (eventsState as? UiState.Success)?.data.orEmpty()

    val storageKey = "goat_account_$userNumber"

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Biometric & Vault",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Manage fingerprint and facial recognition protection, account storage ID, and activity logs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Hardware status card
            item {
                val ready = capability.canPrompt
                GlassSurfaceCard(
                    borderColor = if (ready) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        GoatTheme.colors.gold.copy(alpha = 0.45f)
                    },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val badgeShape = RoundedCornerShape(14.dp)
                        val badgeAccent = if (ready) GoatTheme.colors.verified else GoatTheme.colors.goldBright
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(badgeShape)
                                .background(
                                    if (ready) GoatTheme.colors.verifiedContainer else GoatTheme.colors.goldContainer,
                                )
                                .border(BorderStroke(0.8.dp, badgeAccent.copy(alpha = 0.45f)), badgeShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = null,
                                tint = if (ready) GoatTheme.colors.verified else GoatTheme.colors.goldBright,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = capability.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            StatusPill(
                                text = if (ready) "Hardware Ready" else "Action Needed",
                                accent = if (ready) GoatTheme.colors.verified else GoatTheme.colors.goldBright,
                                container = if (ready) GoatTheme.colors.verifiedContainer else GoatTheme.colors.goldContainer,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = capability.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    if (ready) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    BiometricAuthHelper.authenticate(
                                        context = context,
                                        title = "Test Biometric Unlock",
                                        subtitle = "Goat Account hardware verification",
                                    ) { outcome ->
                                        when (outcome) {
                                            BiometricPromptOutcome.Authenticated -> {
                                                BiometricAuthHelper.ensureKeystoreKey(context)
                                                onMessage("Biometric verification succeeded!")
                                            }
                                            is BiometricPromptOutcome.Cancelled -> onMessage("Test cancelled.")
                                            is BiometricPromptOutcome.Error -> onMessage(outcome.message)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, glassBorderBrush()),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = GoatTheme.colors.glassFill,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("test_biometric_button"),
                            ) {
                                Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Test Scan")
                            }
                            if (biometricEnabled) {
                                OutlinedButton(
                                    onClick = onLockVaultNow,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, glassBorderBrush()),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = GoatTheme.colors.glassFill,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("lock_vault_now_button"),
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Lock Now")
                                }
                            }
                        }
                    } else if (capability.canEnroll) {
                        ClearGlassButton(
                            onClick = { BiometricAuthHelper.openBiometricEnrollmentSettings(context) },
                            accent = MaterialTheme.colorScheme.primary,
                            height = 48.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_biometric_settings_button"),
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Enroll Fingerprint or Face", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Protection Controls")
            }

            item {
                GlassSurfaceCard {
                    SecurityToggleRow(
                        title = "Biometric App Lock",
                        subtitle = "Require fingerprint or face scan when opening Goat Account.",
                        checked = biometricEnabled,
                        enabled = !isBusy,
                        tag = "toggle_biometric_lock",
                        onCheckedChange = { wantEnabled ->
                            if (wantEnabled && capability.canPrompt) {
                                BiometricAuthHelper.authenticate(
                                    context = context,
                                    title = "Enable Biometric Lock",
                                    subtitle = "Confirm fingerprint or face to protect Goat Account",
                                ) { outcome ->
                                    when (outcome) {
                                        BiometricPromptOutcome.Authenticated -> {
                                            BiometricAuthHelper.ensureKeystoreKey(context)
                                            onUpdateBiometricSettings(true, currentScope, requireSensitive)
                                        }
                                        is BiometricPromptOutcome.Cancelled -> onMessage("Biometric setup cancelled.")
                                        is BiometricPromptOutcome.Error -> onMessage(outcome.message)
                                    }
                                }
                            } else if (wantEnabled) {
                                onMessage("Enroll a fingerprint or face unlock in Android Settings first.")
                            } else {
                                onUpdateBiometricSettings(false, currentScope, requireSensitive)
                            }
                        },
                    )
                    HorizontalDivider(
                        color = GoatTheme.colors.borderSubtle,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                    SecurityToggleRow(
                        title = "Verify Sensitive Actions",
                        subtitle = "Prompt for biometrics before revoking connected apps or changing security controls.",
                        checked = requireSensitive,
                        enabled = !isBusy,
                        tag = "toggle_biometric_sensitive",
                        onCheckedChange = { checked ->
                            onUpdateBiometricSettings(biometricEnabled, currentScope, checked)
                        },
                    )
                }
            }

            item {
                SectionHeader(title = "Protection Scope")
            }

            item {
                GlassSurfaceCard {
                    BiometricScope.entries.forEachIndexed { index, scope ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isBusy) {
                                    onUpdateBiometricSettings(biometricEnabled, scope, requireSensitive)
                                }
                                .padding(vertical = 6.dp)
                                .testTag("scope_${scope.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = currentScope == scope,
                                onClick = {
                                    onUpdateBiometricSettings(biometricEnabled, scope, requireSensitive)
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = scope.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = scope.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (index < BiometricScope.entries.lastIndex) {
                            HorizontalDivider(color = GoatTheme.colors.borderSubtle)
                        }
                    }
                }
            }

            // Automatic account detection data storage identity
            item {
                SectionHeader(title = "Automatic Data Identity")
            }

            item {
                GlassSurfaceCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Filled.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Account Data Identity",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Your numeric User ID is used automatically by connected apps to keep your data linked securely. You can review or revoke access anytime under Connected Apps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CopyableIdRow("User ID Number", userNumber.toString()) {
                        clipboard.setText(AnnotatedString(userNumber.toString()))
                        onMessage("Copied User ID number.")
                    }
                    CopyableIdRow("Data Storage Key", storageKey) {
                        clipboard.setText(AnnotatedString(storageKey))
                        onMessage("Copied storage key.")
                    }
                }
            }

            item {
                SectionHeader(title = "Security Audit Log")
            }

            item {
                GlassSurfaceCard {
                    if (events.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "Security events will be logged here automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        events.take(15).forEachIndexed { index, event ->
                            SecurityEventRow(event)
                            if (index < events.take(15).lastIndex) {
                                HorizontalDivider(color = GoatTheme.colors.borderSubtle)
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onSignOut,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = GoatTheme.colors.dangerContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    border = BorderStroke(1.dp, GoatTheme.colors.danger.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.sign_out), fontWeight = FontWeight.SemiBold)
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SecurityToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.background,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun CopyableIdRow(
    label: String,
    value: String,
    onCopy: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(shape)
            .background(glassFillBrush(topAlpha = 0.10f, bottomAlpha = 0.035f))
            .border(BorderStroke(0.85.dp, glassBorderBrush()), shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                )
            }
            IconButton(
                onClick = onCopy,
                modifier = Modifier.testTag("copy_${label.lowercase().replace(' ', '_')}"),
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = stringResource(R.string.cd_copy),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

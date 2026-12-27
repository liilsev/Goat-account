package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BiometricAuthHelper
import com.example.data.BiometricPromptOutcome
import com.example.data.DetectedConnectedApp
import com.example.data.DeviceSession
import com.example.data.EcosystemApp
import com.example.data.SessionFilter
import com.example.data.UiState
import com.example.ui.components.ClearGlassButton
import com.example.ui.components.EcosystemAppIconBox
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.GoatAccentColor
import com.example.ui.components.SessionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatFullTimestamp
import com.example.ui.components.glassBorderBrush
import com.example.ui.theme.GoatTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionsScreen(
    sessionsState: UiState<List<DeviceSession>>,
    detectedApps: List<DetectedConnectedApp>,
    currentSessionId: String?,
    selectedFilter: SessionFilter,
    searchQuery: String,
    biometricEnabled: Boolean,
    isBusy: Boolean,
    onFilterChange: (SessionFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onRevokeSession: (DeviceSession, () -> Unit) -> Unit,
    onRevokeAllOthers: (List<DeviceSession>, () -> Unit) -> Unit,
    onDeleteRevoked: (DeviceSession, () -> Unit) -> Unit,
    onBiometricMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    var inspectedSession by remember { mutableStateOf<DeviceSession?>(null) }
    var showRevokeAllDialog by remember { mutableStateOf(false) }

    val allSessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val otherActiveCount = allSessions.count { it.active && it.id != currentSessionId }
    val detectedByPkg = remember(detectedApps) { detectedApps.associateBy { it.packageName } }

    val filteredSessions = remember(allSessions, selectedFilter, searchQuery) {
        val byFilter = when (selectedFilter) {
            SessionFilter.ALL -> allSessions.filter { it.active }
            SessionFilter.CONNECTED_APPS -> allSessions.filter { it.active && it.parsedApp == EcosystemApp.CONNECTED_APP }
            SessionFilter.THIS_DEVICE -> allSessions.filter { it.active && it.parsedApp == EcosystemApp.GOAT_ACCOUNT }
            SessionFilter.REVOKED -> allSessions.filter { !it.active }
        }
        val query = searchQuery.trim()
        if (query.isBlank()) {
            byFilter
        } else {
            byFilter.filter { session ->
                session.resolvedTitle.contains(query, ignoreCase = true) ||
                    session.resolvedSubtitle.contains(query, ignoreCase = true) ||
                    session.deviceId.contains(query, ignoreCase = true) ||
                    (session.packageName?.contains(query, ignoreCase = true) == true)
            }
        }
    }

    fun confirmWithOptionalBiometric(actionTitle: String, onConfirmed: () -> Unit) {
        val capability = BiometricAuthHelper.checkCapability(context)
        if (biometricEnabled && capability.canPrompt) {
            BiometricAuthHelper.authenticate(
                context = context,
                title = actionTitle,
                subtitle = "Confirm revoking connected app access",
            ) { outcome ->
                when (outcome) {
                    BiometricPromptOutcome.Authenticated -> onConfirmed()
                    is BiometricPromptOutcome.Cancelled -> onBiometricMessage("Revocation cancelled.")
                    is BiometricPromptOutcome.Error -> onBiometricMessage(outcome.message)
                }
            }
        } else {
            onConfirmed()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Connected Apps",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Apps that access your Goat Account are detected automatically. Manage and revoke access anytime.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search app name or package…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier.testTag("clear_search_button"),
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.cd_search_clear),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = GoatTheme.colors.border,
                        focusedContainerColor = GoatTheme.colors.glassFillElevated,
                        unfocusedContainerColor = GoatTheme.colors.glassFill,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sessions_search_input"),
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SessionFilter.entries.forEach { filter ->
                        val count = when (filter) {
                            SessionFilter.ALL -> allSessions.count { it.active }
                            SessionFilter.CONNECTED_APPS -> allSessions.count { it.active && it.parsedApp == EcosystemApp.CONNECTED_APP }
                            SessionFilter.THIS_DEVICE -> allSessions.count { it.active && it.parsedApp == EcosystemApp.GOAT_ACCOUNT }
                            SessionFilter.REVOKED -> allSessions.count { !it.active }
                        }
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text("${filter.label} ($count)") },
                            shape = RoundedCornerShape(999.dp),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedFilter == filter,
                                borderColor = GoatTheme.colors.border,
                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                            ),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = GoatTheme.colors.glassFill,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { showRevokeAllDialog = true },
                    enabled = otherActiveCount > 0 && !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (otherActiveCount > 0) {
                            GoatTheme.colors.dangerContainer.copy(alpha = 0.55f)
                        } else {
                            GoatTheme.colors.glassFillSubtle
                        },
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (otherActiveCount > 0) GoatTheme.colors.danger.copy(alpha = 0.55f) else GoatTheme.colors.borderSubtle,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("revoke_all_others_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Logout,
                        contentDescription = null,
                        tint = if (otherActiveCount > 0) GoatTheme.colors.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (otherActiveCount > 0) "Revoke All Other Connected Apps ($otherActiveCount)" else "No Other Connected Apps",
                        color = if (otherActiveCount > 0) GoatTheme.colors.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            when (sessionsState) {
                UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        GlassSurfaceCard(borderColor = GoatTheme.colors.danger.copy(alpha = 0.5f)) {
                            Text(
                                text = sessionsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (filteredSessions.isEmpty()) {
                        item {
                            GlassSurfaceCard {
                                EmptyStatePanel(
                                    icon = Icons.Filled.Apps,
                                    title = when (selectedFilter) {
                                        SessionFilter.REVOKED -> "No revoked apps"
                                        SessionFilter.CONNECTED_APPS -> "No connected apps detected"
                                        SessionFilter.THIS_DEVICE -> "No active device entry"
                                        SessionFilter.ALL -> "No matching apps"
                                    },
                                    subtitle = if (selectedFilter == SessionFilter.REVOKED) {
                                        "Revoked connected apps stay listed here for reference."
                                    } else {
                                        "When an app on your device reads your Goat Account ID, it is detected and shown here automatically."
                                    },
                                )
                            }
                        }
                    } else {
                        items(
                            items = filteredSessions,
                            key = { it.id },
                        ) { session ->
                            SessionCard(
                                session = session,
                                isCurrentDevice = session.id == currentSessionId,
                                onClick = { inspectedSession = session },
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    val detail = inspectedSession
    if (detail != null) {
        val isCurrent = detail.id == currentSessionId
        val localDetection = detail.packageName?.let { detectedByPkg[it] }
        ModalBottomSheet(
            onDismissRequest = { inspectedSession = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = GoatTheme.colors.glassFillSheet,
            scrimColor = GoatTheme.colors.modalScrim,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    EcosystemAppIconBox(app = detail.parsedApp, size = 54.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = detail.resolvedTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = detail.resolvedSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = GoatAccentColor(detail.parsedApp),
                        )
                    }
                    StatusPill(
                        text = when {
                            !detail.active -> "Revoked"
                            isCurrent -> "Current"
                            else -> "Active"
                        },
                        accent = when {
                            !detail.active -> GoatTheme.colors.danger
                            isCurrent -> GoatTheme.colors.verified
                            else -> GoatAccentColor(detail.parsedApp)
                        },
                        container = when {
                            !detail.active -> GoatTheme.colors.dangerContainer
                            isCurrent -> GoatTheme.colors.verifiedContainer
                            else -> GoatTheme.colors.glassFill
                        },
                    )
                }

                HorizontalDivider(color = GoatTheme.colors.borderSubtle)

                SessionDetailLine("Connection", detail.parsedAuthMethod.displayName)
                if (!detail.packageName.isNullOrBlank()) {
                    SessionDetailLine("Package", detail.packageName, monospace = true)
                }
                if (localDetection != null && localDetection.accessCount > 0) {
                    SessionDetailLine("Account Reads", localDetection.accessCount.toString(), monospace = true)
                }
                SessionDetailLine("ID", detail.deviceId, monospace = true)
                if (!detail.locationLabel.isNullOrBlank()) {
                    SessionDetailLine("Source", detail.locationLabel)
                }
                SessionDetailLine("First Seen", formatFullTimestamp(detail.createdAt))
                SessionDetailLine("Last Active", formatFullTimestamp(detail.lastActiveAt))
                if (!detail.active) {
                    SessionDetailLine("Revoked At", formatFullTimestamp(detail.revokedAt))
                    if (!detail.revokedReason.isNullOrBlank()) {
                        SessionDetailLine("Reason", detail.revokedReason)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (detail.active) {
                    ClearGlassButton(
                        onClick = {
                            val target = detail
                            inspectedSession = null
                            confirmWithOptionalBiometric("Revoke ${target.resolvedTitle}") {
                                onRevokeSession(target) {}
                            }
                        },
                        enabled = !isBusy,
                        accent = GoatTheme.colors.danger,
                        height = 52.dp,
                        cornerRadius = 16.dp,
                        fillAlpha = 0.34f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheet_revoke_session_button"),
                    ) {
                        if (biometricEnabled) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isCurrent) "Revoke This Device" else stringResource(R.string.revoke_access),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            val target = detail
                            inspectedSession = null
                            onDeleteRevoked(target) {}
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = GoatTheme.colors.glassFill,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        border = BorderStroke(1.dp, glassBorderBrush()),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("sheet_delete_revoked_button"),
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Remove from History")
                    }
                }
            }
        }
    }

    if (showRevokeAllDialog) {
        AlertDialog(
            onDismissRequest = { showRevokeAllDialog = false },
            containerColor = GoatTheme.colors.glassFillSheet,
            tonalElevation = 0.dp,
            title = { Text("Revoke all other connected apps?") },
            text = {
                Text(
                    "This immediately revokes access for $otherActiveCount other connected app(s) while keeping this device active.",
                )
            },
            confirmButton = {
                ClearGlassButton(
                    onClick = {
                        showRevokeAllDialog = false
                        confirmWithOptionalBiometric("Revoke Connected Apps") {
                            onRevokeAllOthers(allSessions) {}
                        }
                    },
                    accent = GoatTheme.colors.danger,
                    height = 48.dp,
                    cornerRadius = 14.dp,
                    fillAlpha = 0.34f,
                    modifier = Modifier.testTag("confirm_revoke_all_button"),
                ) {
                    Text(
                        text = "Revoke All",
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRevokeAllDialog = false },
                    modifier = Modifier.testTag("cancel_revoke_all_button"),
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun SessionDetailLine(
    label: String,
    value: String,
    monospace: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = if (monospace) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

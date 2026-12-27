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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DeviceSession
import com.example.data.SecurityEvent
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.formatUserNumber
import com.example.ui.components.ClearGlassButton
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.GoatProfileAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.components.SecurityEventRow
import com.example.ui.components.StatMetricTile
import com.example.ui.components.StatusPill
import com.example.ui.components.glassBorderBrush
import com.example.ui.theme.GoatTheme

@Composable
fun HubScreen(
    displayName: String,
    email: String?,
    fallbackUserNumber: Long,
    customAvatarPath: String?,
    profileState: UiState<UserProfile?>,
    sessionsState: UiState<List<DeviceSession>>,
    eventsState: UiState<List<SecurityEvent>>,
    onEditProfile: () -> Unit,
    onViewAllSessions: () -> Unit,
    onOpenSecurity: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val profile = (profileState as? UiState.Success)?.data
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val events = (eventsState as? UiState.Success)?.data.orEmpty()

    val resolvedName = profile?.displayName?.ifBlank { displayName } ?: displayName
    val resolvedNumber = profile?.effectiveUserNumber?.takeIf { it > 0L } ?: fallbackUserNumber
    val connectedCount = sessions.count { it.active && it.parsedApp == com.example.data.EcosystemApp.CONNECTED_APP }
    val revokedCount = sessions.count { !it.active }

    val previewBanner = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_ecosystem_banner_1798303831947)
    } else {
        null
    }

    val initials = resolvedName.split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "G" }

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
            // Identity Hero Card — Clear Glass
            item {
                val heroShape = RoundedCornerShape(26.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(heroShape)
                        .border(BorderStroke(1.dp, glassBorderBrush()), heroShape),
                ) {
                    AsyncImage(
                        model = R.drawable.img_ecosystem_banner_1798303831947,
                        contentDescription = stringResource(R.string.cd_ecosystem_banner),
                        placeholder = previewBanner,
                        error = previewBanner,
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Crop,
                    )
                    val isDark = GoatTheme.colors.isDark
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.linearGradient(
                                    colors = if (isDark) {
                                        listOf(
                                            Color(0x990B1A2E),
                                            Color(0x550B1A2E),
                                            Color(0x28FFFFFF),
                                        )
                                    } else {
                                        listOf(
                                            Color(0xA6FFFFFF),
                                            Color(0x70D8EDF9),
                                            Color(0x45B7E1D6),
                                        )
                                    },
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                GoatProfileAvatar(
                                    photoUrl = profile?.photoUrl,
                                    customLocalPath = customAvatarPath,
                                    initials = initials,
                                    size = 62.dp,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(onClick = onEditProfile)
                                        .testTag("hub_avatar_button"),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = resolvedName,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = profile?.goatHandle ?: "@member",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .minimumInteractiveComponentSize()
                                            .clickable {
                                                clipboard.setText(AnnotatedString(resolvedNumber.toString()))
                                                onMessage("Copied User ID number.")
                                            }
                                            .testTag("copy_user_number_button"),
                                    ) {
                                        Text(
                                            text = "ID: ${formatUserNumber(resolvedNumber)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = GoatTheme.colors.goldBright,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = stringResource(R.string.cd_copy),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onEditProfile,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (GoatTheme.colors.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f),
                                        )
                                        .border(BorderStroke(0.75.dp, glassBorderBrush()), CircleShape)
                                        .testTag("hub_edit_icon_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = stringResource(R.string.cd_edit_profile),
                                        tint = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                            }

                            if (!profile?.bio.isNullOrBlank()) {
                                Text(
                                    text = profile?.bio.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusPill(
                                    text = "Verified",
                                    accent = GoatTheme.colors.verified,
                                    container = GoatTheme.colors.verifiedContainer,
                                    icon = Icons.Filled.VerifiedUser,
                                )
                                val bioActive = profile?.biometricEnabled == true
                                StatusPill(
                                    text = if (bioActive) "Biometric On" else "Biometric Off",
                                    accent = if (bioActive) GoatTheme.colors.goldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                    container = if (bioActive) GoatTheme.colors.goldContainer else GoatTheme.colors.glassFill,
                                    icon = Icons.Filled.Fingerprint,
                                )
                            }
                        }
                }
            }

            // KPI Metrics Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatMetricTile(
                        value = if (sessionsState is UiState.Loading) "—" else connectedCount.toString(),
                        label = "Connected Apps",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    StatMetricTile(
                        value = if (sessionsState is UiState.Loading) "—" else revokedCount.toString(),
                        label = "Revoked",
                        accent = GoatTheme.colors.danger,
                        modifier = Modifier.weight(1f),
                    )
                    StatMetricTile(
                        value = if (profile?.biometricEnabled == true) "ON" else "OFF",
                        label = "Biometric Lock",
                        accent = GoatTheme.colors.goldBright,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Quick Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ClearGlassButton(
                        onClick = onEditProfile,
                        accent = MaterialTheme.colorScheme.primary,
                        height = 50.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hub_edit_info_button"),
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.edit_profile), fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onViewAllSessions,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, glassBorderBrush()),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = GoatTheme.colors.glassFill,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("hub_sessions_button"),
                    ) {
                        Icon(
                            Icons.Filled.Apps,
                            contentDescription = null,
                            tint = GoatTheme.colors.sky,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Apps", color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Account Details Summary Card
            item {
                SectionHeader(
                    title = "Account Details",
                    actionLabel = "Edit",
                    onActionClick = onEditProfile,
                )
            }

            item {
                GlassSurfaceCard {
                    AccountDetailLine("User ID", resolvedNumber.toString(), monospace = true)
                    HorizontalDivider(
                        color = GoatTheme.colors.borderSubtle,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                    AccountDetailLine("Name", resolvedName)
                    HorizontalDivider(
                        color = GoatTheme.colors.borderSubtle,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                    AccountDetailLine("Handle", profile?.goatHandle ?: "@member")
                    if (!profile?.phoneNumber.isNullOrBlank()) {
                        HorizontalDivider(
                            color = GoatTheme.colors.borderSubtle,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Phone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Phone",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = profile?.phoneNumber.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    HorizontalDivider(
                        color = GoatTheme.colors.borderSubtle,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                    AccountDetailLine("Storage Key", "goat_account_$resolvedNumber", monospace = true)
                }
            }

            // Recent Activity
            item {
                SectionHeader(
                    title = "Recent Activity",
                    actionLabel = "Security",
                    onActionClick = onOpenSecurity,
                )
            }

            when (eventsState) {
                UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        GlassSurfaceCard(borderColor = GoatTheme.colors.danger.copy(alpha = 0.4f)) {
                            Text(
                                text = eventsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (events.isEmpty()) {
                        item {
                            GlassSurfaceCard {
                                EmptyStatePanel(
                                    icon = Icons.Filled.Shield,
                                    title = "No activity yet",
                                    subtitle = "Profile edits, biometric unlocks, and session changes appear here.",
                                )
                            }
                        }
                    } else {
                        item {
                            GlassSurfaceCard {
                                events.take(5).forEachIndexed { index, event ->
                                    SecurityEventRow(event = event)
                                    if (index < events.take(5).lastIndex) {
                                        HorizontalDivider(color = GoatTheme.colors.borderSubtle)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun AccountDetailLine(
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

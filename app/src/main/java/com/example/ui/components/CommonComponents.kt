package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AuthMethod
import com.example.data.DeviceSession
import com.example.data.EcosystemApp
import com.example.data.SecurityEvent
import com.example.data.SecurityEventType
import com.example.ui.theme.GoatTheme
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.max

/**
 * Rich, luminous crystalline aurora backdrop with subtle refractive light rings
 * so every translucent clear glass card, button, chip, sheet, and floating nav bar
 * reads unmistakably as real clear liquid glass on every Android version.
 */
@Composable
fun ClearGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = GoatTheme.colors.isDark
    val primaryGlow = MaterialTheme.colorScheme.primary
    val skyGlow = GoatTheme.colors.sky
    val goldGlow = GoatTheme.colors.gold

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val w = size.width
                val h = size.height

                // Base atmospheric canvas: deep sapphire-teal in dark mode, rich cool sea-glass sky in light mode
                drawRect(
                    brush = Brush.linearGradient(
                        colors = if (isDark) {
                            listOf(
                                Color(0xFF0E2238),
                                Color(0xFF0B1628),
                                Color(0xFF141B38),
                                Color(0xFF0B1D2D),
                            )
                        } else {
                            listOf(
                                Color(0xFFA7D8CF),
                                Color(0xFFB5D2EC),
                                Color(0xFFC5C9EB),
                                Color(0xFFDDC8BA),
                            )
                        },
                        start = Offset.Zero,
                        end = Offset(w, h),
                    ),
                )

                // Top-left vivid emerald crystal orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = if (isDark) 0.44f else 0.42f),
                            primaryGlow.copy(alpha = if (isDark) 0.16f else 0.18f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.10f, h * 0.10f),
                        radius = w * 0.88f,
                    ),
                    center = Offset(w * 0.10f, h * 0.10f),
                    radius = w * 0.88f,
                )

                // Mid-right electric sky refraction orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            skyGlow.copy(alpha = if (isDark) 0.40f else 0.44f),
                            skyGlow.copy(alpha = if (isDark) 0.14f else 0.18f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.94f, h * 0.34f),
                        radius = w * 0.82f,
                    ),
                    center = Offset(w * 0.94f, h * 0.34f),
                    radius = w * 0.82f,
                )

                // Lower-left sovereign gold light pool
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            goldGlow.copy(alpha = if (isDark) 0.28f else 0.36f),
                            goldGlow.copy(alpha = if (isDark) 0.08f else 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.12f, h * 0.82f),
                        radius = w * 0.78f,
                    ),
                    center = Offset(w * 0.12f, h * 0.82f),
                    radius = w * 0.78f,
                )

                // Lower-right violet prism orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF6366F1).copy(alpha = if (isDark) 0.34f else 0.36f),
                            Color(0xFF818CF8).copy(alpha = if (isDark) 0.10f else 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.84f, h * 0.86f),
                        radius = w * 0.76f,
                    ),
                    center = Offset(w * 0.84f, h * 0.86f),
                    radius = w * 0.76f,
                )

                // Delicate floating crystalline lens rings for visible glass distortion cues
                val ringColor = if (isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.45f)
                val ringColor2 = if (isDark) Color.White.copy(alpha = 0.05f) else Color(0xFF1E3A5F).copy(alpha = 0.12f)
                drawCircle(
                    color = ringColor,
                    radius = w * 0.46f,
                    center = Offset(w * 0.86f, h * 0.16f),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
                drawCircle(
                    color = ringColor2,
                    radius = w * 0.56f,
                    center = Offset(w * 0.10f, h * 0.60f),
                    style = Stroke(width = 1.2.dp.toPx()),
                )

                // Diagonal crystal light sweep
                drawRect(
                    brush = Brush.linearGradient(
                        colors = if (isDark) {
                            listOf(
                                Color.White.copy(alpha = 0.08f),
                                Color.Transparent,
                                Color.White.copy(alpha = 0.05f),
                                Color.Transparent,
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.34f),
                                Color.Transparent,
                                Color.White.copy(alpha = 0.22f),
                                Color.Transparent,
                            )
                        },
                        start = Offset.Zero,
                        end = Offset(w, h),
                    ),
                )
            },
        content = content,
    )
}

@Composable
fun glassBorderBrush(accentTint: Color? = null): Brush {
    val isDark = GoatTheme.colors.isDark
    val top = accentTint?.copy(alpha = if (isDark) 0.85f else 0.78f) ?: GoatTheme.colors.borderBright
    val mid = accentTint?.copy(alpha = if (isDark) 0.35f else 0.48f) ?: GoatTheme.colors.border
    val inner = if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.72f)
    val bottom = accentTint?.copy(alpha = if (isDark) 0.22f else 0.42f) ?: GoatTheme.colors.border
    return Brush.linearGradient(
        colors = listOf(top, mid, inner, bottom),
    )
}

@Composable
fun glassFillBrush(
    topAlpha: Float = 0.20f,
    bottomAlpha: Float = 0.06f,
    tint: Color = Color.White,
): Brush {
    val isDark = GoatTheme.colors.isDark
    val resolvedTop = if (isDark) topAlpha else (topAlpha * 2.15f).coerceIn(0.30f, 0.52f)
    val resolvedBottom = if (isDark) bottomAlpha else (bottomAlpha * 3.1f).coerceIn(0.16f, 0.30f)
    return Brush.linearGradient(
        colors = listOf(
            tint.copy(alpha = resolvedTop),
            Color.White.copy(alpha = (resolvedTop + resolvedBottom) * 0.46f),
            Color.White.copy(alpha = resolvedBottom),
        ),
    )
}

/**
 * Full clear liquid-glass button with translucent tint wash, bright top specular
 * reflection line, crisp gradient border, and ripple click feedback.
 */
@Composable
fun ClearGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = Color.Unspecified,
    height: Dp = 52.dp,
    cornerRadius: Dp = 18.dp,
    fillAlpha: Float = 0.30f,
    content: @Composable RowScope.() -> Unit,
) {
    val isDark = GoatTheme.colors.isDark
    val resolvedContentColor = when {
        contentColor != Color.Unspecified -> contentColor
        isDark -> Color.White
        else -> accent
    }
    val shape = RoundedCornerShape(cornerRadius)
    val rimBrush = if (enabled) {
        Brush.linearGradient(
            colors = if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.78f),
                    accent.copy(alpha = 0.70f),
                    accent.copy(alpha = 0.30f),
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.96f),
                    accent.copy(alpha = 0.72f),
                    accent.copy(alpha = 0.50f),
                )
            },
        )
    } else {
        glassBorderBrush(GoatTheme.colors.border)
    }
    val fillBrush = if (enabled) {
        Brush.linearGradient(
            colors = if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.26f),
                    accent.copy(alpha = fillAlpha),
                    accent.copy(alpha = fillAlpha * 0.58f),
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.62f),
                    accent.copy(alpha = (fillAlpha * 0.78f).coerceIn(0.18f, 0.32f)),
                    accent.copy(alpha = (fillAlpha * 0.58f).coerceIn(0.14f, 0.24f)),
                )
            },
        )
    } else {
        glassFillBrush(topAlpha = 0.08f, bottomAlpha = 0.04f)
    }
    val topSheen = Color.White.copy(alpha = if (enabled) (if (isDark) 0.50f else 0.92f) else 0.25f)

    Box(
        modifier = modifier
            .height(height)
            .alpha(if (enabled) 1f else 0.55f)
            .clip(shape)
            .background(fillBrush)
            .drawBehind {
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            topSheen,
                            Color.Transparent,
                        ),
                    ),
                    start = Offset(size.width * 0.10f, 1.dp.toPx()),
                    end = Offset(size.width * 0.90f, 1.dp.toPx()),
                    strokeWidth = 1.2.dp.toPx(),
                )
            }
            .border(BorderStroke(1.dp, rimBrush), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides resolvedContentColor) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content,
            )
        }
    }
}

@Composable
fun ClearGlassSnackbar(
    data: SnackbarData,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    val topSheen = if (GoatTheme.colors.isDark) Color.White.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.94f)
    Box(
        modifier = modifier
            .padding(horizontal = 18.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        topSheen,
                        GoatTheme.colors.snackbarBackground,
                    ),
                ),
            )
            .border(BorderStroke(1.dp, glassBorderBrush()), shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Text(
            text = data.visuals.message,
            style = MaterialTheme.typography.bodyMedium,
            color = GoatTheme.colors.snackbarContent,
        )
    }
}

@Composable
fun GoatAccentColor(app: EcosystemApp): Color = when (app) {
    EcosystemApp.GOAT_ACCOUNT -> MaterialTheme.colorScheme.primary
    EcosystemApp.CONNECTED_APP -> GoatTheme.colors.sky
}

@Composable
fun GoatContainerColor(app: EcosystemApp): Color = when (app) {
    EcosystemApp.GOAT_ACCOUNT -> GoatTheme.colors.verifiedContainer
    EcosystemApp.CONNECTED_APP -> GoatTheme.colors.skyContainer
}

fun appIcon(app: EcosystemApp): ImageVector = when (app) {
    EcosystemApp.GOAT_ACCOUNT -> Icons.Filled.PhoneAndroid
    EcosystemApp.CONNECTED_APP -> Icons.Filled.Apps
}

@Composable
fun GlassSurfaceCard(
    modifier: Modifier = Modifier,
    borderColor: Color = Color.Unspecified,
    backgroundColor: Color = Color.Unspecified,
    cornerRadius: Dp = 24.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val rimBrush = if (borderColor != Color.Unspecified) {
        glassBorderBrush(borderColor)
    } else {
        glassBorderBrush()
    }
    val fillBrush = if (backgroundColor != Color.Unspecified) {
        Brush.linearGradient(
            colors = listOf(
                backgroundColor,
                backgroundColor.copy(alpha = (backgroundColor.alpha * 0.55f).coerceAtLeast(0.04f)),
            ),
        )
    } else {
        glassFillBrush(topAlpha = 0.20f, bottomAlpha = 0.06f)
    }
    val sheenColor = GoatTheme.colors.glassSheenTop

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fillBrush)
            .drawBehind {
                // Crisp inner top & upper-left liquid glass highlight
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            sheenColor,
                            Color.Transparent,
                        ),
                    ),
                    start = Offset(size.width * 0.06f, 1.dp.toPx()),
                    end = Offset(size.width * 0.94f, 1.dp.toPx()),
                    strokeWidth = 1.2.dp.toPx(),
                )
            }
            .border(BorderStroke(1.dp, rimBrush), shape),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onActionClick != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    accent: Color,
    container: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.16f),
                        container,
                    ),
                ),
            )
            .border(BorderStroke(0.85.dp, accent.copy(alpha = 0.55f)), shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
fun EcosystemAppIconBox(
    app: EcosystemApp,
    size: Dp = 44.dp,
) {
    val accent = GoatAccentColor(app)
    val bg = GoatContainerColor(app)
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.22f),
                        bg,
                    ),
                ),
            )
            .border(BorderStroke(0.9.dp, accent.copy(alpha = 0.55f)), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = appIcon(app),
            contentDescription = app.displayName,
            tint = accent,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

@Composable
fun StatMetricTile(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(glassFillBrush(topAlpha = 0.22f, bottomAlpha = 0.06f))
            .drawBehind {
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.42f),
                            Color.Transparent,
                        ),
                    ),
                    start = Offset(size.width * 0.10f, 1.dp.toPx()),
                    end = Offset(size.width * 0.90f, 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .border(BorderStroke(1.dp, glassBorderBrush(accent.copy(alpha = 0.65f))), shape),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SessionCard(
    session: DeviceSession,
    isCurrentDevice: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val app = session.parsedApp
    val accent = if (session.active) GoatAccentColor(app) else GoatTheme.colors.textMuted
    val shape = RoundedCornerShape(22.dp)
    val borderBrush = when {
        isCurrentDevice && session.active -> glassBorderBrush(MaterialTheme.colorScheme.primary)
        !session.active -> glassBorderBrush(GoatTheme.colors.border)
        else -> glassBorderBrush()
    }
    val fillBrush = if (session.active) {
        glassFillBrush(topAlpha = 0.20f, bottomAlpha = 0.06f)
    } else {
        glassFillBrush(topAlpha = 0.10f, bottomAlpha = 0.03f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("session_card_${session.id}")
            .clip(shape)
            .background(fillBrush)
            .border(BorderStroke(1.dp, borderBrush), shape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EcosystemAppIconBox(app = app, size = 46.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = session.resolvedTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (session.active) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isCurrentDevice && session.active) {
                        StatusPill(
                            text = "This Device",
                            accent = GoatTheme.colors.verified,
                            container = GoatTheme.colors.verifiedContainer,
                        )
                    } else if (!session.active) {
                        StatusPill(
                            text = "Revoked",
                            accent = GoatTheme.colors.danger,
                            container = GoatTheme.colors.dangerContainer,
                        )
                    }
                }

                Text(
                    text = session.resolvedSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val authIcon = when (session.parsedAuthMethod) {
                        AuthMethod.BIOMETRIC_PASSKEY -> Icons.Filled.Fingerprint
                        AuthMethod.AUTO_DETECTED -> Icons.Filled.AutoAwesome
                        AuthMethod.GOOGLE_SSO -> Icons.Filled.VerifiedUser
                    }
                    Icon(
                        imageVector = authIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "${session.parsedAuthMethod.displayName} • ${formatRelativeTime(session.lastActiveAt ?: session.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Inspect connected app",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun SecurityEventRow(
    event: SecurityEvent,
    modifier: Modifier = Modifier,
) {
    val iconAndTint: Pair<ImageVector, Color> = when (event.parsedType) {
        SecurityEventType.SIGN_IN -> Icons.Filled.VerifiedUser to MaterialTheme.colorScheme.primary
        SecurityEventType.BIOMETRIC_UNLOCK -> Icons.Filled.Fingerprint to GoatTheme.colors.verified
        SecurityEventType.BIOMETRIC_TOGGLED -> Icons.Filled.Shield to GoatTheme.colors.gold
        SecurityEventType.PROFILE_UPDATED -> Icons.Filled.Edit to GoatTheme.colors.skyBright
        SecurityEventType.SESSION_AUTHORIZED -> appIcon(event.parsedApp) to GoatAccentColor(event.parsedApp)
        SecurityEventType.SESSION_REVOKED,
        SecurityEventType.REVOKE_ALL_SESSIONS -> Icons.Outlined.RemoveCircleOutline to GoatTheme.colors.danger
        SecurityEventType.APP_LINK_UPDATED -> Icons.Outlined.LockOpen to GoatTheme.colors.sky
    }
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.22f),
                            iconAndTint.second.copy(alpha = 0.18f),
                        ),
                    ),
                )
                .border(BorderStroke(0.85.dp, iconAndTint.second.copy(alpha = 0.45f)), shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = iconAndTint.first,
                contentDescription = null,
                tint = iconAndTint.second,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = event.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${event.parsedType.label} • ${formatRelativeTime(event.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun BiometricPulseOrb(
    modifier: Modifier = Modifier,
    size: Dp = 148.dp,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val transition = rememberInfiniteTransition(label = "biometric_pulse")
    val ring1 by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring1",
    )
    val ring2 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, delayMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring2",
    )

    val isDark = GoatTheme.colors.isDark
    val ringColor = if (isDark) Color.White else accent
    val orbIconTint = if (isDark) Color.White else accent

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxRadius = this.size.minDimension / 2f
            drawCircle(
                color = accent.copy(alpha = (1f - ring1) * 0.56f),
                radius = maxRadius * ring1,
                style = Stroke(width = 2.dp.toPx()),
            )
            drawCircle(
                color = ringColor.copy(alpha = (1f - ring2) * 0.42f),
                radius = maxRadius * ring2,
                style = Stroke(width = 1.5.dp.toPx()),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = if (isDark) 0.36f else 0.24f),
                        accent.copy(alpha = if (isDark) 0.08f else 0.04f),
                    ),
                ),
                radius = maxRadius * 0.64f,
            )
        }
        Box(
            modifier = Modifier
                .size(size * 0.52f)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.32f else 0.85f),
                            accent.copy(alpha = if (isDark) 0.22f else 0.16f),
                        ),
                    ),
                )
                .border(BorderStroke(1.2.dp, glassBorderBrush(accent)), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Fingerprint,
                contentDescription = "Biometric verification",
                tint = orbIconTint,
                modifier = Modifier.size(size * 0.29f),
            )
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(shape)
                .background(glassFillBrush(topAlpha = 0.22f, bottomAlpha = 0.07f))
                .border(BorderStroke(1.dp, glassBorderBrush()), shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

fun formatRelativeTime(timestamp: Timestamp?): String {
    if (timestamp == null) return "Just now"
    val nowMs = System.currentTimeMillis()
    val thenMs = timestamp.toDate().time
    val diffSec = max(0L, (nowMs - thenMs) / 1000L)
    return when {
        diffSec < 60 -> "Just now"
        diffSec < 3600 -> "${diffSec / 60}m ago"
        diffSec < 86400 -> "${diffSec / 3600}h ago"
        diffSec < 604800 -> "${diffSec / 86400}d ago"
        else -> SimpleDateFormat("MMM d", Locale.US).format(timestamp.toDate())
    }
}

fun formatFullTimestamp(timestamp: Timestamp?): String {
    if (timestamp == null) return "Pending sync"
    return SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(timestamp.toDate())
}

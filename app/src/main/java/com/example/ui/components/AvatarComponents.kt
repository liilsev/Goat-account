package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.GoatAvatar
import com.example.ui.theme.GoatTheme
import java.io.File

@Composable
fun GoatProfileAvatar(
    photoUrl: String?,
    customLocalPath: String?,
    initials: String,
    size: Dp = 58.dp,
    modifier: Modifier = Modifier,
    borderColor: Color = Color.Unspecified,
) {
    val builtIn = GoatAvatar.fromKey(photoUrl)
    val localFile = customLocalPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    val model: Any? = when {
        localFile != null -> localFile
        builtIn != null -> builtIn.drawableRes
        !photoUrl.isNullOrBlank() && (photoUrl.startsWith("http://") || photoUrl.startsWith("https://")) -> photoUrl
        else -> null
    }
    val previewPainter = if (LocalInspectionMode.current && builtIn != null) {
        painterResource(builtIn.drawableRes)
    } else {
        null
    }
    val rimBrush = if (borderColor != Color.Unspecified) {
        glassBorderBrush(borderColor)
    } else {
        glassBorderBrush(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        GoatTheme.colors.gold,
                    ),
                ),
            )
            .border(BorderStroke(1.5.dp, rimBrush), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = builtIn?.label ?: "Profile picture",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = initials,
                style = if (size >= 84.dp) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun GoatAvatarOptionTile(
    avatar: GoatAvatar,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = when (avatar) {
        GoatAvatar.EMERALD -> MaterialTheme.colorScheme.primary
        GoatAvatar.GOLD -> GoatTheme.colors.goldBright
        GoatAvatar.SKY -> GoatTheme.colors.sky
        GoatAvatar.CRIMSON -> GoatTheme.colors.danger
    }
    val shape = RoundedCornerShape(18.dp)
    val preview = if (LocalInspectionMode.current) painterResource(avatar.drawableRes) else null

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) accent.copy(alpha = 0.16f) else GoatTheme.colors.glassFill,
            )
            .border(
                BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    brush = if (selected) glassBorderBrush(accent) else glassBorderBrush(),
                ),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag("goat_avatar_${avatar.name.lowercase()}"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .border(
                        BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) accent else GoatTheme.colors.borderSubtle,
                        ),
                        CircleShape,
                    ),
            ) {
                AsyncImage(
                    model = avatar.drawableRes,
                    contentDescription = avatar.label,
                    placeholder = preview,
                    error = preview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (selected) {
                    val checkContrast = if (GoatTheme.colors.isDark) Color(0xFF060911) else Color.White
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(accent)
                            .border(BorderStroke(1.5.dp, checkContrast), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selected",
                            tint = checkContrast,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Text(
                text = avatar.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun PickPhotoGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(glassFillBrush(topAlpha = 0.16f, bottomAlpha = 0.05f))
            .border(BorderStroke(1.dp, glassBorderBrush()), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("pick_photo_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.PhotoLibrary,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "Choose Photo",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

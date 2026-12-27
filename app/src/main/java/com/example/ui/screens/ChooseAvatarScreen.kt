package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.GoatAvatar
import com.example.ui.components.ClearGlassBackdrop
import com.example.ui.components.ClearGlassButton
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.GoatAvatarOptionTile
import com.example.ui.components.GoatProfileAvatar

/**
 * Mandatory avatar selection step shown to new accounts before entering Goat Account.
 * Cannot be dismissed or skipped — user must pick one of the provided Goat avatars.
 */
@Composable
fun ChooseAvatarScreen(
    displayName: String,
    isBusy: Boolean,
    onConfirmAvatar: (GoatAvatar) -> Unit,
) {
    // Block back navigation until a starter Goat avatar is chosen
    BackHandler(enabled = true) {}

    var selected by remember { mutableStateOf<GoatAvatar?>(null) }
    val initials = displayName.split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "G" }

    ClearGlassBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassSurfaceCard(
                cornerRadius = 28.dp,
                contentPadding = 22.dp,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GoatProfileAvatar(
                        photoUrl = selected?.key,
                        customLocalPath = null,
                        initials = initials,
                        size = 92.dp,
                    )

                    Text(
                        text = "Choose Your Goat Avatar",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = "Select one of the provided Goat avatars to finish creating your account. You can upload your own photo anytime later.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val rows = GoatAvatar.entries.chunked(2)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                pair.forEach { avatar ->
                                    GoatAvatarOptionTile(
                                        avatar = avatar,
                                        selected = selected == avatar,
                                        onClick = { selected = avatar },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    ClearGlassButton(
                        onClick = { selected?.let(onConfirmAvatar) },
                        enabled = selected != null && !isBusy,
                        accent = MaterialTheme.colorScheme.primary,
                        height = 54.dp,
                        cornerRadius = 18.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_avatar_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = androidx.compose.material3.LocalContentColor.current,
                                strokeWidth = 2.5.dp,
                            )
                        } else {
                            Text(
                                text = if (selected != null) "Continue as ${selected?.label}" else "Select an Avatar to Continue",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

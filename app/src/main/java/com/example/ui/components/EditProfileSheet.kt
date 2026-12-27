package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.GoatAvatar
import com.example.data.UserProfile
import com.example.data.formatUserNumber
import com.example.data.savePickedAvatarToInternalStorage
import com.example.ui.theme.GoatTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileSheet(
    userId: String,
    profile: UserProfile?,
    customAvatarPath: String?,
    fallbackName: String,
    fallbackEmail: String?,
    fallbackUserNumber: Long,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCopyMessage: (String) -> Unit,
    onSelectGoatAvatar: (GoatAvatar) -> Unit,
    onCustomAvatarSaved: (String) -> Unit,
    onSave: (displayName: String, handle: String, bio: String, phone: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val resolvedNumber = profile?.effectiveUserNumber?.takeIf { it > 0L } ?: fallbackUserNumber

    var displayName by remember(profile?.displayName, fallbackName) {
        mutableStateOf(profile?.displayName?.ifBlank { fallbackName } ?: fallbackName)
    }
    var handle by remember(profile?.goatHandle) {
        mutableStateOf((profile?.goatHandle ?: "@member").removePrefix("@"))
    }
    var bio by remember(profile?.bio) {
        mutableStateOf(profile?.bio.orEmpty())
    }
    var phone by remember(profile?.phoneNumber) {
        mutableStateOf(profile?.phoneNumber.orEmpty())
    }
    var isSavingPhoto by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            isSavingPhoto = true
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    savePickedAvatarToInternalStorage(context, userId, uri)
                }
                isSavingPhoto = false
                if (savedPath != null) {
                    onCustomAvatarSaved(savedPath)
                } else {
                    onCopyMessage("Could not load selected image.")
                }
            }
        }
    }

    val initials = displayName.split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "G" }

    val selectedBuiltIn = GoatAvatar.fromKey(profile?.photoUrl)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GoatTheme.colors.glassFillSheet,
        scrimColor = GoatTheme.colors.modalScrim,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = "Edit Account Info",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            // Profile Picture + Goat Avatar Switcher
            val avatarCardShape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(avatarCardShape)
                    .background(glassFillBrush(topAlpha = 0.14f, bottomAlpha = 0.045f))
                    .border(BorderStroke(1.dp, glassBorderBrush()), avatarCardShape)
                    .padding(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            GoatProfileAvatar(
                                photoUrl = profile?.photoUrl,
                                customLocalPath = customAvatarPath,
                                initials = initials,
                                size = 66.dp,
                            )
                            if (isSavingPhoto) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(26.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.5.dp,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Profile Picture",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            PickPhotoGlassButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                            )
                        }
                    }

                    Text(
                        text = "Or pick a Goat avatar",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GoatAvatar.entries.forEach { avatar ->
                            val isSelected = customAvatarPath.isNullOrBlank() && selectedBuiltIn == avatar
                            val accent = when (avatar) {
                                GoatAvatar.EMERALD -> MaterialTheme.colorScheme.primary
                                GoatAvatar.GOLD -> GoatTheme.colors.goldBright
                                GoatAvatar.SKY -> GoatTheme.colors.sky
                                GoatAvatar.CRIMSON -> GoatTheme.colors.danger
                            }
                            val preview = if (LocalInspectionMode.current) painterResource(avatar.drawableRes) else null
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isBusy) { onSelectGoatAvatar(avatar) }
                                    .padding(4.dp)
                                    .testTag("sheet_avatar_${avatar.name.lowercase()}"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .border(
                                            BorderStroke(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) accent else GoatTheme.colors.border,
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
                                    if (isSelected) {
                                        val checkContrast = if (GoatTheme.colors.isDark) Color(0xFF060911) else Color.White
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(accent)
                                                .border(BorderStroke(1.dp, checkContrast), CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "Selected",
                                                tint = checkContrast,
                                                modifier = Modifier.size(12.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = avatar.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // Read-only Numeric User ID banner
            val bannerShape = RoundedCornerShape(16.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(bannerShape)
                    .background(glassFillBrush(topAlpha = 0.14f, bottomAlpha = 0.04f, tint = GoatTheme.colors.gold))
                    .border(BorderStroke(1.dp, glassBorderBrush(GoatTheme.colors.gold.copy(alpha = 0.55f))), bannerShape),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Badge,
                        contentDescription = null,
                        tint = GoatTheme.colors.goldBright,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "User ID Number (Permanent)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatUserNumber(resolvedNumber),
                            style = MaterialTheme.typography.titleMedium,
                            color = GoatTheme.colors.goldBright,
                        )
                    }
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(resolvedNumber.toString()))
                            onCopyMessage("Copied User ID number.")
                        },
                        modifier = Modifier.testTag("edit_sheet_copy_id_button"),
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

            OutlinedTextField(
                value = displayName,
                onValueChange = {
                    displayName = it.take(80)
                    validationError = null
                },
                label = { Text("Display Name") },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = GoatTheme.colors.border,
                    focusedContainerColor = GoatTheme.colors.glassFillElevated,
                    unfocusedContainerColor = GoatTheme.colors.glassFill,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_display_name_input"),
            )

            OutlinedTextField(
                value = handle,
                onValueChange = {
                    handle = it.removePrefix("@").take(39)
                    validationError = null
                },
                label = { Text("Handle") },
                leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = GoatTheme.colors.border,
                    focusedContainerColor = GoatTheme.colors.glassFillElevated,
                    unfocusedContainerColor = GoatTheme.colors.glassFill,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_handle_input"),
            )

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.take(24) },
                label = { Text("Phone Number (Optional)") },
                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = GoatTheme.colors.border,
                    focusedContainerColor = GoatTheme.colors.glassFillElevated,
                    unfocusedContainerColor = GoatTheme.colors.glassFill,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_phone_input"),
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(160) },
                label = { Text("About / Note (Optional)") },
                minLines = 2,
                maxLines = 3,
                supportingText = { Text("${bio.length}/160") },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = GoatTheme.colors.border,
                    focusedContainerColor = GoatTheme.colors.glassFillElevated,
                    unfocusedContainerColor = GoatTheme.colors.glassFill,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_bio_input"),
            )

            if (!fallbackEmail.isNullOrBlank()) {
                Text(
                    text = "Email: $fallbackEmail",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = GoatTheme.colors.danger,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("edit_profile_cancel_button"),
                ) {
                    Text("Cancel")
                }
                ClearGlassButton(
                    onClick = {
                        val trimmedName = displayName.trim()
                        val cleanedHandle = handle.trim().replace(Regex("[^a-zA-Z0-9._-]"), "")
                        when {
                            trimmedName.isBlank() -> validationError = "Display name cannot be empty."
                            cleanedHandle.isBlank() -> validationError = "Handle must contain letters or numbers."
                            else -> onSave(trimmedName, cleanedHandle, bio.trim(), phone.trim())
                        }
                    },
                    enabled = !isBusy,
                    accent = MaterialTheme.colorScheme.primary,
                    height = 50.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier
                        .weight(2f)
                        .testTag("edit_profile_save_button"),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = androidx.compose.material3.LocalContentColor.current,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("Save Changes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

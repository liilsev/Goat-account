package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.DevicePreferences
import com.example.data.GoatAccountRepository
import com.example.data.UiState
import com.example.data.signOutSafely
import com.example.ui.components.ClearGlassBackdrop
import com.example.ui.components.ClearGlassSnackbar
import com.example.ui.components.EditProfileSheet
import com.example.ui.components.glassBorderBrush
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BiometricLockScreen
import com.example.ui.screens.ChooseAvatarScreen
import com.example.ui.screens.EmailVerificationScreen
import com.example.ui.screens.HubScreen
import com.example.ui.screens.SecurityScreen
import com.example.ui.screens.SessionsScreen
import com.example.ui.theme.GoatTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.collectLatest

@Composable
fun GoatAccountApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val isPasswordAccount = user.providerData.any { it.providerId == "password" }
            var isEmailVerified by remember(user.uid) { mutableStateOf(user.isEmailVerified) }
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }
            val devicePreferences = remember(context) { DevicePreferences(context.applicationContext) }

            if (isPasswordAccount && !isEmailVerified) {
                EmailVerificationScreen(
                    email = user.email.orEmpty(),
                    onVerified = {
                        isEmailVerified = true
                        currentUser = Firebase.auth.currentUser
                    },
                    onSignOutRequested = {
                        signOutSafely(
                            credentialManager = credentialManager,
                            devicePreferences = devicePreferences,
                            scope = scope,
                        )
                    },
                )
            } else {
                AuthenticatedGoatShell(user = Firebase.auth.currentUser ?: user)
            }
        }
    }
}

@Composable
private fun AuthenticatedGoatShell(
    user: FirebaseUser,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val devicePreferences = remember(context) { DevicePreferences(context.applicationContext) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: GoatAccountViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                GoatAccountViewModel(
                    repository = GoatAccountRepository(db, DevicePreferences(app.applicationContext)),
                    currentUser = user,
                )
            }
        },
    )

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val sessionFilter by viewModel.sessionFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val currentSessionId by viewModel.currentSessionId.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val editProfileOpen by viewModel.editProfileOpen.collectAsStateWithLifecycle()

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val eventsState by viewModel.eventsState.collectAsStateWithLifecycle()
    val detectedApps by viewModel.detectedAppsState.collectAsStateWithLifecycle()
    val customAvatarPath by viewModel.customAvatarPathState.collectAsStateWithLifecycle()

    val localBiometricLock by devicePreferences.biometricLockFlow.collectAsStateWithLifecycle(initialValue = false)
    val profile = (profileState as? UiState.Success)?.data
    val biometricEnabled = profile?.biometricEnabled ?: localBiometricLock

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (selectedTab != GoatTab.ACCOUNT) {
        BackHandler { viewModel.selectTab(GoatTab.ACCOUNT) }
    }

    fun handleSignOut() {
        signOutSafely(
            credentialManager = credentialManager,
            devicePreferences = devicePreferences,
            scope = scope,
        )
    }

    if (biometricEnabled && !isVaultUnlocked) {
        BiometricLockScreen(
            accountLabel = profile?.goatHandle ?: user.email ?: "your Goat Account",
            onUnlocked = { viewModel.markVaultUnlocked(logEvent = true) },
            onSignOutRequested = ::handleSignOut,
        )
        return
    }

    val pendingName = remember(user.uid) {
        com.example.data.pendingRegistrationDisplayName.also {
            com.example.data.pendingRegistrationDisplayName = null
        }
    }
    val displayName = user.displayName?.takeIf { it.isNotBlank() }
        ?: pendingName?.takeIf { it.isNotBlank() }
        ?: user.email?.substringBefore("@")
        ?: "Goat Member"

    // Force new accounts to choose one of the provided Goat avatars before continuing
    val needsStarterAvatar = profileState is UiState.Success &&
        profile != null &&
        profile.photoUrl.isNullOrBlank() &&
        customAvatarPath.isNullOrBlank()

    if (needsStarterAvatar) {
        ChooseAvatarScreen(
            displayName = profile?.displayName?.ifBlank { displayName } ?: displayName,
            isBusy = isBusy,
            onConfirmAvatar = { avatar ->
                viewModel.selectGoatAvatar(avatar)
            },
        )
        return
    }

    val effectiveUserNumber = profile?.effectiveUserNumber?.takeIf { it > 0L }
        ?: viewModel.fallbackUserNumber

    ClearGlassBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        ClearGlassSnackbar(data = data)
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        FloatingGlassBottomBar(
                            selectedTab = selectedTab,
                            onSelectTab = viewModel::selectTab,
                        )
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = GoatTheme.colors.glassFillNav,
                            modifier = Modifier
                                .fillMaxHeight()
                                .border(
                                    width = 1.dp,
                                    color = GoatTheme.colors.borderSubtle,
                                )
                                .windowInsetsPadding(WindowInsets.navigationBars),
                        ) {
                            Spacer(modifier = Modifier.height(16.dp))
                            GoatTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    when (selectedTab) {
                        GoatTab.ACCOUNT -> HubScreen(
                            displayName = displayName,
                            email = user.email,
                            fallbackUserNumber = viewModel.fallbackUserNumber,
                            customAvatarPath = customAvatarPath,
                            profileState = profileState,
                            sessionsState = sessionsState,
                            eventsState = eventsState,
                            onEditProfile = viewModel::openEditProfile,
                            onViewAllSessions = { viewModel.selectTab(GoatTab.SESSIONS) },
                            onOpenSecurity = { viewModel.selectTab(GoatTab.SECURITY) },
                            onMessage = viewModel::showMessage,
                        )

                        GoatTab.SESSIONS -> SessionsScreen(
                            sessionsState = sessionsState,
                            detectedApps = detectedApps,
                            currentSessionId = currentSessionId,
                            selectedFilter = sessionFilter,
                            searchQuery = searchQuery,
                            biometricEnabled = biometricEnabled,
                            isBusy = isBusy,
                            onFilterChange = viewModel::setSessionFilter,
                            onSearchChange = viewModel::setSearchQuery,
                            onRevokeSession = viewModel::revokeSession,
                            onRevokeAllOthers = viewModel::revokeAllOtherSessions,
                            onDeleteRevoked = viewModel::deleteRevokedSession,
                            onBiometricMessage = viewModel::showMessage,
                        )

                        GoatTab.SECURITY -> SecurityScreen(
                            fallbackUserNumber = viewModel.fallbackUserNumber,
                            profileState = profileState,
                            eventsState = eventsState,
                            isBusy = isBusy,
                            onUpdateBiometricSettings = viewModel::updateBiometricSettings,
                            onLockVaultNow = viewModel::lockVault,
                            onSignOut = ::handleSignOut,
                            onMessage = viewModel::showMessage,
                        )
                    }
                }
            }
        }

        if (editProfileOpen) {
            EditProfileSheet(
                userId = user.uid,
                profile = profile,
                customAvatarPath = customAvatarPath,
                fallbackName = displayName,
                fallbackEmail = user.email,
                fallbackUserNumber = effectiveUserNumber,
                isBusy = isBusy,
                onDismiss = viewModel::closeEditProfile,
                onCopyMessage = viewModel::showMessage,
                onSelectGoatAvatar = { avatar -> viewModel.selectGoatAvatar(avatar) },
                onCustomAvatarSaved = viewModel::onCustomAvatarSaved,
                onSave = { name, handle, bio, phone ->
                    viewModel.saveProfileChanges(
                        displayName = name,
                        goatHandle = handle,
                        bio = bio,
                        phoneNumber = phone,
                        existingEmail = user.email,
                        userNumber = effectiveUserNumber,
                    )
                },
            )
        }
        }
    }
}

@Composable
private fun FloatingGlassBottomBar(
    selectedTab: GoatTab,
    onSelectTab: (GoatTab) -> Unit,
) {
    val capsuleShape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        val isDark = GoatTheme.colors.isDark
        Row(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clip(capsuleShape)
                .background(
                    Brush.linearGradient(
                        colors = if (isDark) {
                            listOf(
                                Color.White.copy(alpha = 0.28f),
                                GoatTheme.colors.glassFillNav,
                                Color.White.copy(alpha = 0.14f),
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.66f),
                                Color(0x52DCEAF8),
                                Color.White.copy(alpha = 0.40f),
                            )
                        },
                    ),
                )
                .border(BorderStroke(1.2.dp, glassBorderBrush()), capsuleShape)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GoatTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                val pillShape = RoundedCornerShape(22.dp)
                val activeBg = if (selected) {
                    Brush.linearGradient(
                        colors = if (isDark) {
                            listOf(
                                Color.White.copy(alpha = 0.28f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.34f),
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.72f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                            )
                        },
                    )
                } else {
                    Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                }
                val contentColor = if (selected) {
                    MaterialTheme.colorScheme.onBackground
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(pillShape)
                        .background(activeBg)
                        .then(
                            if (selected) {
                                Modifier.border(
                                    BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                    pillShape,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onSelectTab(tab) }
                        .testTag("nav_tab_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = tabIcon(tab, selected),
                        contentDescription = tab.label,
                        tint = if (selected) GoatTheme.colors.verified else contentColor,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = contentColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun tabIcon(tab: GoatTab, selected: Boolean): ImageVector = when (tab) {
    GoatTab.ACCOUNT -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
    GoatTab.SESSIONS -> if (selected) Icons.Filled.Apps else Icons.Outlined.Apps
    GoatTab.SECURITY -> if (selected) Icons.Filled.Shield else Icons.Outlined.Shield
}

package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BiometricScope
import com.example.data.DetectedConnectedApp
import com.example.data.DeviceSession
import com.example.data.GoatAccountRepository
import com.example.data.GoatAvatar
import com.example.data.SecurityEvent
import com.example.data.SessionFilter
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.generateNumericUserId
import com.example.data.unwrapFirestoreError
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class GoatTab(val label: String) {
    ACCOUNT("Account"),
    SESSIONS("Apps"),
    SECURITY("Security"),
}

class GoatAccountViewModel(
    private val repository: GoatAccountRepository,
    private val currentUser: FirebaseUser,
) : ViewModel() {

    val userId: String = currentUser.uid
    val fallbackUserNumber: Long = generateNumericUserId(currentUser.uid)

    private val _selectedTab = MutableStateFlow(GoatTab.ACCOUNT)
    val selectedTab: StateFlow<GoatTab> = _selectedTab.asStateFlow()

    private val _sessionFilter = MutableStateFlow(SessionFilter.ALL)
    val sessionFilter: StateFlow<SessionFilter> = _sessionFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _currentSessionId = MutableStateFlow<String?>(null)
    val currentSessionId: StateFlow<String?> = _currentSessionId.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _editProfileOpen = MutableStateFlow(false)
    val editProfileOpen: StateFlow<Boolean> = _editProfileOpen.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(userId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = error.unwrapFirestoreError() as? FirebaseFirestoreException
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", firestoreError ?: error)
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val sessionsState: StateFlow<UiState<List<DeviceSession>>> = repository.observeSessions(userId)
        .map<List<DeviceSession>, UiState<List<DeviceSession>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = error.unwrapFirestoreError() as? FirebaseFirestoreException
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing sessions", firestoreError ?: error)
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load sessions"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val eventsState: StateFlow<UiState<List<SecurityEvent>>> = repository.observeSecurityEvents(userId)
        .map<List<SecurityEvent>, UiState<List<SecurityEvent>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = error.unwrapFirestoreError() as? FirebaseFirestoreException
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing security events", firestoreError ?: error)
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load activity log"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val detectedAppsState: StateFlow<List<DetectedConnectedApp>> = repository.observeDetectedApps()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList(),
        )

    val customAvatarPathState: StateFlow<String?> = repository.observeCustomAvatarPath(userId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = null,
        )

    init {
        viewModelScope.launch {
            repository.ensureAccountInitialized(currentUser)
                .onSuccess { sessionId ->
                    _currentSessionId.value = sessionId
                    repository.observeDetectedApps().collectLatest { apps ->
                        if (apps.isNotEmpty()) {
                            repository.syncDetectedApps(userId, apps)
                        }
                    }
                }
                .onFailure { error ->
                    _snackbarEvents.tryEmit(error.localizedMessage ?: "Unable to sync account.")
                }
        }
    }

    fun selectTab(tab: GoatTab) {
        _selectedTab.value = tab
    }

    fun openEditProfile() {
        _editProfileOpen.value = true
    }

    fun closeEditProfile() {
        _editProfileOpen.value = false
    }

    fun setSessionFilter(filter: SessionFilter) {
        _sessionFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun markVaultUnlocked(logEvent: Boolean = false) {
        _isVaultUnlocked.value = true
        if (logEvent) {
            viewModelScope.launch { repository.logBiometricUnlock(userId) }
        }
    }

    fun lockVault() {
        _isVaultUnlocked.value = false
    }

    fun showMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    fun saveProfileChanges(
        displayName: String,
        goatHandle: String,
        bio: String,
        phoneNumber: String,
        existingEmail: String?,
        userNumber: Long,
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateUserProfile(
                userId = userId,
                displayNameRaw = displayName,
                goatHandleRaw = goatHandle,
                bioRaw = bio,
                phoneRaw = phoneNumber,
                existingEmail = existingEmail,
                userNumber = userNumber,
            ).onSuccess {
                _editProfileOpen.value = false
                _snackbarEvents.tryEmit("Profile info saved.")
                onSaved()
            }.onFailure { error ->
                _snackbarEvents.tryEmit(error.localizedMessage ?: "Could not save profile info.")
            }
            _isBusy.value = false
        }
    }

    fun selectGoatAvatar(avatar: GoatAvatar, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.selectGoatAvatar(userId, avatar)
                .onSuccess {
                    _snackbarEvents.tryEmit("Avatar set to ${avatar.label}.")
                    onDone()
                }
                .onFailure { error ->
                    _snackbarEvents.tryEmit(error.localizedMessage ?: "Could not save avatar.")
                }
            _isBusy.value = false
        }
    }

    fun onCustomAvatarSaved(path: String) {
        repository.setCustomAvatarLocalPath(userId, path)
        _snackbarEvents.tryEmit("Profile photo updated from device storage.")
    }

    fun updateBiometricSettings(
        enabled: Boolean,
        scope: BiometricScope,
        requireForSensitiveActions: Boolean,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateBiometricSettings(userId, enabled, scope, requireForSensitiveActions)
                .onSuccess {
                    if (enabled) _isVaultUnlocked.value = true
                    _snackbarEvents.tryEmit(
                        if (enabled) "Biometric protection updated." else "Biometric lock turned off.",
                    )
                }
                .onFailure { error ->
                    _snackbarEvents.tryEmit(error.localizedMessage ?: "Could not save biometric setting.")
                }
            _isBusy.value = false
        }
    }

    fun revokeSession(session: DeviceSession, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.revokeSession(userId, session)
                .onSuccess {
                    _snackbarEvents.tryEmit("Revoked access for ${session.resolvedTitle}.")
                    onDone()
                }
                .onFailure { error ->
                    _snackbarEvents.tryEmit(error.localizedMessage ?: "Failed to revoke access.")
                }
            _isBusy.value = false
        }
    }

    fun revokeAllOtherSessions(sessions: List<DeviceSession>, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.revokeAllOtherSessions(userId, sessions, _currentSessionId.value)
                .onSuccess { count ->
                    _snackbarEvents.tryEmit(
                        if (count == 0) "No other connected apps to revoke."
                        else "Revoked access across $count connected app(s).",
                    )
                    onDone()
                }
                .onFailure { error ->
                    _snackbarEvents.tryEmit(error.localizedMessage ?: "Failed to revoke connected apps.")
                }
            _isBusy.value = false
        }
    }

    fun deleteRevokedSession(session: DeviceSession, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteRevokedSession(userId, session)
                .onSuccess {
                    _snackbarEvents.tryEmit("Removed ${session.resolvedTitle} from history.")
                    onDone()
                }
                .onFailure { error ->
                    _snackbarEvents.tryEmit(error.localizedMessage ?: "Failed to remove record.")
                }
            _isBusy.value = false
        }
    }

    private companion object {
        const val TAG = "GoatAccountVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}

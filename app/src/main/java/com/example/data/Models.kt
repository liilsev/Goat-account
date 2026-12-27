package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class EcosystemApp(val displayName: String, val shortLabel: String, val schemeValue: String) {
    GOAT_ACCOUNT("Goat Account", "This Device", "goat_account"),
    CONNECTED_APP("Connected App", "Connected App", "connected_app");

    companion object {
        fun fromRaw(raw: String?): EcosystemApp = when {
            raw.equals(GOAT_ACCOUNT.name, ignoreCase = true) ||
                raw.equals(GOAT_ACCOUNT.schemeValue, ignoreCase = true) -> GOAT_ACCOUNT
            else -> CONNECTED_APP
        }
    }
}

enum class AuthMethod(val displayName: String) {
    GOOGLE_SSO("Google"),
    BIOMETRIC_PASSKEY("Biometric"),
    AUTO_DETECTED("Auto-Detected");

    companion object {
        fun fromRaw(raw: String?): AuthMethod = when {
            raw.equals(GOOGLE_SSO.name, ignoreCase = true) -> GOOGLE_SSO
            raw.equals(BIOMETRIC_PASSKEY.name, ignoreCase = true) -> BIOMETRIC_PASSKEY
            else -> AUTO_DETECTED
        }
    }
}

enum class SessionStatus(val displayName: String) {
    ACTIVE("Active"),
    REVOKED("Revoked");

    companion object {
        fun fromRaw(raw: String?): SessionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class BiometricScope(val displayName: String, val description: String) {
    ALL_APPS("All Account Data", "Protect account profile, synced data, and connected apps"),
    CONNECTED_APPS("Connected Apps", "Require verification when connected apps request account access"),
    VAULT_ONLY("Vault Only", "Protect opening Goat Account on this device");

    companion object {
        fun fromRaw(raw: String?): BiometricScope = when {
            raw.equals(ALL_APPS.name, ignoreCase = true) -> ALL_APPS
            raw.equals(VAULT_ONLY.name, ignoreCase = true) -> VAULT_ONLY
            raw.equals(CONNECTED_APPS.name, ignoreCase = true) ||
                raw.equals("TV_AND_BROWSER", ignoreCase = true) -> CONNECTED_APPS
            else -> ALL_APPS
        }
    }
}

enum class SecurityEventType(val label: String) {
    SIGN_IN("Account Active"),
    BIOMETRIC_UNLOCK("Biometric Unlock"),
    BIOMETRIC_TOGGLED("Biometric Setting"),
    PROFILE_UPDATED("Profile Updated"),
    SESSION_AUTHORIZED("App Connected"),
    SESSION_REVOKED("Access Revoked"),
    REVOKE_ALL_SESSIONS("Bulk Revocation"),
    APP_LINK_UPDATED("Storage Setting");

    companion object {
        fun fromRaw(raw: String?): SecurityEventType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SIGN_IN
    }
}

/**
 * Generates a deterministic, stable 10-digit numeric Goat Account ID from the Firebase Auth UID.
 * Always falls in the inclusive range [1_000_000_000, 9_999_999_999] matching firestore.rules.
 */
fun generateNumericUserId(uid: String): Long {
    val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
    var value = 0L
    for (i in 0 until 8) {
        value = (value shl 8) or (digest[i].toLong() and 0xFFL)
    }
    val positive = value and Long.MAX_VALUE
    return 1_000_000_000L + (positive % 9_000_000_000L)
}

/**
 * Generates a deterministic sanitized hex identifier for an Android package name.
 */
fun packageHash(packageName: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(packageName.toByteArray(Charsets.UTF_8))
    return digest.take(8).joinToString("") { byte -> "%02x".format(byte) }
}

fun formatUserNumber(userNumber: Long): String {
    if (userNumber <= 0L) return "—"
    val digits = userNumber.toString()
    return if (digits.length == 10) {
        "${digits.substring(0, 3)} ${digits.substring(3, 6)} ${digits.substring(6, 10)}"
    } else {
        digits
    }
}

@Keep
data class DetectedConnectedApp(
    val packageName: String,
    val appName: String,
    val firstDetectedAtMs: Long,
    val lastAccessedAtMs: Long,
    val accessCount: Int,
    val revoked: Boolean = false,
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userNumber: Long = 0L,
    val displayName: String = "",
    val email: String? = null,
    val goatHandle: String = "@goat",
    val bio: String? = null,
    val phoneNumber: String? = null,
    val photoUrl: String? = null,
    val biometricEnabled: Boolean = false,
    val biometricScope: String = BiometricScope.ALL_APPS.name,
    val requireBiometricForPairing: Boolean = true,
    val browserLinked: Boolean = true,
    val tvLinked: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedScope: BiometricScope
        get() = BiometricScope.fromRaw(biometricScope)

    val effectiveUserNumber: Long
        get() = if (userNumber in 1_000_000_000L..9_999_999_999L) {
            userNumber
        } else if (userId.isNotBlank()) {
            generateNumericUserId(userId)
        } else {
            0L
        }
}

@Keep
@IgnoreExtraProperties
data class DeviceSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appType: String = EcosystemApp.GOAT_ACCOUNT.name,
    val deviceName: String = "",
    val deviceId: String = "",
    val platform: String = "",
    val authMethod: String = AuthMethod.GOOGLE_SSO.name,
    val packageName: String? = null,
    val appLabel: String? = null,
    val locationLabel: String? = null,
    val status: String = SessionStatus.ACTIVE.name,
    val revokedReason: String? = null,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val revokedAt: Timestamp? = null,
) {
    val parsedApp: EcosystemApp get() = EcosystemApp.fromRaw(appType)
    val parsedAuthMethod: AuthMethod get() = AuthMethod.fromRaw(authMethod)
    val parsedStatus: SessionStatus get() = SessionStatus.fromRaw(status)
    val active: Boolean get() = parsedStatus == SessionStatus.ACTIVE

    val resolvedTitle: String
        get() = appLabel?.takeIf { it.isNotBlank() }
            ?: deviceName.ifBlank { parsedApp.displayName }

    val resolvedSubtitle: String
        get() = if (parsedApp == EcosystemApp.CONNECTED_APP) {
            packageName?.takeIf { it.isNotBlank() } ?: platform.ifBlank { "Connected App" }
        } else {
            platform.ifBlank { "This Device" }
        }
}

@Keep
@IgnoreExtraProperties
data class SecurityEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = SecurityEventType.SIGN_IN.name,
    val appType: String = EcosystemApp.GOAT_ACCOUNT.name,
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val parsedType: SecurityEventType get() = SecurityEventType.fromRaw(eventType)
    val parsedApp: EcosystemApp get() = EcosystemApp.fromRaw(appType)
}

enum class SessionFilter(val label: String) {
    ALL("All Active"),
    CONNECTED_APPS("Connected Apps"),
    THIS_DEVICE("This Device"),
    REVOKED("Revoked"),
}

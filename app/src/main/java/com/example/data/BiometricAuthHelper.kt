package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import javax.crypto.KeyGenerator

enum class BiometricCapability(
    val title: String,
    val detail: String,
    val canPrompt: Boolean,
    val canEnroll: Boolean,
) {
    STRONG_READY(
        title = "Class 3 Biometric Ready",
        detail = "Hardware fingerprint or 3D face authentication is enrolled and backed by Android Keystore.",
        canPrompt = true,
        canEnroll = false,
    ),
    WEAK_OR_DEVICE_READY(
        title = "Biometric / Device Lock Ready",
        detail = "Face, fingerprint, or device screen lock is available to confirm Goat Account actions.",
        canPrompt = true,
        canEnroll = false,
    ),
    NONE_ENROLLED(
        title = "No Biometrics Enrolled",
        detail = "Add a fingerprint or face unlock in Android Settings to enable biometric sign-in.",
        canPrompt = false,
        canEnroll = true,
    ),
    NO_HARDWARE(
        title = "No Biometric Sensor",
        detail = "This device lacks biometric hardware. Google Sign-In protects your Goat Account.",
        canPrompt = false,
        canEnroll = false,
    ),
    UNAVAILABLE(
        title = "Biometric Sensor Unavailable",
        detail = "Biometric authentication is currently unavailable. Try again later or use Google Sign-In.",
        canPrompt = false,
        canEnroll = false,
    ),
}

sealed interface BiometricPromptOutcome {
    data object Authenticated : BiometricPromptOutcome
    data class Cancelled(val message: String) : BiometricPromptOutcome
    data class Error(val message: String) : BiometricPromptOutcome
}

private const val TAG = "BiometricAuth"
private const val GOAT_KEYSTORE_ALIAS = "goat_account_biometric_key"

tailrec fun Context?.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

object BiometricAuthHelper {

    fun checkCapability(context: Context): BiometricCapability {
        val manager = BiometricManager.from(context)
        val strongCheck = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        if (strongCheck == BiometricManager.BIOMETRIC_SUCCESS) {
            return BiometricCapability.STRONG_READY
        }

        val combinedAuthenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        }
        return when (manager.canAuthenticate(combinedAuthenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapability.WEAK_OR_DEVICE_READY
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCapability.NONE_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricCapability.NO_HARDWARE
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricCapability.UNAVAILABLE
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> BiometricCapability.UNAVAILABLE
            else -> if (strongCheck == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
                BiometricCapability.NONE_ENROLLED
            } else {
                BiometricCapability.UNAVAILABLE
            }
        }
    }

    /**
     * Generates a biometric-bound AES-256 key in Android Keystore on strong-biometric devices
     * so Goat Account lock enrollment is hardware-backed when supported.
     */
    fun ensureKeystoreKey(context: Context): Boolean {
        if (checkCapability(context) != BiometricCapability.STRONG_READY) return false
        return try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (keyStore.containsAlias(GOAT_KEYSTORE_ALIAS)) return true
            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                "AndroidKeyStore",
            )
            val builder = KeyGenParameterSpec.Builder(
                GOAT_KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setUserAuthenticationRequired(true)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setUserAuthenticationParameters(
                    60,
                    KeyProperties.AUTH_BIOMETRIC_STRONG,
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                builder.setInvalidatedByBiometricEnrollment(true)
            }
            keyGenerator.init(builder.build())
            keyGenerator.generateKey()
            true
        } catch (e: Exception) {
            Log.w(TAG, "Optional Keystore key creation skipped: ${e.message}")
            false
        }
    }

    fun authenticate(
        context: Context,
        title: String,
        subtitle: String,
        description: String? = null,
        onResult: (BiometricPromptOutcome) -> Unit,
    ) {
        val activity = context.findFragmentActivity()
        if (activity == null) {
            onResult(BiometricPromptOutcome.Error("Unable to open biometric prompt from this context."))
            return
        }

        val capability = checkCapability(context)
        if (!capability.canPrompt) {
            onResult(BiometricPromptOutcome.Error(capability.detail))
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onResult(BiometricPromptOutcome.Authenticated)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                if (cancelled) {
                    onResult(BiometricPromptOutcome.Cancelled(errString.toString()))
                } else {
                    onResult(BiometricPromptOutcome.Error(errString.toString()))
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                Log.w(TAG, "Biometric recognition attempt did not match")
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val infoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setConfirmationRequired(true)

        if (!description.isNullOrBlank()) {
            infoBuilder.setDescription(description)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            infoBuilder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            )
        } else {
            infoBuilder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            infoBuilder.setNegativeButtonText("Cancel")
        }

        try {
            prompt.authenticate(infoBuilder.build())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to display BiometricPrompt", e)
            onResult(BiometricPromptOutcome.Error(e.localizedMessage ?: "Unable to start biometric prompt."))
        }
    }

    fun openBiometricEnrollmentSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK,
                )
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
        runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }
}

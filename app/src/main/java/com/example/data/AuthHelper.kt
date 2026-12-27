package com.example.data

import android.content.Context
import android.util.Log
import android.util.Patterns
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

@Volatile
var pendingRegistrationDisplayName: String? = null

/**
 * Silent auto sign-in on cold start using GetGoogleIdOption (one option per request).
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In using GetSignInWithGoogleOption (one option per request).
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit,
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type received from Google.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed. Please try again.")
        }
    }
}

/**
 * Real Firebase Auth Email & Password sign-in (requires Email/Password enabled in Firebase Console).
 */
fun signInWithEmailPassword(
    email: String,
    password: String,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
) {
    val trimmedEmail = email.trim()
    when {
        trimmedEmail.isBlank() -> {
            onAuthError("Please enter your email address.")
            return
        }
        !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() -> {
            onAuthError("Please enter a valid email address.")
            return
        }
        password.isEmpty() -> {
            onAuthError("Please enter your password.")
            return
        }
    }

    scope.launch {
        try {
            Firebase.auth.signInWithEmailAndPassword(trimmedEmail, password).await()
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            Log.w(AUTH_TAG, "Email sign-in error code: ${e.errorCode}")
            onAuthError(mapFirebaseAuthError(e))
        } catch (_: FirebaseNetworkException) {
            onAuthError("Network error. Check your internet connection and try again.")
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Email sign-in failed", e)
            onAuthError("Could not sign in. Please check your details and try again.")
        }
    }
}

/**
 * Real Firebase Auth Email & Password registration with immediate display name update.
 */
fun registerWithEmailPassword(
    displayName: String,
    email: String,
    password: String,
    confirmPassword: String,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
) {
    val trimmedName = displayName.trim().take(80)
    val trimmedEmail = email.trim()
    when {
        trimmedName.length < 2 -> {
            onAuthError("Please enter your name (at least 2 characters).")
            return
        }
        trimmedEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() -> {
            onAuthError("Please enter a valid email address.")
            return
        }
        password.length < 8 -> {
            onAuthError("Password must be at least 8 characters long.")
            return
        }
        password != confirmPassword -> {
            onAuthError("Passwords do not match.")
            return
        }
    }

    scope.launch {
        pendingRegistrationDisplayName = trimmedName
        try {
            val result = Firebase.auth.createUserWithEmailAndPassword(trimmedEmail, password).await()
            val user = result.user
            if (user != null) {
                try {
                    val profileUpdate = UserProfileChangeRequest.Builder()
                        .setDisplayName(trimmedName)
                        .build()
                    user.updateProfile(profileUpdate).await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(AUTH_TAG, "Failed to update display name on registration: ${e.message}")
                }
                try {
                    user.sendEmailVerification().await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(AUTH_TAG, "Initial verification email failed: ${e.message}")
                }
            }
            onAuthSuccess()
        } catch (e: CancellationException) {
            pendingRegistrationDisplayName = null
            throw e
        } catch (e: FirebaseAuthException) {
            pendingRegistrationDisplayName = null
            Log.w(AUTH_TAG, "Email registration error code: ${e.errorCode}")
            onAuthError(mapFirebaseAuthError(e))
        } catch (_: FirebaseNetworkException) {
            pendingRegistrationDisplayName = null
            onAuthError("Network error. Check your internet connection and try again.")
        } catch (e: Exception) {
            pendingRegistrationDisplayName = null
            Log.e(AUTH_TAG, "Email registration failed", e)
            onAuthError("Could not create your account. Please try again.")
        }
    }
}

/**
 * Sends a real Firebase password reset email. Uses neutral messaging to avoid account enumeration.
 */
fun sendPasswordReset(
    email: String,
    scope: CoroutineScope,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val trimmedEmail = email.trim()
    if (trimmedEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
        onError("Enter your email address above first to receive a reset link.")
        return
    }

    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(trimmedEmail).await()
            onSuccess("If an account exists for $trimmedEmail, a password reset link has been sent.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            when (e.errorCode) {
                "ERROR_INVALID_EMAIL" -> onError("Please enter a valid email address.")
                "ERROR_OPERATION_NOT_ALLOWED" -> onError("Email/Password sign-in is disabled in Firebase Console.")
                "ERROR_TOO_MANY_REQUESTS" -> onError("Too many requests. Please wait a moment and try again.")
                "ERROR_USER_NOT_FOUND" -> onSuccess("If an account exists for $trimmedEmail, a password reset link has been sent.")
                else -> onError("Could not send reset email. Please try again.")
            }
        } catch (_: FirebaseNetworkException) {
            onError("Network error. Check your internet connection and try again.")
        } catch (_: Exception) {
            onError("Could not send reset email. Please try again.")
        }
    }
}

/**
 * Sends a real Firebase Auth verification email to the currently signed-in user.
 */
fun sendVerificationEmail(
    scope: CoroutineScope,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val user = Firebase.auth.currentUser
    if (user == null) {
        onError("No active account found. Please sign in again.")
        return
    }
    if (user.isEmailVerified) {
        onSuccess("Your email is already verified.")
        return
    }

    scope.launch {
        try {
            user.sendEmailVerification().await()
            val destination = user.email?.takeIf { it.isNotBlank() } ?: "your email"
            onSuccess("Verification link sent to $destination. Check your inbox and spam folder.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            when (e.errorCode) {
                "ERROR_TOO_MANY_REQUESTS" -> onError("Too many emails sent. Please wait a minute before trying again.")
                "ERROR_NETWORK_REQUEST_FAILED" -> onError("Network error. Check your internet connection and try again.")
                else -> onError(e.localizedMessage ?: "Could not send verification email. Please try again.")
            }
        } catch (_: FirebaseNetworkException) {
            onError("Network error. Check your internet connection and try again.")
        } catch (_: Exception) {
            onError("Could not send verification email. Please try again.")
        }
    }
}

/**
 * Reloads the current FirebaseUser from the server and checks its real isEmailVerified status.
 */
fun checkEmailVerified(
    scope: CoroutineScope,
    onVerified: () -> Unit,
    onNotYetVerified: () -> Unit,
    onError: (String) -> Unit,
) {
    val user = Firebase.auth.currentUser
    if (user == null) {
        onError("No active account found. Please sign in again.")
        return
    }

    scope.launch {
        try {
            user.reload().await()
            val refreshed = Firebase.auth.currentUser
            if (refreshed?.isEmailVerified == true) {
                onVerified()
            } else {
                onNotYetVerified()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            when (e.errorCode) {
                "ERROR_USER_TOKEN_EXPIRED",
                "ERROR_USER_DISABLED",
                "ERROR_USER_NOT_FOUND",
                -> onError("Your session expired. Please sign in again.")
                else -> onError("Could not verify status right now. Please try again.")
            }
        } catch (_: FirebaseNetworkException) {
            onError("Network error. Check your internet connection and try again.")
        } catch (_: Exception) {
            onError("Could not check verification status. Please try again.")
        }
    }
}

private fun mapFirebaseAuthError(error: FirebaseAuthException): String = when (error.errorCode) {
    "ERROR_INVALID_EMAIL" -> "Please enter a valid email address."
    "ERROR_WRONG_PASSWORD",
    "ERROR_USER_NOT_FOUND",
    "ERROR_INVALID_CREDENTIAL",
    -> "Incorrect email or password."
    "ERROR_EMAIL_ALREADY_IN_USE" -> "An account with this email already exists. Try signing in instead."
    "ERROR_WEAK_PASSWORD" -> "Please choose a stronger password (at least 8 characters)."
    "ERROR_USER_DISABLED" -> "This account has been disabled."
    "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please wait a moment and try again."
    "ERROR_OPERATION_NOT_ALLOWED" -> "Email/Password sign-in is not enabled in Firebase Console."
    "ERROR_NETWORK_REQUEST_FAILED" -> "Network error. Check your internet connection and try again."
    else -> error.localizedMessage ?: "Authentication failed. Please try again."
}

/**
 * Safely clears Credential Manager state and signs out from Firebase Auth inside NonCancellable.
 */
fun signOutSafely(
    credentialManager: CredentialManager,
    devicePreferences: DevicePreferences,
    scope: CoroutineScope,
    onComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            }
            try {
                devicePreferences.clearSessionId()
            } catch (_: Exception) {
            }
            pendingRegistrationDisplayName = null
            Firebase.auth.signOut()
            onComplete()
        }
    }
}

package com.example.data

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * Mints a short-lived Firebase custom token for sibling Goat apps signed with
 * the exact same signing certificate as Goat Account.
 *
 * Security invariants:
 * - Only callers verified via Binder [android.content.ContentProvider.getCallingPackage]
 * - Caller must NOT be revoked in Connected Apps
 * - Caller must pass [BackupAccess.isGoatApp] (matching signing certificate)
 * - Never returns passwords or long-lived refresh tokens
 */
object SsoTokenAccess {
    const val METHOD_ISSUE_TOKEN = "sso_custom_token"

    const val STATE_READY = "ready"
    const val STATE_SIGNED_OUT = "signed_out"
    const val STATE_REVOKED = "revoked"
    const val STATE_UNAUTHORIZED_SIGNATURE = "unauthorized_signature"
    const val STATE_ERROR = "error"

    private const val TAG = "GoatSso"
    private const val SSO_WORKER_URL = "https://goat-account-sso.liilsev.workers.dev"
    private const val TIMEOUT_MS = 15_000

    fun handle(context: Context, caller: String): Bundle {
        val result = Bundle()
        val user = Firebase.auth.currentUser
        SystemAccount.update(context, user)

        if (user == null) {
            result.putString("state", STATE_SIGNED_OUT)
            result.putBoolean("ok", false)
            return result
        }

        if (!BackupAccess.isGoatApp(context, caller)) {
            Log.w(TAG, "Blocked SSO token request from non-matching signature: $caller")
            result.putString("state", STATE_UNAUTHORIZED_SIGNATURE)
            result.putBoolean("ok", false)
            result.putString("error", "App signature does not match Goat Account.")
            return result
        }

        if (BackupAccess.isRevoked(context, caller)) {
            result.putString("state", STATE_REVOKED)
            result.putBoolean("ok", false)
            return result
        }

        val projectId = runCatching { FirebaseApp.getInstance().options.projectId }.getOrNull()
        if (projectId.isNullOrBlank()) {
            result.putString("state", STATE_ERROR)
            result.putBoolean("ok", false)
            result.putString("error", "Firebase project ID is missing in Goat Account.")
            return result
        }

        return try {
            var idToken = Tasks.await(user.getIdToken(false), 15L, TimeUnit.SECONDS).token
                ?: error("Could not read current Goat Account session.")
            var response = callMintFunction(projectId, idToken, caller)
            if (response.httpCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                idToken = Tasks.await(user.getIdToken(true), 15L, TimeUnit.SECONDS).token
                    ?: error("Could not refresh Goat Account session.")
                response = callMintFunction(projectId, idToken, caller)
            }

            if (response.httpCode !in 200..299 || response.customToken.isNullOrBlank()) {
                result.putString("state", STATE_ERROR)
                result.putBoolean("ok", false)
                result.putInt("http_code", response.httpCode)
                result.putString("error", response.errorMessage ?: "Could not obtain sign-in token.")
                return result
            }

            val prefs = context.getSharedPreferences(
                DevicePreferences.PROVIDER_CACHE_PREFS,
                Context.MODE_PRIVATE,
            )
            result.putString("state", STATE_READY)
            result.putBoolean("ok", true)
            // Share the short-lived Firebase ID token directly with trusted sibling apps.
            // This is suitable for authenticated Firebase REST requests; it is NOT a
            // Firebase custom token and must not be passed to signInWithCustomToken().
            result.putString("id_token", idToken)
            result.putString("custom_token", response.customToken)
            result.putString("uid", user.uid)
            result.putString("email", user.email.orEmpty())
            result.putString(
                "display_name",
                prefs.getString(DevicePreferences.CACHE_DISPLAY_NAME, "").orEmpty()
                    .ifBlank { user.displayName.orEmpty() },
            )
            result.putString(
                "goat_handle",
                prefs.getString(DevicePreferences.CACHE_HANDLE, "").orEmpty(),
            )
            result.putLong(
                "user_number",
                prefs.getLong(DevicePreferences.CACHE_USER_NUMBER, 0L),
            )
            result
        } catch (e: Exception) {
            Log.w(TAG, "Failed issuing SSO token for $caller: ${e.message}")
            result.putString("state", STATE_ERROR)
            result.putBoolean("ok", false)
            result.putString("error", e.message ?: e.javaClass.simpleName)
            result
        }
    }

    private data class FunctionResponse(
        val httpCode: Int,
        val customToken: String? = null,
        val errorMessage: String? = null,
    )

    private fun callMintFunction(
        projectId: String,
        idToken: String,
        callerPackage: String,
    ): FunctionResponse {
        val url = URL(SSO_WORKER_URL)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Authorization", "Bearer $idToken")
        }
        return try {
            val payload = JSONObject().put("packageName", callerPackage).toString()
            conn.outputStream.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText() }.orEmpty()

            if (code in 200..299) {
                val root = runCatching { JSONObject(body) }.getOrNull()
                val token = root?.optString("customToken")?.takeIf { it.isNotBlank() }
                if (token != null) {
                    FunctionResponse(httpCode = code, customToken = token)
                } else {
                    FunctionResponse(httpCode = code, errorMessage = "Invalid SSO response from server.")
                }
            } else {
                val msg = runCatching { JSONObject(body).optString("error") }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "SSO service returned HTTP $code"
                FunctionResponse(httpCode = code, errorMessage = msg)
            }
        } finally {
            conn.disconnect()
        }
    }
}

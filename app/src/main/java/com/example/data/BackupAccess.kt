package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import com.example.R
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Lets another app keep one backup blob in the signed-in user's account.
 *
 * The app never receives a token: it hands bytes to this process, which writes
 * them under users/{uid}/backups. Access needs the user's approval, which is
 * pinned to the app's signing certificate and to the account that approved it.
 */
object BackupAccess {
    const val METHOD_STATUS = "backup_status"
    const val METHOD_SAVE = "backup_save"
    const val METHOD_LOAD = "backup_load"

    const val STATE_SIGNED_OUT = "signed_out"
    const val STATE_NEEDS_APPROVAL = "needs_approval"
    const val STATE_REVOKED = "revoked"
    const val STATE_READY = "ready"

    /** Binder transactions share about 1 MB, and so does a Firestore document. */
    private const val MAX_BYTES = 700_000
    private const val GRANTS = "goat_backup_grants"
    private const val TIMEOUT_SECONDS = 30L

    fun approve(context: Context, packageName: String): Boolean {
        val uid = Firebase.auth.currentUser?.uid ?: return false
        val certificate = certificateOf(context, packageName) ?: return false
        context.getSharedPreferences(GRANTS, Context.MODE_PRIVATE).edit()
            .putString(packageName, "$uid|$certificate")
            .commit()
        return true
    }

    fun handle(context: Context, caller: String, method: String, extras: Bundle?): Bundle {
        val result = Bundle()
        val user = Firebase.auth.currentUser
        val state = when {
            user == null -> STATE_SIGNED_OUT
            isRevoked(context, caller) -> STATE_REVOKED
            !isApproved(context, caller, user.uid) -> STATE_NEEDS_APPROVAL
            else -> STATE_READY
        }
        result.putString("state", state)
        if (user == null || state != STATE_READY) return result
        result.putString("account", packageHash(user.uid))
        result.putString("email", user.email.orEmpty())

        val document = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
            .collection("users").document(user.uid)
            .collection("backups").document(packageHash(caller))

        runCatching {
            when (method) {
                METHOD_SAVE -> {
                    val data = requireNotNull(extras?.getByteArray("data")) { "Nothing to save." }
                    require(data.size <= MAX_BYTES) { "Backup is too large." }
                    Tasks.await(
                        document.set(
                            mapOf(
                                "userId" to user.uid,
                                "packageName" to caller,
                                "data" to Blob.fromBytes(data),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        ),
                        TIMEOUT_SECONDS,
                        TimeUnit.SECONDS,
                    )
                }
                METHOD_LOAD -> {
                    // Server only, so "no backup" is never guessed from an empty offline cache.
                    val snapshot = Tasks.await(document.get(Source.SERVER), TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    snapshot.getBlob("data")?.let { result.putByteArray("data", it.toBytes()) }
                }
            }
            result.putBoolean("ok", true)
        }.onFailure {
            result.putBoolean("ok", false)
            result.putString("error", it.message ?: it.javaClass.simpleName)
        }
        return result
    }

    private fun isRevoked(context: Context, packageName: String): Boolean =
        DevicePreferences.recordDetectedAppAccess(context, packageName, labelOf(context, packageName))?.revoked == true

    private fun isApproved(context: Context, packageName: String, uid: String): Boolean {
        val certificate = certificateOf(context, packageName) ?: return false
        return context.getSharedPreferences(GRANTS, Context.MODE_PRIVATE)
            .getString(packageName, null) == "$uid|$certificate"
    }

    fun labelOf(context: Context, packageName: String): String = runCatching {
        val manager = context.packageManager
        manager.getApplicationLabel(manager.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

    @Suppress("DEPRECATION")
    private fun certificateOf(context: Context, packageName: String): String? = runCatching {
        val manager = context.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo?.apkContentsSigners
        } else {
            manager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES).signatures
        }
        signatures?.firstOrNull()?.toByteArray()?.let { bytes ->
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        }
    }.getOrNull()
}

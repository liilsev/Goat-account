package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import com.example.R
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Lets another app keep one backup blob in the signed-in user's account.
 *
 * The app never receives a token: it hands bytes to this process, which writes
 * them under users/{uid}/backups. Apps signed with this app's own key are the
 * user's Goat apps and link by themselves. Any other app needs the user's
 * approval, pinned to its signing certificate and the account that approved it.
 */
object BackupAccess {
    const val METHOD_STATUS = "backup_status"
    const val METHOD_SAVE = "backup_save"
    const val METHOD_LOAD = "backup_load"
    const val METHOD_PROFILE = "backup_profile"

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
        SystemAccount.update(context, user)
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
                METHOD_PROFILE -> addProfile(context, user, result)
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

    /** What an approved app may show on its account page. */
    private fun addProfile(context: Context, user: FirebaseUser, result: Bundle) {
        val database = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        val profile = Tasks.await(
            database.collection("users").document(user.uid).get(),
            TIMEOUT_SECONDS,
            TimeUnit.SECONDS,
        ).toObject(UserProfile::class.java)

        result.putString("display_name", profile?.displayName?.ifBlank { null } ?: user.displayName.orEmpty())
        result.putString("goat_handle", profile?.goatHandle.orEmpty())
        result.putLong("user_number", profile?.effectiveUserNumber ?: 0L)
        result.putString("bio", profile?.bio.orEmpty())
        result.putString("phone", profile?.phoneNumber ?: user.phoneNumber.orEmpty())
        result.putLong("created_at", profile?.createdAt?.toDate()?.time ?: user.metadata?.creationTimestamp ?: 0L)
        avatarOf(context, user, profile?.photoUrl ?: user.photoUrl?.toString())
            ?.let { result.putByteArray("avatar", it) }
    }

    /** The profile picture as a small JPEG, so the other app needs no access to our files. */
    private fun avatarOf(context: Context, user: FirebaseUser, photoUrl: String?): ByteArray? = runCatching {
        val custom = context
            .getSharedPreferences(DevicePreferences.PROVIDER_CACHE_PREFS, Context.MODE_PRIVATE)
            .getString(DevicePreferences.CUSTOM_AVATAR_PREFIX + user.uid, null)
        val builtIn = GoatAvatar.fromKey(photoUrl)
        val bitmap = when {
            custom != null && File(custom).exists() -> BitmapFactory.decodeFile(custom)
            builtIn != null -> BitmapFactory.decodeResource(context.resources, builtIn.drawableRes)
            photoUrl?.startsWith("https://") == true -> {
                val connection = URL(photoUrl).openConnection().apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                }
                connection.getInputStream().use(BitmapFactory::decodeStream)
            }
            else -> null
        } ?: return@runCatching null
        val side = minOf(bitmap.width, bitmap.height)
        val square = Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
        ByteArrayOutputStream().also {
            Bitmap.createScaledBitmap(square, 256, 256, true).compress(Bitmap.CompressFormat.JPEG, 88, it)
        }.toByteArray()
    }.getOrNull()

    internal fun isRevoked(context: Context, packageName: String): Boolean =
        DevicePreferences.recordDetectedAppAccess(context, packageName, labelOf(context, packageName))?.revoked == true

    /** The signature is checked, not the name: anyone can copy a package name. */
    internal fun isGoatApp(context: Context, packageName: String): Boolean =
        context.packageManager.checkSignatures(context.packageName, packageName) == PackageManager.SIGNATURE_MATCH

    private fun isApproved(context: Context, packageName: String, uid: String): Boolean {
        if (isGoatApp(context, packageName)) return true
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

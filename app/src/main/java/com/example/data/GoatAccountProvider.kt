package com.example.data

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

/**
 * Read-only ContentProvider that automatically detects which external app is querying
 * the active Goat Account (via callingPackage / Binder calling UID), records it under
 * Connected Apps, enforces per-app revocation, and shares the numeric account ID.
 *
 * Query URI: content://<applicationId>.provider/account
 */
class GoatAccountProvider : ContentProvider() {

    private companion object {
        val BACKUP_METHODS = setOf(
            BackupAccess.METHOD_STATUS,
            BackupAccess.METHOD_SAVE,
            BackupAccess.METHOD_LOAD,
            BackupAccess.METHOD_PROFILE,
        )
    }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        val columns = arrayOf(
            "active",
            "user_number",
            "display_name",
            "goat_handle",
            "email",
            "storage_key",
            "detected_app_package",
        )
        val cursor = MatrixCursor(columns)
        val ctx = context ?: return cursor

        // Automatically detect the calling app via Android IPC identity
        val callerPkg = resolveCallingPackage(ctx)
        if (!callerPkg.isNullOrBlank() && callerPkg != ctx.packageName) {
            val callerLabel = resolveAppLabel(ctx, callerPkg)
            val record = DevicePreferences.recordDetectedAppAccess(
                context = ctx,
                packageName = callerPkg,
                appName = callerLabel,
            )
            // Enforce immediate OS-level revocation if the user revoked this app
            if (record?.revoked == true) {
                return cursor
            }
        }

        val prefs = ctx.getSharedPreferences(
            DevicePreferences.PROVIDER_CACHE_PREFS,
            Context.MODE_PRIVATE,
        )
        val signedIn = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)
        val cachedActive = prefs.getBoolean(DevicePreferences.CACHE_ACTIVE, false)
        if (!signedIn && !cachedActive) {
            return cursor
        }
        val userNumber = prefs.getLong(DevicePreferences.CACHE_USER_NUMBER, 0L)
        if (userNumber <= 0L) return cursor

        cursor.addRow(
            arrayOf<Any?>(
                1,
                userNumber,
                prefs.getString(DevicePreferences.CACHE_DISPLAY_NAME, "").orEmpty(),
                prefs.getString(DevicePreferences.CACHE_HANDLE, "").orEmpty(),
                prefs.getString(DevicePreferences.CACHE_EMAIL, "").orEmpty(),
                prefs.getString(DevicePreferences.CACHE_STORAGE_KEY, "goat_account_$userNumber").orEmpty(),
                callerPkg.orEmpty(),
            ),
        )
        return cursor
    }

    private fun resolveCallingPackage(ctx: Context): String? {
        val reported = runCatching { callingPackage }.getOrNull()
        if (!reported.isNullOrBlank()) return reported
        val callingUid = Binder.getCallingUid()
        if (callingUid == android.os.Process.myUid()) return ctx.packageName
        return runCatching {
            ctx.packageManager.getPackagesForUid(callingUid)?.firstOrNull()
        }.getOrNull()
    }

    private fun resolveAppLabel(ctx: Context, packageName: String): String {
        return runCatching {
            val info = ctx.packageManager.getApplicationInfo(packageName, 0)
            ctx.packageManager.getApplicationLabel(info).toString().trim()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: packageName
    }

    /** Backup and signature-verified SSO requests. Each checks authorization itself. */
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        // getCallingPackage is checked by the system against the caller's UID.
        val caller = callingPackage ?: return null
        return when (method) {
            SsoTokenAccess.METHOD_ISSUE_TOKEN -> SsoTokenAccess.handle(ctx, caller)
            in BACKUP_METHODS -> BackupAccess.handle(ctx, caller, method, extras)
            else -> null
        }
    }

    override fun getType(uri: Uri): String = "vnd.android.cursor.item/vnd.goataccount.account"

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}

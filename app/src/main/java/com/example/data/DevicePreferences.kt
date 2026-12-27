package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.goatDataStore: DataStore<Preferences> by preferencesDataStore(name = "goat_account_prefs")

class DevicePreferences(private val context: Context) {

    private val accountCachePrefs = context.applicationContext.getSharedPreferences(
        PROVIDER_CACHE_PREFS,
        Context.MODE_PRIVATE,
    )

    private object Keys {
        val DEVICE_ID = stringPreferencesKey("device_id")
        val CURRENT_SESSION_ID = stringPreferencesKey("current_session_id")
        val BIOMETRIC_LOCK_FAST = booleanPreferencesKey("biometric_lock_fast")
    }

    val biometricLockFlow: Flow<Boolean> = context.goatDataStore.data.map { prefs ->
        prefs[Keys.BIOMETRIC_LOCK_FAST] ?: false
    }

    val detectedAppsFlow: Flow<List<DetectedConnectedApp>> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == CACHE_DETECTED_APPS) {
                trySend(readDetectedApps(accountCachePrefs))
            }
        }
        trySend(readDetectedApps(accountCachePrefs))
        accountCachePrefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose {
            accountCachePrefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    fun customAvatarPathFlow(userId: String): Flow<String?> = callbackFlow {
        val prefKey = "$CUSTOM_AVATAR_PREFIX$userId"
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == prefKey) {
                trySend(accountCachePrefs.getString(prefKey, null))
            }
        }
        trySend(accountCachePrefs.getString(prefKey, null))
        accountCachePrefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose {
            accountCachePrefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    fun setCustomAvatarPath(userId: String, path: String?) {
        val prefKey = "$CUSTOM_AVATAR_PREFIX$userId"
        accountCachePrefs.edit().apply {
            if (path.isNullOrBlank()) remove(prefKey) else putString(prefKey, path)
        }.apply()
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = context.goatDataStore.data.first()[Keys.DEVICE_ID]
        if (!current.isNullOrBlank()) return current
        val sanitized = "dev_" + UUID.randomUUID().toString().replace("-", "").take(16)
        context.goatDataStore.edit { prefs ->
            prefs[Keys.DEVICE_ID] = sanitized
        }
        return sanitized
    }

    suspend fun setCurrentSessionId(sessionId: String) {
        context.goatDataStore.edit { prefs ->
            prefs[Keys.CURRENT_SESSION_ID] = sessionId
        }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.goatDataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_LOCK_FAST] = enabled
        }
    }

    fun cacheActiveAccountForProvider(
        userNumber: Long,
        displayName: String,
        goatHandle: String,
        email: String?,
    ) {
        accountCachePrefs.edit()
            .putBoolean(CACHE_ACTIVE, true)
            .putLong(CACHE_USER_NUMBER, userNumber)
            .putString(CACHE_DISPLAY_NAME, displayName)
            .putString(CACHE_HANDLE, goatHandle)
            .putString(CACHE_EMAIL, email.orEmpty())
            .putString(CACHE_STORAGE_KEY, "goat_account_$userNumber")
            .apply()
    }

    fun setDetectedAppRevoked(packageName: String, revoked: Boolean) {
        val cleanPkg = packageName.trim()
        if (cleanPkg.isBlank()) return
        synchronized(DETECTION_LOCK) {
            val current = readDetectedApps(accountCachePrefs).toMutableList()
            val idx = current.indexOfFirst { it.packageName == cleanPkg }
            if (idx >= 0) {
                current[idx] = current[idx].copy(revoked = revoked)
            } else if (revoked) {
                val now = System.currentTimeMillis()
                current.add(
                    DetectedConnectedApp(
                        packageName = cleanPkg,
                        appName = cleanPkg.substringAfterLast('.').replaceFirstChar { it.uppercase() },
                        firstDetectedAtMs = now,
                        lastAccessedAtMs = now,
                        accessCount = 0,
                        revoked = true,
                    ),
                )
            }
            writeDetectedApps(accountCachePrefs, current, commit = false)
        }
    }

    fun removeDetectedApp(packageName: String) {
        val cleanPkg = packageName.trim()
        if (cleanPkg.isBlank()) return
        synchronized(DETECTION_LOCK) {
            val filtered = readDetectedApps(accountCachePrefs).filterNot { it.packageName == cleanPkg }
            writeDetectedApps(accountCachePrefs, filtered, commit = false)
        }
    }

    fun clearActiveAccountCache() {
        accountCachePrefs.edit()
            .remove(CACHE_ACTIVE)
            .remove(CACHE_USER_NUMBER)
            .remove(CACHE_DISPLAY_NAME)
            .remove(CACHE_HANDLE)
            .remove(CACHE_EMAIL)
            .remove(CACHE_STORAGE_KEY)
            .apply()
    }

    suspend fun clearSessionId() {
        clearActiveAccountCache()
        context.goatDataStore.edit { prefs ->
            prefs.remove(Keys.CURRENT_SESSION_ID)
        }
    }

    companion object {
        const val PROVIDER_CACHE_PREFS = "goat_account_provider_cache"
        const val CACHE_ACTIVE = "active"
        const val CACHE_USER_NUMBER = "user_number"
        const val CACHE_DISPLAY_NAME = "display_name"
        const val CACHE_HANDLE = "goat_handle"
        const val CACHE_EMAIL = "email"
        const val CACHE_STORAGE_KEY = "storage_key"
        const val CACHE_DETECTED_APPS = "detected_connected_apps"
        const val CUSTOM_AVATAR_PREFIX = "custom_avatar_path_"

        private val DETECTION_LOCK = Any()

        /**
         * Atomically records an external app accessing GoatAccountProvider and returns
         * the updated record (including whether the user has revoked this app).
         */
        fun recordDetectedAppAccess(
            context: Context,
            packageName: String,
            appName: String,
        ): DetectedConnectedApp? {
            val cleanPkg = packageName.trim().take(128)
            if (cleanPkg.isBlank() || cleanPkg == context.packageName) return null
            val cleanLabel = appName.trim().ifBlank { cleanPkg }.take(80)
            val prefs = context.applicationContext.getSharedPreferences(
                PROVIDER_CACHE_PREFS,
                Context.MODE_PRIVATE,
            )
            synchronized(DETECTION_LOCK) {
                val now = System.currentTimeMillis()
                val list = readDetectedApps(prefs).toMutableList()
                val existingIdx = list.indexOfFirst { it.packageName == cleanPkg }
                val updated = if (existingIdx >= 0) {
                    val prev = list[existingIdx]
                    prev.copy(
                        appName = cleanLabel,
                        lastAccessedAtMs = now,
                        accessCount = prev.accessCount + 1,
                    ).also { list[existingIdx] = it }
                } else {
                    DetectedConnectedApp(
                        packageName = cleanPkg,
                        appName = cleanLabel,
                        firstDetectedAtMs = now,
                        lastAccessedAtMs = now,
                        accessCount = 1,
                        revoked = false,
                    ).also { list.add(0, it) }
                }
                writeDetectedApps(prefs, list, commit = true)
                return updated
            }
        }

        private fun readDetectedApps(prefs: SharedPreferences): List<DetectedConnectedApp> {
            val raw = prefs.getString(CACHE_DETECTED_APPS, null) ?: return emptyList()
            return runCatching {
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val pkg = obj.optString("packageName").trim()
                        if (pkg.isBlank()) continue
                        add(
                            DetectedConnectedApp(
                                packageName = pkg,
                                appName = obj.optString("appName", pkg).ifBlank { pkg },
                                firstDetectedAtMs = obj.optLong("firstDetectedAtMs", 0L),
                                lastAccessedAtMs = obj.optLong("lastAccessedAtMs", 0L),
                                accessCount = obj.optInt("accessCount", 1),
                                revoked = obj.optBoolean("revoked", false),
                            ),
                        )
                    }
                }.sortedByDescending { it.lastAccessedAtMs }
            }.getOrDefault(emptyList())
        }

        private fun writeDetectedApps(
            prefs: SharedPreferences,
            apps: List<DetectedConnectedApp>,
            commit: Boolean,
        ) {
            val array = JSONArray()
            apps.take(100).forEach { app ->
                array.put(
                    JSONObject().apply {
                        put("packageName", app.packageName)
                        put("appName", app.appName)
                        put("firstDetectedAtMs", app.firstDetectedAtMs)
                        put("lastAccessedAtMs", app.lastAccessedAtMs)
                        put("accessCount", app.accessCount)
                        put("revoked", app.revoked)
                    },
                )
            }
            val editor = prefs.edit().putString(CACHE_DETECTED_APPS, array.toString())
            if (commit) editor.commit() else editor.apply()
        }

        fun localDeviceName(): String {
            val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            val model = Build.MODEL?.trim().orEmpty()
            val combined = when {
                model.isBlank() -> "Android Device"
                manufacturer.isBlank() || model.startsWith(manufacturer, ignoreCase = true) -> model
                else -> "$manufacturer $model"
            }
            return combined.take(80)
        }

        fun localPlatformLabel(): String {
            val release = Build.VERSION.RELEASE?.trim().orEmpty().ifBlank { "14" }
            return "Android $release".take(60)
        }
    }
}

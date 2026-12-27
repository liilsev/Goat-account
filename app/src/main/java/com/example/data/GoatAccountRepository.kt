package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class GoatAccountRepository(
    private val db: FirebaseFirestore,
    private val devicePreferences: DevicePreferences,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(expectedUid: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in before accessing Goat Account.")
        check(uid == expectedUid) { "Signed-in account changed; refusing cross-user access." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun sessionsCol(uid: String) = userDoc(uid).collection("sessions")

    private fun eventsCol(uid: String) = userDoc(uid).collection("securityEvents")

    fun observeDetectedApps(): Flow<List<DetectedConnectedApp>> = devicePreferences.detectedAppsFlow

    fun observeCustomAvatarPath(userId: String): Flow<String?> = devicePreferences.customAvatarPathFlow(userId)

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    val profile = snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                    if (profile != null) {
                        devicePreferences.cacheActiveAccountForProvider(
                            userNumber = profile.effectiveUserNumber,
                            displayName = profile.displayName,
                            goatHandle = profile.goatHandle,
                            email = profile.email,
                        )
                    }
                    profile
                }
                .catch { error ->
                    val fsError = error.unwrapFirestoreError() as? FirebaseFirestoreException
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    fun observeSessions(userId: String): Flow<List<DeviceSession>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/sessions"
        emitAll(
            sessionsCol(uid)
                .orderBy("lastActiveAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DeviceSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val fsError = error.unwrapFirestoreError() as? FirebaseFirestoreException
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeSecurityEvents(userId: String): Flow<List<SecurityEvent>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/securityEvents"
        emitAll(
            eventsCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SecurityEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val fsError = error.unwrapFirestoreError() as? FirebaseFirestoreException
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    /**
     * Synchronizes any external apps automatically detected by GoatAccountProvider
     * into the user's Firestore connected-apps list without overriding revoked records.
     */
    suspend fun syncDetectedApps(userId: String, apps: List<DetectedConnectedApp>): Result<Unit> {
        if (apps.isEmpty()) return Result.success(Unit)
        var activePath = "users/$userId/sessions"
        return try {
            val uid = requireUserId(userId)
            for (app in apps.take(25)) {
                if (app.revoked) continue
                val hash = packageHash(app.packageName)
                val docId = "app_$hash"
                activePath = "users/$uid/sessions/$docId"
                val ref = sessionsCol(uid).document(docId)
                val snap = ref.get().await()
                val label = app.appName.trim().ifBlank { app.packageName }.take(80)
                val pkg = app.packageName.trim().take(128)
                if (!snap.exists()) {
                    ref.set(
                        mapOf(
                            "userId" to uid,
                            "appType" to EcosystemApp.CONNECTED_APP.name,
                            "deviceName" to label,
                            "appLabel" to label,
                            "packageName" to pkg,
                            "deviceId" to "pkg_$hash",
                            "platform" to "Android App",
                            "authMethod" to AuthMethod.AUTO_DETECTED.name,
                            "locationLabel" to "Detected automatically",
                            "status" to SessionStatus.ACTIVE.name,
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                    logSecurityEventInternal(
                        uid = uid,
                        type = SecurityEventType.SESSION_AUTHORIZED,
                        app = EcosystemApp.CONNECTED_APP,
                        summary = "Auto-detected $label using your account",
                    )
                } else {
                    val status = SessionStatus.fromRaw(snap.getString("status"))
                    if (status == SessionStatus.ACTIVE) {
                        ref.update(
                            mapOf(
                                "deviceName" to label,
                                "appLabel" to label,
                                "lastActiveAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        ).await()
                    } else {
                        // Cloud record was revoked; mirror enforcement locally in the provider
                        devicePreferences.setDetectedAppRevoked(app.packageName, true)
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, activePath)
            Result.failure(e)
        }
    }

    /**
     * Ensures the profile exists with a permanent 10-digit numeric userNumber,
     * caches the active account for automatic detection by connected apps,
     * and registers/refreshes this device's active session.
     */
    suspend fun ensureAccountInitialized(user: FirebaseUser): Result<String> {
        val uid = user.uid
        var activePath = "users/$uid"
        return try {
            requireUserId(uid)
            val profileRef = userDoc(uid)
            val profileSnap = profileRef.get().await()
            val userNumber = generateNumericUserId(uid)
            val fallbackName = user.displayName?.trim().orEmpty()
                .ifBlank { user.email?.substringBefore("@")?.trim().orEmpty() }
                .ifBlank { "Goat Member" }
                .take(80)
            val handleBase = fallbackName.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]"), "")
                .ifBlank { "member" }
                .take(28)
            val defaultHandle = "@$handleBase".take(40)

            if (!profileSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "userNumber" to userNumber,
                    "displayName" to fallbackName,
                    "email" to user.email?.trim()?.takeIf { it.length in 3..120 },
                    "goatHandle" to defaultHandle,
                    "biometricEnabled" to false,
                    "biometricScope" to BiometricScope.ALL_APPS.name,
                    "requireBiometricForPairing" to true,
                    "browserLinked" to true,
                    "tvLinked" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                profileRef.set(payload).await()
                devicePreferences.cacheActiveAccountForProvider(
                    userNumber = userNumber,
                    displayName = fallbackName,
                    goatHandle = defaultHandle,
                    email = user.email,
                )
            } else {
                val existingNum = profileSnap.getLong("userNumber")
                if (existingNum == null || existingNum !in 1_000_000_000L..9_999_999_999L) {
                    profileRef.update(
                        mapOf(
                            "userNumber" to userNumber,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
                val resolvedNum = existingNum?.takeIf { it in 1_000_000_000L..9_999_999_999L } ?: userNumber
                devicePreferences.cacheActiveAccountForProvider(
                    userNumber = resolvedNum,
                    displayName = profileSnap.getString("displayName") ?: fallbackName,
                    goatHandle = profileSnap.getString("goatHandle") ?: defaultHandle,
                    email = profileSnap.getString("email") ?: user.email,
                )
            }

            // Register or heartbeat this device's active Goat Account session
            val deviceId = devicePreferences.getOrCreateDeviceId()
            val sessionId = "acct_${deviceId.take(24)}"
            activePath = "users/$uid/sessions/$sessionId"
            val sessionRef = sessionsCol(uid).document(sessionId)
            val existingSession = sessionRef.get().await()
            val localDeviceName = DevicePreferences.localDeviceName()
            val localPlatform = DevicePreferences.localPlatformLabel()

            if (!existingSession.exists()) {
                sessionRef.set(
                    mapOf(
                        "userId" to uid,
                        "appType" to EcosystemApp.GOAT_ACCOUNT.name,
                        "deviceName" to localDeviceName,
                        "deviceId" to deviceId,
                        "platform" to localPlatform,
                        "authMethod" to AuthMethod.GOOGLE_SSO.name,
                        "locationLabel" to "This Device",
                        "status" to SessionStatus.ACTIVE.name,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
                logSecurityEventInternal(
                    uid = uid,
                    type = SecurityEventType.SIGN_IN,
                    app = EcosystemApp.GOAT_ACCOUNT,
                    summary = "Account active on $localDeviceName",
                )
            } else {
                val status = SessionStatus.fromRaw(existingSession.getString("status"))
                if (status == SessionStatus.ACTIVE) {
                    sessionRef.update(
                        mapOf(
                            "deviceName" to localDeviceName,
                            "platform" to localPlatform,
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                } else {
                    val freshId = "acct_${deviceId.take(12)}_${System.currentTimeMillis() % 1000000}"
                    activePath = "users/$uid/sessions/$freshId"
                    sessionsCol(uid).document(freshId).set(
                        mapOf(
                            "userId" to uid,
                            "appType" to EcosystemApp.GOAT_ACCOUNT.name,
                            "deviceName" to localDeviceName,
                            "deviceId" to deviceId,
                            "platform" to localPlatform,
                            "authMethod" to AuthMethod.GOOGLE_SSO.name,
                            "locationLabel" to "This Device",
                            "status" to SessionStatus.ACTIVE.name,
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                    devicePreferences.setCurrentSessionId(freshId)
                    logSecurityEventInternal(
                        uid = uid,
                        type = SecurityEventType.SIGN_IN,
                        app = EcosystemApp.GOAT_ACCOUNT,
                        summary = "Account re-activated on $localDeviceName",
                    )
                    return Result.success(freshId)
                }
            }
            devicePreferences.setCurrentSessionId(sessionId)
            Result.success(sessionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, activePath)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        userId: String,
        displayNameRaw: String,
        goatHandleRaw: String,
        bioRaw: String,
        phoneRaw: String,
        existingEmail: String?,
        userNumber: Long,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val cleanName = displayNameRaw.trim()
            require(cleanName.length in 1..80) { "Display name must be 1–80 characters." }

            val handleBody = goatHandleRaw.trim().removePrefix("@")
                .lowercase(Locale.US)
                .replace(Regex("[^a-z0-9._-]"), "")
                .take(39)
            require(handleBody.isNotBlank()) { "Handle must include at least one letter or number." }
            val cleanHandle = "@$handleBody"

            val cleanBio = bioRaw.trim().take(160)
            val cleanPhone = phoneRaw.trim().take(24)

            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "goatHandle" to cleanHandle,
                "bio" to cleanBio,
                "phoneNumber" to cleanPhone,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).update(updates).await()

            devicePreferences.cacheActiveAccountForProvider(
                userNumber = userNumber,
                displayName = cleanName,
                goatHandle = cleanHandle,
                email = existingEmail,
            )

            logSecurityEventInternal(
                uid = uid,
                type = SecurityEventType.PROFILE_UPDATED,
                app = EcosystemApp.GOAT_ACCOUNT,
                summary = "Updated profile info for $cleanName ($cleanHandle)",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBiometricSettings(
        userId: String,
        enabled: Boolean,
        scope: BiometricScope,
        requireForSensitiveActions: Boolean,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).update(
                mapOf(
                    "biometricEnabled" to enabled,
                    "biometricScope" to scope.name,
                    "requireBiometricForPairing" to requireForSensitiveActions,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            devicePreferences.setBiometricLockEnabled(enabled)
            logSecurityEventInternal(
                uid = uid,
                type = SecurityEventType.BIOMETRIC_TOGGLED,
                app = EcosystemApp.GOAT_ACCOUNT,
                summary = if (enabled) {
                    "Biometric lock enabled (${scope.displayName})"
                } else {
                    "Biometric lock turned off"
                },
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeSession(
        userId: String,
        session: DeviceSession,
        reason: String = "Revoked from Goat Account",
    ): Result<Unit> {
        val path = "users/$userId/sessions/${session.id}"
        return try {
            val uid = requireUserId(userId)
            require(session.id.isNotBlank()) { "Connection ID is required to revoke access." }
            require(session.active) { "Access has already been revoked." }

            if (!session.packageName.isNullOrBlank()) {
                devicePreferences.setDetectedAppRevoked(session.packageName, true)
            }

            val batch = db.batch()
            batch.update(
                sessionsCol(uid).document(session.id),
                mapOf(
                    "status" to SessionStatus.REVOKED.name,
                    "revokedReason" to reason.take(120),
                    "revokedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                eventsCol(uid).document(),
                mapOf(
                    "userId" to uid,
                    "eventType" to SecurityEventType.SESSION_REVOKED.name,
                    "appType" to session.parsedApp.name,
                    "summary" to "Revoked ${session.resolvedTitle}".take(160),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeAllOtherSessions(
        userId: String,
        sessions: List<DeviceSession>,
        currentSessionId: String?,
    ): Result<Int> {
        val path = "users/$userId/sessions"
        return try {
            val uid = requireUserId(userId)
            val targets = sessions.filter { it.active && it.id.isNotBlank() && it.id != currentSessionId }
            if (targets.isEmpty()) return Result.success(0)

            targets.forEach { session ->
                if (!session.packageName.isNullOrBlank()) {
                    devicePreferences.setDetectedAppRevoked(session.packageName, true)
                }
            }

            val batch = db.batch()
            targets.take(400).forEach { session ->
                batch.update(
                    sessionsCol(uid).document(session.id),
                    mapOf(
                        "status" to SessionStatus.REVOKED.name,
                        "revokedReason" to "Revoked (Revoke Others)",
                        "revokedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.set(
                eventsCol(uid).document(),
                mapOf(
                    "userId" to uid,
                    "eventType" to SecurityEventType.REVOKE_ALL_SESSIONS.name,
                    "appType" to EcosystemApp.GOAT_ACCOUNT.name,
                    "summary" to "Revoked access for ${targets.size} connected app(s)".take(160),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(targets.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRevokedSession(userId: String, session: DeviceSession): Result<Unit> {
        val path = "users/$userId/sessions/${session.id}"
        return try {
            val uid = requireUserId(userId)
            require(session.id.isNotBlank() && !session.active) {
                "Only revoked connections can be removed from history."
            }
            if (!session.packageName.isNullOrBlank()) {
                devicePreferences.removeDetectedApp(session.packageName)
            }
            sessionsCol(uid).document(session.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun selectGoatAvatar(userId: String, avatar: GoatAvatar): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).update(
                mapOf(
                    "photoUrl" to avatar.key,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            devicePreferences.setCustomAvatarPath(uid, null)
            logSecurityEventInternal(
                uid = uid,
                type = SecurityEventType.PROFILE_UPDATED,
                app = EcosystemApp.GOAT_ACCOUNT,
                summary = "Selected ${avatar.label} Goat avatar",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun setCustomAvatarLocalPath(userId: String, path: String) {
        devicePreferences.setCustomAvatarPath(userId, path)
    }

    suspend fun logBiometricUnlock(userId: String): Result<Unit> {
        val path = "users/$userId/securityEvents"
        return try {
            val uid = requireUserId(userId)
            logSecurityEventInternal(
                uid = uid,
                type = SecurityEventType.BIOMETRIC_UNLOCK,
                app = EcosystemApp.GOAT_ACCOUNT,
                summary = "Unlocked Goat Account on ${DevicePreferences.localDeviceName()} with biometrics",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun logSecurityEventInternal(
        uid: String,
        type: SecurityEventType,
        app: EcosystemApp,
        summary: String,
    ) {
        eventsCol(uid).document().set(
            mapOf(
                "userId" to uid,
                "eventType" to type.name,
                "appType" to app.name,
                "summary" to summary.take(160),
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }
}

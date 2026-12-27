package com.example.data.repository

import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import com.example.data.crypto.CryptoManager
import com.example.data.model.LocalAppPreferences
import com.example.data.model.PublicProfile
import com.example.data.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

private val Context.prefsDataStore by preferencesDataStore(name = "privateconnect_prefs")

class AccountRepository(
    private val db: FirebaseFirestore,
    private val cryptoManager: CryptoManager,
    private val appContext: Context
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        CryptoManager(context.applicationContext),
        context.applicationContext
    )

    private val auth = Firebase.auth
    private val random = SecureRandom()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    val localPreferences: Flow<LocalAppPreferences> = appContext.prefsDataStore.data.map { prefs ->
        LocalAppPreferences(
            appLockPinHash = prefs[KEY_PIN_HASH],
            hideLockScreenPreview = prefs[KEY_HIDE_PREVIEW] ?: true,
            callAlertsEnabled = prefs[KEY_CALL_ALERTS] ?: true,
            groupAlertsEnabled = prefs[KEY_GROUP_ALERTS] ?: true,
            securityAlertsEnabled = prefs[KEY_SECURITY_ALERTS] ?: true
        )
    }

    suspend fun setAppLockPin(pin: String?) {
        appContext.prefsDataStore.edit { prefs ->
            if (pin.isNullOrBlank()) prefs.remove(KEY_PIN_HASH)
            else prefs[KEY_PIN_HASH] = cryptoManager.hashPin(pin)
        }
    }

    fun verifyAppLockPin(enteredPin: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrBlank()) return true
        return cryptoManager.hashPin(enteredPin) == storedHash
    }

    suspend fun updateNotificationPrefs(
        hidePreview: Boolean? = null,
        callAlerts: Boolean? = null,
        groupAlerts: Boolean? = null,
        securityAlerts: Boolean? = null
    ) {
        appContext.prefsDataStore.edit { prefs ->
            hidePreview?.let { prefs[KEY_HIDE_PREVIEW] = it }
            callAlerts?.let { prefs[KEY_CALL_ALERTS] = it }
            groupAlerts?.let { prefs[KEY_GROUP_ALERTS] = it }
            securityAlerts?.let { prefs[KEY_SECURITY_ALERTS] = it }
        }
    }

    fun observeUserAccount(userId: String): Flow<UserAccount?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureAccountOnSignIn(firebaseUser: FirebaseUser): Result<UserAccount> {
        val path = "users/${firebaseUser.uid}"
        return try {
            val uid = firebaseUser.uid
            val keyInfo = cryptoManager.getIdentityKeyInfo(uid)
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val existing = snapshot.toObject(
                    UserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )!!
                if (existing.identityPublicKey != keyInfo.publicKeyBase64) {
                    docRef.update(
                        mapOf(
                            "identityPublicKey" to keyInfo.publicKeyBase64,
                            "keyFingerprint" to keyInfo.fingerprint,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    if (existing.onboardingCompleted && existing.username.isNotBlank()) {
                        db.collection("public_profiles").document(uid).update(
                            mapOf(
                                "identityPublicKey" to keyInfo.publicKeyBase64,
                                "keyFingerprint" to keyInfo.fingerprint,
                                "onlineStatus" to if (existing.onlineStatusVisibility == "nobody") "hidden" else "online",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                registerCurrentDevice(uid, keyInfo.publicKeyBase64, keyInfo.fingerprint)
                Result.success(existing)
            } else {
                val privateId = generateUniquePrivateId()
                val rawName = firebaseUser.displayName?.trim().orEmpty().ifBlank { "Private User" }.take(50)
                val email = firebaseUser.email?.trim().orEmpty().take(254)
                val payload = mapOf(
                    "userId" to uid,
                    "privateEmail" to email,
                    "privateId" to privateId,
                    "username" to "",
                    "displayName" to rawName,
                    "bio" to "Chat Freely. Stay Private.",
                    "avatarColorHex" to "#7957FF",
                    "onboardingCompleted" to false,
                    "emailVisibility" to "nobody",
                    "phoneVisibility" to "nobody",
                    "profilePhotoVisibility" to "contacts",
                    "aboutVisibility" to "contacts",
                    "lastSeenVisibility" to "contacts",
                    "onlineStatusVisibility" to "contacts",
                    "readReceiptsEnabled" to true,
                    "typingIndicatorsEnabled" to true,
                    "disappearingSeconds" to 0L,
                    "appLockEnabled" to false,
                    "biometricEnabled" to false,
                    "twoStepEnabled" to false,
                    "securityNotificationsEnabled" to true,
                    "identityPublicKey" to keyInfo.publicKeyBase64,
                    "keyFingerprint" to keyInfo.fingerprint,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                registerCurrentDevice(uid, keyInfo.publicKeyBase64, keyInfo.fingerprint)
                val created = docRef.get().await().toObject(
                    UserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserAccount(
                    userId = uid,
                    privateEmail = email,
                    privateId = privateId,
                    displayName = rawName,
                    identityPublicKey = keyInfo.publicKeyBase64,
                    keyFingerprint = keyInfo.fingerprint
                )
                Result.success(created)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun generateUniquePrivateId(): String {
        repeat(8) {
            val code = "PC-%06d".format(random.nextInt(900000) + 100000)
            val snap = db.collection("private_ids").document(code).get().await()
            if (!snap.exists()) return code
        }
        return "PC-%06d".format(random.nextInt(900000) + 100000)
    }

    private suspend fun registerCurrentDevice(uid: String, pubKey: String, fingerprint: String) {
        val deviceId = "${Build.MANUFACTURER}_${Build.MODEL}"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(64)
            .ifBlank { "android_primary" }
        val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(80).ifBlank { "Android Device" }
        val docRef = db.collection("users").document(uid).collection("devices").document(deviceId)
        val snap = docRef.get().await()
        if (snap.exists()) {
            docRef.update(
                mapOf(
                    "deviceName" to deviceName,
                    "keyFingerprint" to fingerprint,
                    "identityPublicKey" to pubKey,
                    "activeSession" to true,
                    "lastActiveAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "deviceName" to deviceName,
                    "platform" to "Android ${Build.VERSION.RELEASE}",
                    "keyFingerprint" to fingerprint,
                    "identityPublicKey" to pubKey,
                    "activeSession" to true,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun checkUsernameAvailability(rawUsername: String): Result<Boolean> {
        val normalized = rawUsername.trim().lowercase().removePrefix("@")
        if (!USERNAME_REGEX.matches(normalized)) {
            return Result.failure(IllegalArgumentException("Use 3-24 lowercase letters, numbers, or underscores."))
        }
        return try {
            requireUserId()
            val snap = db.collection("usernames").document(normalized).get().await()
            Result.success(!snap.exists())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/$normalized")
            Result.failure(e)
        }
    }

    suspend fun completeOnboarding(
        account: UserAccount,
        rawUsername: String,
        displayName: String,
        bio: String,
        avatarThumb: String?,
        avatarColorHex: String
    ): Result<Unit> {
        val uid = requireUserId()
        val username = rawUsername.trim().lowercase().removePrefix("@")
        val cleanDisplay = displayName.trim().take(50)
        val cleanBio = bio.trim().take(200)
        if (!USERNAME_REGEX.matches(username)) {
            return Result.failure(IllegalArgumentException("Username must be 3-24 characters (a-z, 0-9, _)."))
        }
        if (cleanDisplay.isBlank()) {
            return Result.failure(IllegalArgumentException("Display name is required."))
        }

        return try {
            val keyInfo = cryptoManager.getIdentityKeyInfo(uid)
            val existingUserSnap = db.collection("usernames").document(username).get().await()
            if (existingUserSnap.exists() && existingUserSnap.getString("userId") != uid) {
                return Result.failure(IllegalStateException("@$username is already taken."))
            }

            val batch = db.batch()
            if (!existingUserSnap.exists()) {
                batch.set(
                    db.collection("usernames").document(username),
                    mapOf(
                        "userId" to uid,
                        "username" to username,
                        "privateId" to account.privateId,
                        "displayName" to cleanDisplay,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val pidRef = db.collection("private_ids").document(account.privateId)
            val pidSnap = pidRef.get().await()
            if (!pidSnap.exists()) {
                batch.set(
                    pidRef,
                    mapOf(
                        "userId" to uid,
                        "privateId" to account.privateId,
                        "username" to username,
                        "displayName" to cleanDisplay,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val publicProfilePayload = mapOf(
                "userId" to uid,
                "username" to username,
                "displayName" to cleanDisplay,
                "privateId" to account.privateId,
                "bio" to cleanBio,
                "avatarThumb" to avatarThumb?.take(60000),
                "avatarColorHex" to avatarColorHex,
                "identityPublicKey" to keyInfo.publicKeyBase64,
                "keyFingerprint" to keyInfo.fingerprint,
                "onlineStatus" to "online",
                "lastSeenText" to "Online",
                "profilePhotoVisibility" to account.profilePhotoVisibility,
                "aboutVisibility" to account.aboutVisibility,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(db.collection("public_profiles").document(uid), publicProfilePayload)

            val userUpdates = mutableMapOf<String, Any>(
                "username" to username,
                "displayName" to cleanDisplay,
                "bio" to cleanBio,
                "avatarColorHex" to avatarColorHex,
                "onboardingCompleted" to true,
                "identityPublicKey" to keyInfo.publicKeyBase64,
                "keyFingerprint" to keyInfo.fingerprint,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avatarThumb != null) userUpdates["avatarThumb"] = avatarThumb.take(60000)
            batch.update(db.collection("users").document(uid), userUpdates)

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        account: UserAccount,
        displayName: String,
        bio: String,
        avatarThumb: String?,
        avatarColorHex: String
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanDisplay = displayName.trim().take(50)
        val cleanBio = bio.trim().take(200)
        if (cleanDisplay.isBlank()) {
            return Result.failure(IllegalArgumentException("Display name cannot be blank."))
        }
        return try {
            val batch = db.batch()
            val userUpdates = mutableMapOf<String, Any>(
                "displayName" to cleanDisplay,
                "bio" to cleanBio,
                "avatarColorHex" to avatarColorHex,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avatarThumb != null) userUpdates["avatarThumb"] = avatarThumb.take(60000)
            batch.update(db.collection("users").document(uid), userUpdates)

            val pubUpdates = mutableMapOf<String, Any>(
                "displayName" to cleanDisplay,
                "bio" to cleanBio,
                "avatarColorHex" to avatarColorHex,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avatarThumb != null) pubUpdates["avatarThumb"] = avatarThumb.take(60000)
            batch.update(db.collection("public_profiles").document(uid), pubUpdates)

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updatePrivacyAndSecurity(updates: Map<String, Any>): Result<Unit> {
        val uid = requireUserId()
        return try {
            val userPayload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).update(userPayload).await()

            val pubUpdates = mutableMapOf<String, Any>()
            updates["profilePhotoVisibility"]?.let { pubUpdates["profilePhotoVisibility"] = it }
            updates["aboutVisibility"]?.let { pubUpdates["aboutVisibility"] = it }
            updates["onlineStatusVisibility"]?.let { vis ->
                pubUpdates["onlineStatus"] = if (vis == "nobody") "hidden" else "online"
            }
            if (pubUpdates.isNotEmpty()) {
                pubUpdates["updatedAt"] = FieldValue.serverTimestamp()
                db.collection("public_profiles").document(uid).update(pubUpdates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun rotateIdentityKey(): Result<String> {
        val uid = requireUserId()
        return try {
            val newInfo = cryptoManager.rotateIdentityKeyPair(uid)
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "identityPublicKey" to newInfo.publicKeyBase64,
                    "keyFingerprint" to newInfo.fingerprint,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("public_profiles").document(uid),
                mapOf(
                    "identityPublicKey" to newInfo.publicKeyBase64,
                    "keyFingerprint" to newInfo.fingerprint,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            registerCurrentDevice(uid, newInfo.publicKeyBase64, newInfo.fingerprint)
            Result.success(newInfo.fingerprint)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    /**
     * Searches strictly by @username or PrivateConnect ID (PC-XXXXXX).
     * Phone number and email search are intentionally disabled for privacy.
     */
    suspend fun lookupUserByUsernameOrPrivateId(rawQuery: String): Result<PublicProfile?> {
        val uid = requireUserId()
        val query = rawQuery.trim()
        if (query.isBlank()) return Result.success(null)
        return try {
            val upper = query.uppercase()
            val targetUid: String? = if (PRIVATE_ID_REGEX.matches(upper)) {
                db.collection("private_ids").document(upper).get().await().getString("userId")
            } else {
                val handle = query.lowercase().removePrefix("@")
                if (!USERNAME_REGEX.matches(handle)) {
                    return Result.failure(
                        IllegalArgumentException("Enter a valid @username or PrivateConnect ID (e.g. PC-829451).")
                    )
                }
                db.collection("usernames").document(handle).get().await().getString("userId")
            }
            if (targetUid.isNullOrBlank() || targetUid == uid) {
                return Result.success(null)
            }
            val profile = db.collection("public_profiles").document(targetUid).get().await()
                .toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "public_profiles")
            Result.failure(e)
        }
    }

    suspend fun getPublicProfile(targetUid: String): PublicProfile? {
        return try {
            requireUserId()
            db.collection("public_profiles").document(targetUid).get().await()
                .toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "public_profiles/$targetUid")
            null
        }
    }

    fun observePublicProfile(targetUid: String): Flow<PublicProfile?> = flow {
        val uid = requireUserId()
        val docRef = db.collection("public_profiles").document(targetUid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    emit(null)
                }
        )
    }

    suspend fun updatePresenceHeartbeat(online: Boolean, hideOnlineStatus: Boolean = false) {
        val uid = auth.currentUser?.uid ?: return
        runCatching {
            val statusStr = when {
                hideOnlineStatus -> "hidden"
                online -> "online"
                else -> "offline"
            }
            val lastSeenStr = when {
                hideOnlineStatus -> ""
                online -> "Online"
                else -> "Offline"
            }
            db.collection("public_profiles").document(uid).update(
                mapOf(
                    "onlineStatus" to statusStr,
                    "lastSeenText" to lastSeenStr,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun deleteAccount(account: UserAccount): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        return try {
            val batch = db.batch()
            if (account.username.isNotBlank()) {
                batch.delete(db.collection("usernames").document(account.username))
            }
            if (account.privateId.isNotBlank()) {
                batch.delete(db.collection("private_ids").document(account.privateId))
            }
            batch.delete(db.collection("public_profiles").document(uid))
            batch.delete(db.collection("users").document(uid))
            batch.commit().await()
            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }

    companion object {
        val USERNAME_REGEX = Regex("^[a-z0-9_]{3,24}$")
        val PRIVATE_ID_REGEX = Regex("^PC-[0-9]{6}$")
        private val KEY_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        private val KEY_HIDE_PREVIEW = booleanPreferencesKey("hide_lock_preview")
        private val KEY_CALL_ALERTS = booleanPreferencesKey("call_alerts")
        private val KEY_GROUP_ALERTS = booleanPreferencesKey("group_alerts")
        private val KEY_SECURITY_ALERTS = booleanPreferencesKey("security_alerts")
    }
}

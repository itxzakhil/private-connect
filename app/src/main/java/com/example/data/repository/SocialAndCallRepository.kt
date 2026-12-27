package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CallRecord
import com.example.data.model.CallSession
import com.example.data.model.StatusUpdate
import com.example.data.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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
import java.util.Date
import java.util.UUID

class SocialAndCallRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeStatuses(userId: String): Flow<List<StatusUpdate>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("statuses").whereArrayContains("audienceUids", uid)
                .snapshots()
                .map { snap ->
                    val now = Timestamp.now()
                    snap.toObjects(StatusUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.expiresAt == null || it.expiresAt > now }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, "statuses", uid) }
        )
    }

    suspend fun postStatus(
        account: UserAccount,
        audienceUids: List<String>,
        statusType: String,
        textContent: String,
        mediaThumb: String? = null,
        backgroundHex: String = "#7957FF"
    ): Result<Unit> {
        val uid = requireUserId()
        val statusId = "st_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val audience = (audienceUids + uid).distinct().take(50)
        val expiresAt = Timestamp(Date(System.currentTimeMillis() + 24L * 60L * 60L * 1000L))
        return try {
            val payload = mapOf(
                "userId" to uid,
                "username" to account.username.ifBlank { "user" },
                "displayName" to account.displayName,
                "audienceUids" to audience,
                "statusType" to statusType,
                "textContent" to textContent.trim().take(500),
                "mediaThumb" to mediaThumb?.take(60000),
                "backgroundHex" to backgroundHex,
                "viewerUids" to emptyList<String>(),
                "reactions" to emptyMap<String, List<String>>(),
                "expiresAt" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("statuses").document(statusId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "statuses/$statusId")
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(status: StatusUpdate) {
        val uid = auth.currentUser?.uid ?: return
        if (uid == status.userId || uid in status.viewerUids) return
        runCatching {
            db.collection("statuses").document(status.id).update(
                mapOf(
                    "viewerUids" to (status.viewerUids + uid).distinct().take(50),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }.onFailure { e ->
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, "statuses/${status.id}")
        }
    }

    suspend fun reactToStatus(status: StatusUpdate, emoji: String): Result<Unit> {
        val uid = requireUserId()
        return try {
            val reactions = status.reactions.toMutableMap()
            val list = (reactions[emoji] ?: emptyList()).toMutableList()
            if (uid in list) list.remove(uid) else list.add(uid)
            if (list.isEmpty()) reactions.remove(emoji) else reactions[emoji] = list
            db.collection("statuses").document(status.id).update(
                mapOf(
                    "reactions" to reactions,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "statuses/${status.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> {
        requireUserId()
        return try {
            db.collection("statuses").document(statusId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "statuses/$statusId")
            Result.failure(e)
        }
    }

    fun observeCallSessions(userId: String): Flow<List<CallSession>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("call_sessions").whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "calling" || it.status == "ringing" || it.status == "connected" }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, "call_sessions", uid) }
        )
    }

    fun observeCallHistory(userId: String): Flow<List<CallRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/calls"
        emitAll(
            db.collection("users").document(uid).collection("calls")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun startCallSession(
        caller: UserAccount,
        participantUids: List<String>,
        callType: String
    ): Result<CallSession> {
        val uid = requireUserId()
        val callId = "call_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val participants = (listOf(uid) + participantUids).distinct().take(20)
        if (participants.size < 2) {
            return Result.failure(IllegalArgumentException("At least one recipient is required"))
        }
        return try {
            // Starts as "calling" until recipient's online device receives it & ACKs to "ringing".
            val payload = mapOf(
                "callerId" to uid,
                "callerUsername" to caller.username.ifBlank { "user" },
                "callerDisplayName" to caller.displayName,
                "participantUids" to participants,
                "callType" to callType,
                "status" to "calling",
                "mutedUids" to emptyList<String>(),
                "cameraOffUids" to emptyList<String>(),
                "ringingByUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("call_sessions").document(callId).set(payload).await()
            val created = db.collection("call_sessions").document(callId).get().await()
                .toObject(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: CallSession(
                    id = callId,
                    callerId = uid,
                    callerUsername = caller.username,
                    callerDisplayName = caller.displayName,
                    participantUids = participants,
                    callType = callType,
                    status = "calling"
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "call_sessions/$callId")
            Result.failure(e)
        }
    }

    /**
     * Called automatically by the recipient's device when internet is ON and the call arrives.
     * Flips status from "calling" -> "ringing" so the caller hears ringback & sees "Ringing...".
     */
    suspend fun acknowledgeIncomingCall(session: CallSession) {
        val uid = auth.currentUser?.uid ?: return
        if (session.callerId == uid) return
        if (session.status != "calling" && uid in session.ringingByUids) return
        runCatching {
            val newRinging = (session.ringingByUids + uid).distinct().take(20)
            val updates = mutableMapOf<String, Any>(
                "ringingByUids" to newRinging,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (session.status == "calling") {
                updates["status"] = "ringing"
            }
            db.collection("call_sessions").document(session.id).update(updates).await()
        }.onFailure { e ->
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, "call_sessions/${session.id}")
        }
    }

    suspend fun updateCallSdpOffer(callId: String, sdp: String): Result<Unit> {
        requireUserId()
        return try {
            db.collection("call_sessions").document(callId).update(
                mapOf(
                    "offerSdp" to sdp.take(20000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "call_sessions/$callId")
            Result.failure(e)
        }
    }

    suspend fun updateCallSdpAnswer(callId: String, sdp: String): Result<Unit> {
        requireUserId()
        return try {
            db.collection("call_sessions").document(callId).update(
                mapOf(
                    "answerSdp" to sdp.take(20000),
                    "status" to "connected",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "call_sessions/$callId")
            Result.failure(e)
        }
    }

    suspend fun addIceCandidate(
        callId: String,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        val candId = "cand_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        runCatching {
            db.collection("call_sessions").document(callId)
                .collection("candidates").document(candId)
                .set(
                    mapOf(
                        "senderId" to uid,
                        "sdpMid" to sdpMid.take(64),
                        "sdpMLineIndex" to sdpMLineIndex.coerceIn(0, 32),
                        "candidate" to candidate.take(4096),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }.onFailure { e ->
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, "call_sessions/$callId/candidates/$candId")
        }
    }

    fun observeIceCandidates(callId: String): Flow<List<com.example.data.model.IceCandidateRecord>> = flow {
        val uid = requireUserId()
        val path = "call_sessions/$callId/candidates"
        emitAll(
            db.collection("call_sessions").document(callId).collection("candidates")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        com.example.data.model.IceCandidateRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun updateCallStatus(callId: String, newStatus: String): Result<Unit> {
        requireUserId()
        return try {
            db.collection("call_sessions").document(callId).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "call_sessions/$callId")
            Result.failure(e)
        }
    }

    suspend fun toggleCallMedia(
        session: CallSession,
        muteToggle: Boolean = false,
        cameraToggle: Boolean = false
    ): Result<Unit> {
        val uid = requireUserId()
        val newMuted = if (muteToggle) {
            if (uid in session.mutedUids) session.mutedUids - uid else (session.mutedUids + uid).distinct()
        } else session.mutedUids
        val newCamOff = if (cameraToggle) {
            if (uid in session.cameraOffUids) session.cameraOffUids - uid else (session.cameraOffUids + uid).distinct()
        } else session.cameraOffUids
        return try {
            db.collection("call_sessions").document(session.id).update(
                mapOf(
                    "mutedUids" to newMuted,
                    "cameraOffUids" to newCamOff,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "call_sessions/${session.id}")
            Result.failure(e)
        }
    }

    suspend fun logCallHistory(
        peerUid: String,
        peerUsername: String,
        peerDisplayName: String,
        callType: String,
        direction: String,
        status: String,
        durationSeconds: Long
    ) {
        val uid = auth.currentUser?.uid ?: return
        val recordId = "rec_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        runCatching {
            db.collection("users").document(uid).collection("calls").document(recordId)
                .set(
                    mapOf(
                        "peerUid" to peerUid,
                        "peerUsername" to peerUsername.take(30),
                        "peerDisplayName" to peerDisplayName.take(50),
                        "callType" to callType,
                        "direction" to direction,
                        "status" to status,
                        "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }.onFailure { e ->
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/calls/$recordId")
        }
    }

    private fun logAndRethrow(error: Throwable, op: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, op, path)
        }
        throw error
    }
}

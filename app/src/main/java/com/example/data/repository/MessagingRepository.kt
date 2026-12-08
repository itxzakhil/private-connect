package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.crypto.CryptoManager
import com.example.data.crypto.DecryptionResult
import com.example.data.model.BlockedEntry
import com.example.data.model.ChatRequest
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.data.model.DecryptedChatMessage
import com.example.data.model.DeviceSession
import com.example.data.model.EncryptedMessage
import com.example.data.model.PublicProfile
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

class MessagingRepository(
    private val db: FirebaseFirestore,
    private val cryptoManager: CryptoManager
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        CryptoManager(context.applicationContext)
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val query = db.collection("conversations").whereArrayContains("memberUids", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, "conversations", uid) }
        )
    }

    fun observeMessages(userId: String, conversationId: String): Flow<List<DecryptedChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "conversations/$conversationId/messages"
        val query = db.collection("conversations")
            .document(conversationId)
            .collection("messages")
            .whereArrayContains("memberUids", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    val rawList = snap.toObjects(
                        EncryptedMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }

                    val now = Timestamp.now()
                    rawList
                        .filter { msg -> msg.disappearingAt == null || msg.disappearingAt > now }
                        .map { msg ->
                            if (msg.deletedForEveryone) {
                                DecryptedChatMessage(raw = msg, text = "This message was deleted")
                            } else {
                                when (
                                    val dec = cryptoManager.decryptPayload(
                                        currentUid = uid,
                                        conversationId = conversationId,
                                        senderUid = msg.senderId,
                                        ciphertextBase64 = msg.ciphertext,
                                        ivBase64 = msg.iv,
                                        ephemeralPublicKeyBase64 = msg.ephemeralPublicKey,
                                        wrappedKeys = msg.wrappedKeys
                                    )
                                ) {
                                    is DecryptionResult.Success -> DecryptedChatMessage(
                                        raw = msg,
                                        text = dec.text,
                                        replyPreview = dec.replyPreview,
                                        attachmentName = dec.attachmentName,
                                        attachmentMeta = dec.attachmentMeta,
                                        mediaThumb = dec.mediaThumb,
                                        voiceDurationSec = dec.voiceDurationSec
                                    )
                                    DecryptionResult.KeyUnavailable,
                                    DecryptionResult.IntegrityError -> DecryptedChatMessage(
                                        raw = msg,
                                        text = "Encrypted with another device key • Verify safety number",
                                        decryptionFailed = true
                                    )
                                }
                            }
                        }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeContacts(userId: String): Flow<List<ContactEntry>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/contacts"
        emitAll(
            db.collection("users").document(uid).collection("contacts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ContactEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeBlocked(userId: String): Flow<List<BlockedEntry>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/blocked"
        emitAll(
            db.collection("users").document(uid).collection("blocked")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BlockedEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeDevices(userId: String): Flow<List<DeviceSession>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/devices"
        emitAll(
            db.collection("users").document(uid).collection("devices")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DeviceSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeIncomingRequests(userId: String): Flow<List<ChatRequest>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("chat_requests").whereEqualTo("recipientId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "pending" }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, "chat_requests", uid) }
        )
    }

    fun observeOutgoingRequests(userId: String): Flow<List<ChatRequest>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("chat_requests").whereEqualTo("senderId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "pending" }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, "chat_requests", uid) }
        )
    }

    suspend fun sendChatRequest(sender: UserAccount, recipient: PublicProfile): Result<Unit> {
        val uid = requireUserId()
        val reqId = "${uid}_${recipient.userId}".take(128)
        return try {
            val reqRef = db.collection("chat_requests").document(reqId)
            val existing = runCatching { reqRef.get().await() }.getOrNull()
            if (existing != null && existing.exists()) {
                if (existing.getString("status") == "pending") {
                    return Result.success(Unit)
                }
                reqRef.delete().await()
            }
            val payload = mapOf(
                "senderId" to uid,
                "recipientId" to recipient.userId,
                "senderUsername" to sender.username,
                "senderDisplayName" to sender.displayName,
                "senderPrivateId" to sender.privateId,
                "recipientUsername" to recipient.username,
                "recipientDisplayName" to recipient.displayName,
                "recipientPrivateId" to recipient.privateId,
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            reqRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chat_requests/$reqId")
            Result.failure(e)
        }
    }

    suspend fun respondToChatRequest(
        currentAccount: UserAccount,
        request: ChatRequest,
        accept: Boolean
    ): Result<String?> {
        val uid = requireUserId()
        return try {
            db.collection("chat_requests").document(request.id).update(
                mapOf(
                    "status" to if (accept) "accepted" else "rejected",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (!accept) return Result.success(null)

            val peerProfile = db.collection("public_profiles").document(request.senderId).get().await()
                .toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            upsertContactEntry(
                ownerUid = uid,
                contactUid = request.senderId,
                username = request.senderUsername,
                displayName = peerProfile?.displayName ?: request.senderDisplayName,
                privateId = request.senderPrivateId,
                avatarColorHex = peerProfile?.avatarColorHex ?: "#36D9FF",
                avatarThumb = peerProfile?.avatarThumb,
                identityPublicKey = peerProfile?.identityPublicKey ?: "",
                keyFingerprint = peerProfile?.keyFingerprint ?: ""
            )

            val convId = openOrCreateDirectChat(
                currentAccount = currentAccount,
                peerUid = request.senderId,
                peerUsername = request.senderUsername,
                peerDisplayName = peerProfile?.displayName ?: request.senderDisplayName
            ).getOrThrow()

            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chat_requests/${request.id}")
            Result.failure(e)
        }
    }

    suspend fun addDirectContactAndStartChat(
        currentAccount: UserAccount,
        peer: PublicProfile
    ): Result<String> {
        val uid = requireUserId()
        return try {
            upsertContactEntry(
                ownerUid = uid,
                contactUid = peer.userId,
                username = peer.username,
                displayName = peer.displayName,
                privateId = peer.privateId,
                avatarColorHex = peer.avatarColorHex,
                avatarThumb = peer.avatarThumb,
                identityPublicKey = peer.identityPublicKey,
                keyFingerprint = peer.keyFingerprint
            )

            openOrCreateDirectChat(
                currentAccount = currentAccount,
                peerUid = peer.userId,
                peerUsername = peer.username,
                peerDisplayName = peer.displayName
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/contacts/${peer.userId}")
            Result.failure(e)
        }
    }

    private suspend fun upsertContactEntry(
        ownerUid: String,
        contactUid: String,
        username: String,
        displayName: String,
        privateId: String,
        avatarColorHex: String,
        avatarThumb: String?,
        identityPublicKey: String,
        keyFingerprint: String
    ) {
        val contactRef = db.collection("users").document(ownerUid)
            .collection("contacts").document(contactUid)
        val existing = runCatching { contactRef.get().await() }.getOrNull()
        if (existing != null && existing.exists()) {
            val updates = mutableMapOf<String, Any>(
                "username" to username,
                "displayName" to displayName,
                "avatarColorHex" to avatarColorHex,
                "identityPublicKey" to identityPublicKey,
                "keyFingerprint" to keyFingerprint,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avatarThumb != null) updates["avatarThumb"] = avatarThumb
            contactRef.update(updates).await()
        } else {
            val payload = mapOf(
                "contactUid" to contactUid,
                "username" to username,
                "displayName" to displayName,
                "privateId" to privateId,
                "avatarColorHex" to avatarColorHex,
                "avatarThumb" to avatarThumb,
                "identityPublicKey" to identityPublicKey,
                "keyFingerprint" to keyFingerprint,
                "verified" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            contactRef.set(payload).await()
        }
    }

    suspend fun openOrCreateDirectChat(
        currentAccount: UserAccount,
        peerUid: String,
        peerUsername: String,
        peerDisplayName: String
    ): Result<String> {
        val uid = requireUserId()
        val pair = listOf(uid, peerUid).sorted()
        val convId = "dm_${pair[0].take(20)}_${pair[1].take(20)}"
        return try {
            val docRef = db.collection("conversations").document(convId)
            val existing = runCatching { docRef.get().await() }.getOrNull()
            if (existing == null || !existing.exists()) {
                val payload = mapOf(
                    "type" to "direct",
                    "title" to "",
                    "memberUids" to pair,
                    "adminUids" to pair,
                    "memberLabels" to mapOf(
                        uid to "@${currentAccount.username}",
                        peerUid to "@$peerUsername"
                    ),
                    "createdBy" to uid,
                    "lastMessagePreview" to "E2EE channel ready",
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "archivedBy" to emptyList<String>(),
                    "mutedBy" to emptyList<String>(),
                    "disappearingSeconds" to currentAccount.disappearingSeconds,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "conversations/$convId")
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        currentAccount: UserAccount,
        title: String,
        description: String,
        selectedContacts: List<ContactEntry>,
        avatarColorHex: String
    ): Result<String> {
        val uid = requireUserId()
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Group name required"))
        val convId = "grp_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val members = (listOf(uid) + selectedContacts.map { it.contactUid }).distinct().take(50)
        val labels = mutableMapOf(uid to "@${currentAccount.username}")
        selectedContacts.forEach { labels[it.contactUid] = "@${it.username}" }
        val inviteCode = "pc-${UUID.randomUUID().toString().take(8)}"

        return try {
            val payload = mapOf(
                "type" to "group",
                "title" to cleanTitle,
                "description" to description.trim().take(240),
                "avatarColorHex" to avatarColorHex,
                "memberUids" to members,
                "adminUids" to listOf(uid),
                "memberLabels" to labels,
                "createdBy" to uid,
                "lastMessagePreview" to "Encrypted group created",
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "archivedBy" to emptyList<String>(),
                "mutedBy" to emptyList<String>(),
                "disappearingSeconds" to currentAccount.disappearingSeconds,
                "inviteCode" to inviteCode,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("conversations").document(convId).set(payload).await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations/$convId")
            Result.failure(e)
        }
    }

    suspend fun sendEncryptedMessage(
        sender: UserAccount,
        conversation: Conversation,
        text: String,
        messageKind: String = "text",
        replyPreview: String? = null,
        replyToId: String? = null,
        attachmentName: String? = null,
        attachmentMeta: String? = null,
        mediaThumb: String? = null,
        voiceDurationSec: Int? = null
    ): Result<Unit> {
        val uid = requireUserId()
        if (text.isBlank() && attachmentName.isNullOrBlank() && mediaThumb.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Message cannot be empty"))
        }
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val path = "conversations/${conversation.id}/messages/$msgId"
        return try {
            val recipientPubKeys = mutableMapOf<String, String>()
            for (memberUid in conversation.memberUids) {
                val snap = db.collection("public_profiles").document(memberUid).get().await()
                val pub = snap.getString("identityPublicKey")
                if (!pub.isNullOrBlank()) recipientPubKeys[memberUid] = pub
            }

            val envelope = cryptoManager.encryptPayload(
                senderUid = uid,
                conversationId = conversation.id,
                recipientPublicKeys = recipientPubKeys,
                text = text.trim(),
                replyPreview = replyPreview,
                attachmentName = attachmentName,
                attachmentMeta = attachmentMeta,
                mediaThumb = mediaThumb,
                voiceDurationSec = voiceDurationSec
            )

            val disappearingAt = if (conversation.disappearingSeconds > 0L) {
                Timestamp(Date(System.currentTimeMillis() + conversation.disappearingSeconds * 1000L))
            } else null

            val payload = mapOf(
                "senderId" to uid,
                "senderUsername" to sender.username.ifBlank { "user" },
                "memberUids" to conversation.memberUids,
                "ciphertext" to envelope.ciphertextBase64,
                "iv" to envelope.ivBase64,
                "ephemeralPublicKey" to envelope.ephemeralPublicKeyBase64,
                "wrappedKeys" to envelope.wrappedKeys,
                "messageKind" to messageKind,
                "reactions" to emptyMap<String, List<String>>(),
                "readBy" to listOf(uid),
                "deliveredTo" to listOf(uid),
                "replyToId" to replyToId,
                "pinned" to false,
                "edited" to false,
                "deletedForEveryone" to false,
                "disappearingAt" to disappearingAt,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val previewLabel = when (messageKind) {
                "image" -> "Encrypted photo"
                "video" -> "Encrypted video"
                "document" -> "Encrypted document"
                "voice" -> "Encrypted voice message"
                "sticker", "gif" -> "Encrypted sticker"
                else -> "Encrypted message"
            }

            val batch = db.batch()
            batch.set(
                db.collection("conversations").document(conversation.id)
                    .collection("messages").document(msgId),
                payload
            )
            batch.update(
                db.collection("conversations").document(conversation.id),
                mapOf(
                    "lastMessagePreview" to previewLabel,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun editEncryptedMessage(
        conversation: Conversation,
        message: EncryptedMessage,
        newText: String
    ): Result<Unit> {
        val uid = requireUserId()
        if (message.senderId != uid) return Result.failure(IllegalAccessException("Cannot edit others' messages"))
        val path = "conversations/${conversation.id}/messages/${message.id}"
        return try {
            val recipientPubKeys = mutableMapOf<String, String>()
            for (memberUid in conversation.memberUids) {
                val pub = db.collection("public_profiles").document(memberUid).get().await()
                    .getString("identityPublicKey")
                if (!pub.isNullOrBlank()) recipientPubKeys[memberUid] = pub
            }
            val envelope = cryptoManager.encryptPayload(
                senderUid = uid,
                conversationId = conversation.id,
                recipientPublicKeys = recipientPubKeys,
                text = newText.trim()
            )
            db.collection("conversations").document(conversation.id)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "ciphertext" to envelope.ciphertextBase64,
                        "iv" to envelope.ivBase64,
                        "ephemeralPublicKey" to envelope.ephemeralPublicKeyBase64,
                        "wrappedKeys" to envelope.wrappedKeys,
                        "edited" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForEveryone(conversationId: String, messageId: String): Result<Unit> {
        requireUserId()
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "deletedForEveryone" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        conversationId: String,
        message: EncryptedMessage,
        emoji: String
    ): Result<Unit> {
        val uid = requireUserId()
        val path = "conversations/$conversationId/messages/${message.id}"
        return try {
            val updated = message.reactions.toMutableMap()
            val list = (updated[emoji] ?: emptyList()).toMutableList()
            if (uid in list) list.remove(uid) else list.add(uid)
            if (list.isEmpty()) updated.remove(emoji) else updated[emoji] = list
            db.collection("conversations").document(conversationId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "reactions" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePinMessage(conversationId: String, message: EncryptedMessage): Result<Unit> {
        requireUserId()
        val newPinned = !message.pinned
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("conversations").document(conversationId)
                    .collection("messages").document(message.id),
                mapOf(
                    "pinned" to newPinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("conversations").document(conversationId),
                mapOf(
                    "pinnedMessageId" to if (newPinned) message.id else "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun markMessagesDeliveredAndRead(
        conversationId: String,
        messages: List<EncryptedMessage>,
        sendReadReceipt: Boolean
    ) {
        val uid = auth.currentUser?.uid ?: return
        val pending = messages.filter {
            it.senderId != uid && (uid !in it.deliveredTo || (sendReadReceipt && uid !in it.readBy))
        }.takeLast(15)
        if (pending.isEmpty()) return
        runCatching {
            val batch = db.batch()
            pending.forEach { msg ->
                val newDelivered = (msg.deliveredTo + uid).distinct()
                val newRead = if (sendReadReceipt) (msg.readBy + uid).distinct() else msg.readBy
                batch.update(
                    db.collection("conversations").document(conversationId)
                        .collection("messages").document(msg.id),
                    mapOf(
                        "deliveredTo" to newDelivered,
                        "readBy" to newRead,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        }.onFailure { e ->
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages")
        }
    }

    suspend fun toggleArchiveConversation(conversation: Conversation): Result<Unit> {
        val uid = requireUserId()
        val updated = if (uid in conversation.archivedBy) {
            conversation.archivedBy - uid
        } else {
            (conversation.archivedBy + uid).distinct()
        }
        return updateConversationFields(conversation.id, mapOf("archivedBy" to updated))
    }

    suspend fun toggleMuteConversation(conversation: Conversation): Result<Unit> {
        val uid = requireUserId()
        val updated = if (uid in conversation.mutedBy) {
            conversation.mutedBy - uid
        } else {
            (conversation.mutedBy + uid).distinct()
        }
        return updateConversationFields(conversation.id, mapOf("mutedBy" to updated))
    }

    suspend fun updateGroupDetails(
        conversationId: String,
        title: String,
        description: String,
        disappearingSeconds: Long
    ): Result<Unit> = updateConversationFields(
        conversationId,
        mapOf(
            "title" to title.trim().take(80),
            "description" to description.trim().take(240),
            "disappearingSeconds" to disappearingSeconds
        )
    )

    suspend fun addGroupMember(conversation: Conversation, profile: PublicProfile): Result<Unit> {
        requireUserId()
        if (profile.userId in conversation.memberUids) return Result.success(Unit)
        val newMembers = (conversation.memberUids + profile.userId).distinct().take(50)
        val newLabels = conversation.memberLabels.toMutableMap().apply {
            put(profile.userId, "@${profile.username}")
        }
        return updateConversationFields(
            conversation.id,
            mapOf("memberUids" to newMembers, "memberLabels" to newLabels)
        )
    }

    suspend fun removeOrLeaveGroup(conversation: Conversation, targetUid: String): Result<Unit> {
        requireUserId()
        val newMembers = conversation.memberUids.filterNot { it == targetUid }
        if (newMembers.isEmpty()) {
            return deleteGroup(conversation.id)
        }
        val newAdmins = conversation.adminUids.filterNot { it == targetUid }.ifEmpty { listOf(newMembers.first()) }
        val newLabels = conversation.memberLabels.toMutableMap().apply { remove(targetUid) }
        return updateConversationFields(
            conversation.id,
            mapOf(
                "memberUids" to newMembers,
                "adminUids" to newAdmins,
                "memberLabels" to newLabels
            )
        )
    }

    suspend fun toggleGroupAdmin(conversation: Conversation, targetUid: String): Result<Unit> {
        requireUserId()
        val newAdmins = if (targetUid in conversation.adminUids) {
            (conversation.adminUids - targetUid).ifEmpty { listOf(conversation.createdBy) }
        } else {
            (conversation.adminUids + targetUid).distinct().take(20)
        }
        return updateConversationFields(conversation.id, mapOf("adminUids" to newAdmins))
    }

    suspend fun deleteGroup(conversationId: String): Result<Unit> {
        requireUserId()
        return try {
            db.collection("conversations").document(conversationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    private suspend fun updateConversationFields(conversationId: String, fields: Map<String, Any>): Result<Unit> {
        requireUserId()
        return try {
            val payload = fields.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("conversations").document(conversationId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun blockUser(profile: PublicProfile, reason: String = "User blocked"): Result<Unit> {
        val uid = requireUserId()
        return try {
            db.collection("users").document(uid).collection("blocked")
                .document(profile.userId)
                .set(
                    mapOf(
                        "blockedUid" to profile.userId,
                        "username" to profile.username,
                        "displayName" to profile.displayName,
                        "privateId" to profile.privateId,
                        "reason" to reason.take(200),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/blocked/${profile.userId}")
            Result.failure(e)
        }
    }

    suspend fun unblockUser(blockedUid: String): Result<Unit> {
        val uid = requireUserId()
        return try {
            db.collection("users").document(uid).collection("blocked").document(blockedUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/blocked/$blockedUid")
            Result.failure(e)
        }
    }

    suspend fun reportUser(profile: PublicProfile, reason: String, details: String): Result<Unit> {
        val uid = requireUserId()
        val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        return try {
            db.collection("users").document(uid).collection("reports").document(reportId)
                .set(
                    mapOf(
                        "reportedUid" to profile.userId,
                        "reportedUsername" to profile.username,
                        "reason" to reason.take(100),
                        "details" to details.take(500),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/reports/$reportId")
            Result.failure(e)
        }
    }

    suspend fun verifyContactSafetyNumber(contactUid: String, verified: Boolean): Result<Unit> {
        val uid = requireUserId()
        return try {
            db.collection("users").document(uid).collection("contacts").document(contactUid)
                .update(
                    mapOf(
                        "verified" to verified,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/contacts/$contactUid")
            Result.failure(e)
        }
    }

    suspend fun revokeDeviceSession(deviceId: String): Result<Unit> {
        val uid = requireUserId()
        return try {
            db.collection("users").document(uid).collection("devices").document(deviceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/devices/$deviceId")
            Result.failure(e)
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

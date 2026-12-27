package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val privateEmail: String = "",
    val privateId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarThumb: String? = null,
    val avatarColorHex: String = "#7957FF",
    val onboardingCompleted: Boolean = false,
    val emailVisibility: String = "nobody",
    val phoneVisibility: String = "nobody",
    val profilePhotoVisibility: String = "contacts",
    val aboutVisibility: String = "contacts",
    val lastSeenVisibility: String = "contacts",
    val onlineStatusVisibility: String = "contacts",
    val readReceiptsEnabled: Boolean = true,
    val typingIndicatorsEnabled: Boolean = true,
    val disappearingSeconds: Long = 0L,
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val twoStepEnabled: Boolean = false,
    val securityNotificationsEnabled: Boolean = true,
    val identityPublicKey: String = "",
    val keyFingerprint: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val privateId: String = "",
    val bio: String = "",
    val avatarThumb: String? = null,
    val avatarColorHex: String = "#7957FF",
    val identityPublicKey: String = "",
    val keyFingerprint: String = "",
    val onlineStatus: String = "online",
    val lastSeenText: String = "",
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    val profilePhotoVisibility: String = "contacts",
    val aboutVisibility: String = "contacts",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContactEntry(
    @DocumentId val id: String = "",
    val contactUid: String = "",
    val username: String = "",
    val displayName: String = "",
    val privateId: String = "",
    val avatarColorHex: String = "#7957FF",
    val avatarThumb: String? = null,
    val identityPublicKey: String = "",
    val keyFingerprint: String = "",
    val verified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedEntry(
    @DocumentId val id: String = "",
    val blockedUid: String = "",
    val username: String = "",
    val displayName: String = "",
    val privateId: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeviceSession(
    @DocumentId val id: String = "",
    val deviceName: String = "",
    val platform: String = "Android",
    val keyFingerprint: String = "",
    val identityPublicKey: String = "",
    val activeSession: Boolean = true,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallRecord(
    @DocumentId val id: String = "",
    val peerUid: String = "",
    val peerUsername: String = "",
    val peerDisplayName: String = "",
    val callType: String = "audio",
    val direction: String = "outgoing",
    val status: String = "completed",
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatRequest(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val recipientId: String = "",
    val senderUsername: String = "",
    val senderDisplayName: String = "",
    val senderPrivateId: String = "",
    val recipientUsername: String = "",
    val recipientDisplayName: String = "",
    val recipientPrivateId: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val type: String = "direct",
    val title: String = "",
    val description: String = "",
    val avatarColorHex: String = "#7957FF",
    val avatarThumb: String? = null,
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val memberLabels: Map<String, String> = emptyMap(),
    val createdBy: String = "",
    val lastMessagePreview: String = "Encrypted chat",
    val lastMessageSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val archivedBy: List<String> = emptyList(),
    val mutedBy: List<String> = emptyList(),
    val pinnedMessageId: String? = null,
    val disappearingSeconds: Long = 0L,
    val inviteCode: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EncryptedMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderUsername: String = "",
    val memberUids: List<String> = emptyList(),
    val ciphertext: String = "",
    val iv: String = "",
    val ephemeralPublicKey: String = "",
    val wrappedKeys: Map<String, String> = emptyMap(),
    val messageKind: String = "text",
    val reactions: Map<String, List<String>> = emptyMap(),
    val readBy: List<String> = emptyList(),
    val deliveredTo: List<String> = emptyList(),
    val replyToId: String? = null,
    val pinned: Boolean = false,
    val edited: Boolean = false,
    val deletedForEveryone: Boolean = false,
    val disappearingAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DecryptedChatMessage(
    val raw: EncryptedMessage,
    val text: String,
    val replyPreview: String? = null,
    val attachmentName: String? = null,
    val attachmentMeta: String? = null,
    val mediaThumb: String? = null,
    val voiceDurationSec: Int? = null,
    val decryptionFailed: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class StatusUpdate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val audienceUids: List<String> = emptyList(),
    val statusType: String = "text",
    val textContent: String = "",
    val mediaThumb: String? = null,
    val backgroundHex: String = "#7957FF",
    val viewerUids: List<String> = emptyList(),
    val reactions: Map<String, List<String>> = emptyMap(),
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerUsername: String = "",
    val callerDisplayName: String = "",
    val participantUids: List<String> = emptyList(),
    val callType: String = "audio",
    val status: String = "calling",
    val mutedUids: List<String> = emptyList(),
    val cameraOffUids: List<String> = emptyList(),
    val ringingByUids: List<String> = emptyList(),
    val offerSdp: String? = null,
    val answerSdp: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IceCandidateRecord(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val sdpMid: String = "",
    val sdpMLineIndex: Int = 0,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class LocalAppPreferences(
    val appLockPinHash: String? = null,
    val hideLockScreenPreview: Boolean = true,
    val callAlertsEnabled: Boolean = true,
    val groupAlertsEnabled: Boolean = true,
    val securityAlertsEnabled: Boolean = true
)

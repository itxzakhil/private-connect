package com.example.ui.dashboard

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.calls.NetworkAndPresenceMonitor
import com.example.data.crypto.CryptoManager
import com.example.data.model.BlockedEntry
import com.example.data.model.CallRecord
import com.example.data.model.CallSession
import com.example.data.model.IceCandidateRecord
import com.example.data.model.ChatRequest
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.data.model.DecryptedChatMessage
import com.example.data.model.DeviceSession
import com.example.data.model.EncryptedMessage
import com.example.data.model.LocalAppPreferences
import com.example.data.model.PublicProfile
import com.example.data.model.StatusUpdate
import com.example.data.model.UserAccount
import com.example.data.repository.AccountRepository
import com.example.data.repository.MessagingRepository
import com.example.data.repository.SocialAndCallRepository
import com.example.data.repository.reauthenticateGoogleCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class MainViewModel(
    val currentUserId: String,
    private val accountRepo: AccountRepository,
    private val messagingRepo: MessagingRepository,
    private val socialCallRepo: SocialAndCallRepository,
    val cryptoManager: CryptoManager,
    private val networkMonitor: NetworkAndPresenceMonitor
) : ViewModel() {

    val isDeviceOnline: StateFlow<Boolean> = networkMonitor.isOnline
    private var presenceJob: Job? = null
    private val acknowledgedCallIds = mutableSetOf<String>()

    private val _busyMessage = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _busyMessage.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _actionBanner = MutableStateFlow<String?>(null)
    val actionBanner: StateFlow<String?> = _actionBanner.asStateFlow()

    private val _appUnlocked = MutableStateFlow(false)
    val appUnlocked: StateFlow<Boolean> = _appUnlocked.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)

    private val _startedCallSession = MutableStateFlow<CallSession?>(null)
    val startedCallSession: StateFlow<CallSession?> = _startedCallSession.asStateFlow()

    private fun <T> Flow<T>.asUiState(tag: String, fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "$tag stream error", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val accountState: StateFlow<UiState<UserAccount?>> =
        accountRepo.observeUserAccount(currentUserId)
            .asUiState("Account", "Failed to load account")

    val localPrefs: StateFlow<LocalAppPreferences> =
        accountRepo.localPreferences
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalAppPreferences())

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        messagingRepo.observeConversations(currentUserId)
            .asUiState("Conversations", "Failed to load conversations")

    val contactsState: StateFlow<UiState<List<ContactEntry>>> =
        messagingRepo.observeContacts(currentUserId)
            .asUiState("Contacts", "Failed to load contacts")

    val blockedState: StateFlow<UiState<List<BlockedEntry>>> =
        messagingRepo.observeBlocked(currentUserId)
            .asUiState("Blocked", "Failed to load blocked users")

    val devicesState: StateFlow<UiState<List<DeviceSession>>> =
        messagingRepo.observeDevices(currentUserId)
            .asUiState("Devices", "Failed to load linked devices")

    val incomingRequestsState: StateFlow<UiState<List<ChatRequest>>> =
        messagingRepo.observeIncomingRequests(currentUserId)
            .asUiState("IncomingRequests", "Failed to load requests")

    val outgoingRequestsState: StateFlow<UiState<List<ChatRequest>>> =
        messagingRepo.observeOutgoingRequests(currentUserId)
            .asUiState("OutgoingRequests", "Failed to load sent requests")

    val statusesState: StateFlow<UiState<List<StatusUpdate>>> =
        socialCallRepo.observeStatuses(currentUserId)
            .asUiState("Statuses", "Failed to load status updates")

    val callSessionsState: StateFlow<UiState<List<CallSession>>> =
        socialCallRepo.observeCallSessions(currentUserId)
            .asUiState("CallSessions", "Failed to observe calls")

    val callHistoryState: StateFlow<UiState<List<CallRecord>>> =
        socialCallRepo.observeCallHistory(currentUserId)
            .asUiState("CallHistory", "Failed to load call history")

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeMessagesState: StateFlow<UiState<List<DecryptedChatMessage>>> =
        _activeConversationId
            .flatMapLatest { convId ->
                if (convId.isNullOrBlank()) flowOf(emptyList())
                else messagingRepo.observeMessages(currentUserId, convId)
            }
            .asUiState("Messages", "Failed to load encrypted messages")

    init {
        networkMonitor.start()
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            if (user != null && user.uid == currentUserId) {
                accountRepo.ensureAccountOnSignIn(user)
                    .onFailure { e -> _actionError.value = e.localizedMessage }
            }
        }
        // Automatically ACK incoming "calling" sessions to "ringing" when device internet is ON.
        viewModelScope.launch {
            callSessionsState.collect { state ->
                if (state is UiState.Success && isDeviceOnline.value) {
                    state.data.forEach { session ->
                        if (session.callerId != currentUserId &&
                            session.status == "calling" &&
                            acknowledgedCallIds.add(session.id)
                        ) {
                            socialCallRepo.acknowledgeIncomingCall(session)
                        }
                    }
                }
            }
        }
        // Also retry acknowledging any waiting incoming calls the moment internet turns back ON.
        viewModelScope.launch {
            isDeviceOnline.collect { online ->
                if (online) {
                    val sessions = (callSessionsState.value as? UiState.Success)?.data.orEmpty()
                    sessions.forEach { session ->
                        if (session.callerId != currentUserId && session.status == "calling") {
                            socialCallRepo.acknowledgeIncomingCall(session)
                        }
                    }
                    val hideStatus = (accountState.value as? UiState.Success)?.data?.onlineStatusVisibility == "nobody"
                    accountRepo.updatePresenceHeartbeat(online = true, hideOnlineStatus = hideStatus)
                }
            }
        }
    }

    fun startPresenceHeartbeat() {
        presenceJob?.cancel()
        presenceJob = viewModelScope.launch {
            while (isActive) {
                val hideStatus = (accountState.value as? UiState.Success)?.data?.onlineStatusVisibility == "nobody"
                if (isDeviceOnline.value) {
                    accountRepo.updatePresenceHeartbeat(online = true, hideOnlineStatus = hideStatus)
                }
                delay(15_000L)
            }
        }
    }

    fun stopPresenceHeartbeat() {
        presenceJob?.cancel()
        presenceJob = null
        viewModelScope.launch {
            val hideStatus = (accountState.value as? UiState.Success)?.data?.onlineStatusVisibility == "nobody"
            accountRepo.updatePresenceHeartbeat(online = false, hideOnlineStatus = hideStatus)
        }
    }

    override fun onCleared() {
        super.onCleared()
        presenceJob?.cancel()
        networkMonitor.stop()
    }

    fun selectConversation(conversationId: String?) {
        _activeConversationId.value = conversationId
    }

    fun clearFeedback() {
        _actionError.value = null
        _actionBanner.value = null
    }

    fun unlockApp(pin: String): Boolean {
        val ok = accountRepo.verifyAppLockPin(pin, localPrefs.value.appLockPinHash)
        if (ok) _appUnlocked.value = true
        return ok
    }

    fun markUnlockedWithoutPin() {
        _appUnlocked.value = true
    }

    fun lockAppNow() {
        _appUnlocked.value = false
    }

    suspend fun checkUsername(username: String): Result<Boolean> =
        accountRepo.checkUsernameAvailability(username)

    fun completeOnboarding(
        account: UserAccount,
        username: String,
        displayName: String,
        bio: String,
        avatarThumb: String?,
        avatarColorHex: String
    ) {
        viewModelScope.launch {
            _busyMessage.value = true
            _actionError.value = null
            accountRepo.completeOnboarding(account, username, displayName, bio, avatarThumb, avatarColorHex)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to save profile" }
            _busyMessage.value = false
        }
    }

    fun updateProfile(
        account: UserAccount,
        displayName: String,
        bio: String,
        avatarThumb: String?,
        avatarColorHex: String
    ) {
        viewModelScope.launch {
            _busyMessage.value = true
            accountRepo.updateProfile(account, displayName, bio, avatarThumb, avatarColorHex)
                .onSuccess { _actionBanner.value = "Profile updated" }
                .onFailure { _actionError.value = it.localizedMessage }
            _busyMessage.value = false
        }
    }

    fun updatePrivacy(updates: Map<String, Any>, banner: String = "Privacy settings saved") {
        viewModelScope.launch {
            accountRepo.updatePrivacyAndSecurity(updates)
                .onSuccess { _actionBanner.value = banner }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun setAppLockPin(pin: String?) {
        viewModelScope.launch {
            accountRepo.setAppLockPin(pin)
            accountRepo.updatePrivacyAndSecurity(mapOf("appLockEnabled" to !pin.isNullOrBlank()))
            _appUnlocked.value = true
            _actionBanner.value = if (pin.isNullOrBlank()) "App Lock disabled" else "App Lock PIN enabled"
        }
    }

    fun updateNotificationPrefs(
        hidePreview: Boolean? = null,
        callAlerts: Boolean? = null,
        groupAlerts: Boolean? = null,
        securityAlerts: Boolean? = null
    ) {
        viewModelScope.launch {
            accountRepo.updateNotificationPrefs(hidePreview, callAlerts, groupAlerts, securityAlerts)
            _actionBanner.value = "Notification preferences updated"
        }
    }

    fun rotateIdentityKey() {
        viewModelScope.launch {
            _busyMessage.value = true
            accountRepo.rotateIdentityKey()
                .onSuccess { fp -> _actionBanner.value = "New E2EE key generated: ${fp.take(14)}..." }
                .onFailure { _actionError.value = it.localizedMessage }
            _busyMessage.value = false
        }
    }

    suspend fun searchUser(query: String): Result<PublicProfile?> =
        accountRepo.lookupUserByUsernameOrPrivateId(query)

    suspend fun fetchPublicProfile(uid: String): PublicProfile? =
        accountRepo.getPublicProfile(uid)

    fun sendChatRequest(sender: UserAccount, recipient: PublicProfile) {
        viewModelScope.launch {
            messagingRepo.sendChatRequest(sender, recipient)
                .onSuccess { _actionBanner.value = "Chat request sent to @${recipient.username}" }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun respondToRequest(account: UserAccount, request: ChatRequest, accept: Boolean, onOpened: (String) -> Unit = {}) {
        viewModelScope.launch {
            messagingRepo.respondToChatRequest(account, request, accept)
                .onSuccess { convId ->
                    if (accept && convId != null) {
                        _actionBanner.value = "Connected with @${request.senderUsername}"
                        onOpened(convId)
                    } else {
                        _actionBanner.value = "Request declined"
                    }
                }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun startDirectChat(account: UserAccount, peer: PublicProfile, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            messagingRepo.addDirectContactAndStartChat(account, peer)
                .onSuccess { convId -> onOpened(convId) }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun openContactChat(account: UserAccount, contact: ContactEntry, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            messagingRepo.openOrCreateDirectChat(account, contact.contactUid, contact.username, contact.displayName)
                .onSuccess { convId -> onOpened(convId) }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun createGroup(
        account: UserAccount,
        title: String,
        description: String,
        members: List<ContactEntry>,
        colorHex: String,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _busyMessage.value = true
            messagingRepo.createGroupChat(account, title, description, members, colorHex)
                .onSuccess { convId ->
                    _actionBanner.value = "Encrypted group \"$title\" created"
                    onCreated(convId)
                }
                .onFailure { _actionError.value = it.localizedMessage }
            _busyMessage.value = false
        }
    }

    fun sendMessage(
        account: UserAccount,
        conversation: Conversation,
        text: String,
        kind: String = "text",
        replyPreview: String? = null,
        replyToId: String? = null,
        attachmentName: String? = null,
        attachmentMeta: String? = null,
        mediaThumb: String? = null,
        voiceDurationSec: Int? = null
    ) {
        viewModelScope.launch {
            messagingRepo.sendEncryptedMessage(
                sender = account,
                conversation = conversation,
                text = text,
                messageKind = kind,
                replyPreview = replyPreview,
                replyToId = replyToId,
                attachmentName = attachmentName,
                attachmentMeta = attachmentMeta,
                mediaThumb = mediaThumb,
                voiceDurationSec = voiceDurationSec
            ).onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun editMessage(conversation: Conversation, message: EncryptedMessage, newText: String) {
        viewModelScope.launch {
            messagingRepo.editEncryptedMessage(conversation, message, newText)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun deleteMessage(conversationId: String, messageId: String) {
        viewModelScope.launch {
            messagingRepo.deleteMessageForEveryone(conversationId, messageId)
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun toggleReaction(conversationId: String, message: EncryptedMessage, emoji: String) {
        viewModelScope.launch {
            messagingRepo.toggleReaction(conversationId, message, emoji)
        }
    }

    fun togglePinMessage(conversationId: String, message: EncryptedMessage) {
        viewModelScope.launch {
            messagingRepo.togglePinMessage(conversationId, message)
        }
    }

    fun markMessagesRead(conversationId: String, messages: List<EncryptedMessage>, sendReadReceipt: Boolean) {
        viewModelScope.launch {
            messagingRepo.markMessagesDeliveredAndRead(conversationId, messages, sendReadReceipt)
        }
    }

    fun toggleArchive(conversation: Conversation) {
        viewModelScope.launch {
            messagingRepo.toggleArchiveConversation(conversation)
                .onSuccess { _actionBanner.value = "Updated archive status" }
        }
    }

    fun toggleMute(conversation: Conversation) {
        viewModelScope.launch {
            messagingRepo.toggleMuteConversation(conversation)
                .onSuccess { _actionBanner.value = "Updated mute setting" }
        }
    }

    fun updateGroupDetails(conversationId: String, title: String, description: String, disappearingSeconds: Long) {
        viewModelScope.launch {
            messagingRepo.updateGroupDetails(conversationId, title, description, disappearingSeconds)
                .onSuccess { _actionBanner.value = "Group settings updated" }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun addGroupMember(conversation: Conversation, profile: PublicProfile) {
        viewModelScope.launch {
            messagingRepo.addGroupMember(conversation, profile)
                .onSuccess { _actionBanner.value = "Added @${profile.username}" }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun removeOrLeaveGroup(conversation: Conversation, targetUid: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            messagingRepo.removeOrLeaveGroup(conversation, targetUid)
                .onSuccess { onDone() }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun toggleGroupAdmin(conversation: Conversation, targetUid: String) {
        viewModelScope.launch {
            messagingRepo.toggleGroupAdmin(conversation, targetUid)
        }
    }

    fun deleteGroup(conversationId: String, onDone: () -> Unit) {
        viewModelScope.launch {
            messagingRepo.deleteGroup(conversationId)
                .onSuccess { onDone() }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun blockUser(profile: PublicProfile, reason: String = "Blocked by user") {
        viewModelScope.launch {
            messagingRepo.blockUser(profile, reason)
                .onSuccess { _actionBanner.value = "@${profile.username} blocked" }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun unblockUser(blockedUid: String) {
        viewModelScope.launch {
            messagingRepo.unblockUser(blockedUid)
                .onSuccess { _actionBanner.value = "User unblocked" }
        }
    }

    fun reportUser(profile: PublicProfile, reason: String, details: String) {
        viewModelScope.launch {
            messagingRepo.reportUser(profile, reason, details)
                .onSuccess { _actionBanner.value = "Safety report submitted" }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun verifySafetyNumber(contactUid: String, verified: Boolean) {
        viewModelScope.launch {
            messagingRepo.verifyContactSafetyNumber(contactUid, verified)
                .onSuccess { _actionBanner.value = if (verified) "Safety number marked verified" else "Verification cleared" }
        }
    }

    fun revokeDevice(deviceId: String) {
        viewModelScope.launch {
            messagingRepo.revokeDeviceSession(deviceId)
                .onSuccess { _actionBanner.value = "Device session revoked" }
        }
    }

    fun postStatus(
        account: UserAccount,
        audienceUids: List<String>,
        statusType: String,
        textContent: String,
        mediaThumb: String? = null,
        backgroundHex: String = "#7957FF"
    ) {
        viewModelScope.launch {
            socialCallRepo.postStatus(account, audienceUids, statusType, textContent, mediaThumb, backgroundHex)
                .onSuccess { _actionBanner.value = "24-hour status posted" }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun markStatusViewed(status: StatusUpdate) {
        viewModelScope.launch { socialCallRepo.markStatusViewed(status) }
    }

    fun reactToStatus(status: StatusUpdate, emoji: String) {
        viewModelScope.launch { socialCallRepo.reactToStatus(status, emoji) }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            socialCallRepo.deleteStatus(statusId)
                .onSuccess { _actionBanner.value = "Status deleted" }
        }
    }

    fun startCall(
        caller: UserAccount,
        participantUids: List<String>,
        callType: String,
        onStarted: (CallSession) -> Unit
    ) {
        viewModelScope.launch {
            socialCallRepo.startCallSession(caller, participantUids, callType)
                .onSuccess { session ->
                    _startedCallSession.value = session
                    onStarted(session)
                }
                .onFailure { _actionError.value = it.localizedMessage }
        }
    }

    fun clearStartedCallSession() {
        _startedCallSession.value = null
    }

    fun acceptCall(callId: String) {
        viewModelScope.launch { socialCallRepo.updateCallStatus(callId, "connected") }
    }

    fun acknowledgeIncomingCall(session: CallSession) {
        viewModelScope.launch { socialCallRepo.acknowledgeIncomingCall(session) }
    }

    fun sendCallOffer(callId: String, sdp: String) {
        viewModelScope.launch { socialCallRepo.updateCallSdpOffer(callId, sdp) }
    }

    fun sendCallAnswer(callId: String, sdp: String) {
        viewModelScope.launch { socialCallRepo.updateCallSdpAnswer(callId, sdp) }
    }

    fun sendIceCandidate(callId: String, sdpMid: String, sdpMLineIndex: Int, candidate: String) {
        viewModelScope.launch { socialCallRepo.addIceCandidate(callId, sdpMid, sdpMLineIndex, candidate) }
    }

    fun observeIceCandidates(callId: String): Flow<List<IceCandidateRecord>> =
        socialCallRepo.observeIceCandidates(callId)

    fun observePeerProfile(peerUid: String): Flow<PublicProfile?> =
        accountRepo.observePublicProfile(peerUid)

    fun endOrDeclineCall(
        session: CallSession,
        peerUsername: String,
        peerDisplayName: String,
        decline: Boolean,
        durationSeconds: Long,
        missed: Boolean = false
    ) {
        viewModelScope.launch {
            val status = when {
                missed -> "missed"
                decline -> "declined"
                else -> "ended"
            }
            socialCallRepo.updateCallStatus(session.id, status)
            val peerUid = session.participantUids.firstOrNull { it != currentUserId } ?: session.callerId
            val direction = when {
                missed -> "missed"
                session.callerId == currentUserId -> "outgoing"
                decline -> "missed"
                else -> "incoming"
            }
            socialCallRepo.logCallHistory(
                peerUid = peerUid,
                peerUsername = peerUsername,
                peerDisplayName = peerDisplayName,
                callType = session.callType,
                direction = direction,
                status = if (missed) "missed" else if (decline) "declined" else "completed",
                durationSeconds = durationSeconds
            )
        }
    }

    fun toggleCallMute(session: CallSession) {
        viewModelScope.launch { socialCallRepo.toggleCallMedia(session, muteToggle = true) }
    }

    fun toggleCallCamera(session: CallSession) {
        viewModelScope.launch { socialCallRepo.toggleCallMedia(session, cameraToggle = true) }
    }

    fun deleteFullAccount(
        context: Context,
        credentialManager: CredentialManager,
        account: UserAccount,
        onDeleted: () -> Unit
    ) {
        viewModelScope.launch {
            _busyMessage.value = true
            val firstTry = accountRepo.deleteAccount(account)
            if (firstTry.isSuccess) {
                _busyMessage.value = false
                onDeleted()
                return@launch
            }
            val reauth = reauthenticateGoogleCredential(context, credentialManager)
            if (reauth.isSuccess) {
                accountRepo.deleteAccount(account)
                    .onSuccess { onDeleted() }
                    .onFailure { _actionError.value = it.localizedMessage ?: "Account deletion failed" }
            } else {
                _actionError.value = reauth.exceptionOrNull()?.localizedMessage ?: "Google re-verification required to delete account"
            }
            _busyMessage.value = false
        }
    }

    private companion object {
        const val TAG = "MainViewModel"
    }
}

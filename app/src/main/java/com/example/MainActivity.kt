package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.calls.NetworkAndPresenceMonitor
import com.example.data.crypto.CryptoManager
import com.example.data.repository.AccountRepository
import com.example.data.repository.MessagingRepository
import com.example.data.repository.SocialAndCallRepository
import com.example.data.repository.attemptAutoSignIn
import com.example.data.repository.signOut
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.OnboardingFlowScreen
import com.example.ui.auth.SplashScreen
import com.example.ui.calls.CallSessionScreen
import com.example.ui.calls.IncomingCallOverlay
import com.example.ui.chat.ChatDetailScreen
import com.example.ui.contacts.ContactsDiscoveryScreen
import com.example.ui.dashboard.HomeDashboardScreen
import com.example.ui.dashboard.MainViewModel
import com.example.ui.dashboard.UiState
import com.example.ui.settings.SettingsSubPage
import com.example.ui.settings.SettingsSubPageScreen
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.GlassBackground
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassCyan
import com.example.ui.theme.GlassPrimaryButton
import com.example.ui.theme.GlassTextField
import com.example.ui.theme.PrivateConnectTheme
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PrivateConnectTheme {
                PrivateConnectRoot()
            }
        }
    }
}

@Composable
private fun PrivateConnectRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var splashDone by remember { mutableStateOf(false) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope
        )
    }

    if (!splashDone) {
        SplashScreen(onFinished = { splashDone = true })
        return
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedPrivateConnectApp(
                currentUserId = uid,
                onSignOut = {
                    signOut(credentialManager, scope) {
                        currentUser = null
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedPrivateConnectApp(
    currentUserId: String,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                val crypto = CryptoManager(app)
                val networkMonitor = NetworkAndPresenceMonitor(app)
                MainViewModel(
                    currentUserId = currentUserId,
                    accountRepo = AccountRepository(db, crypto, app),
                    messagingRepo = MessagingRepository(db, crypto),
                    socialCallRepo = SocialAndCallRepository(db),
                    cryptoManager = crypto,
                    networkMonitor = networkMonitor
                )
            }
        }
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.startPresenceHeartbeat()
                Lifecycle.Event.ON_STOP -> viewModel.stopPresenceHeartbeat()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val accountState by viewModel.accountState.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val appUnlocked by viewModel.appUnlocked.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()
    val actionBanner by viewModel.actionBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionError, actionBanner) {
        val msg = actionError ?: actionBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        when (val accState = accountState) {
            is UiState.Loading -> {
                GlassBackground {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = GlassCyan)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Securing session & E2EE keys...", color = TextSecondary)
                        }
                    }
                }
            }
            is UiState.Error -> {
                GlassBackground {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        GlassCard(cornerRadius = 22.dp) {
                            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Account Load Error", style = MaterialTheme.typography.titleLarge, color = CrimsonDanger)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(accState.message, color = TextSecondary)
                                Spacer(modifier = Modifier.height(16.dp))
                                GlassPrimaryButton(text = "Sign Out & Retry", onClick = onSignOut)
                            }
                        }
                    }
                }
            }
            is UiState.Success -> {
                val account = accState.data
                if (account == null) {
                    GlassBackground {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = GlassCyan)
                        }
                    }
                } else if (!account.onboardingCompleted || account.username.isBlank()) {
                    OnboardingFlowScreen(
                        account = account,
                        isSaving = isBusy,
                        errorMessage = actionError,
                        onCheckUsername = { viewModel.checkUsername(it) },
                        onCompleteProfile = { username, displayName, bio, thumb, hex ->
                            viewModel.completeOnboarding(account, username, displayName, bio, thumb, hex)
                        },
                        onSignOut = onSignOut
                    )
                } else if (localPrefs.appLockPinHash != null && !appUnlocked) {
                    AppLockGateScreen(
                        onUnlock = { pin -> viewModel.unlockApp(pin) },
                        onSignOut = onSignOut
                    )
                } else {
                    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
                    val contactsState by viewModel.contactsState.collectAsStateWithLifecycle()
                    val blockedState by viewModel.blockedState.collectAsStateWithLifecycle()
                    val devicesState by viewModel.devicesState.collectAsStateWithLifecycle()
                    val incomingReqState by viewModel.incomingRequestsState.collectAsStateWithLifecycle()
                    val outgoingReqState by viewModel.outgoingRequestsState.collectAsStateWithLifecycle()
                    val statusesState by viewModel.statusesState.collectAsStateWithLifecycle()
                    val callSessionsState by viewModel.callSessionsState.collectAsStateWithLifecycle()
                    val callHistoryState by viewModel.callHistoryState.collectAsStateWithLifecycle()
                    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
                    val startedCallSession by viewModel.startedCallSession.collectAsStateWithLifecycle()
                    val isDeviceOnline by viewModel.isDeviceOnline.collectAsStateWithLifecycle()

                    val conversations = (conversationsState as? UiState.Success)?.data ?: emptyList()
                    val contacts = (contactsState as? UiState.Success)?.data ?: emptyList()
                    val blocked = (blockedState as? UiState.Success)?.data ?: emptyList()
                    val devices = (devicesState as? UiState.Success)?.data ?: emptyList()
                    val incomingReqs = (incomingReqState as? UiState.Success)?.data ?: emptyList()
                    val outgoingReqs = (outgoingReqState as? UiState.Success)?.data ?: emptyList()
                    val statuses = (statusesState as? UiState.Success)?.data ?: emptyList()
                    val callSessions = (callSessionsState as? UiState.Success)?.data ?: emptyList()
                    val callHistory = (callHistoryState as? UiState.Success)?.data ?: emptyList()

                    val navController = rememberNavController()
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = navBackStackEntry?.destination?.route

                    val incomingCallForOverlay = remember(callSessions, account.userId, currentRoute) {
                        if (currentRoute?.startsWith("call/") == true) null
                        else callSessions.firstOrNull {
                            it.callerId != account.userId &&
                                (it.status == "ringing" || it.status == "calling")
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(navController = navController, startDestination = "dashboard") {
                        composable("dashboard") {
                            HomeDashboardScreen(
                                account = account,
                                localPrefs = localPrefs,
                                conversations = conversations,
                                contacts = contacts,
                                incomingRequests = incomingReqs,
                                statuses = statuses,
                                callHistory = callHistory,
                                activeCallSessions = callSessions,
                                isDeviceOnline = isDeviceOnline,
                                onOpenChat = { convId ->
                                    viewModel.selectConversation(convId)
                                    navController.navigate("chat/$convId")
                                },
                                onOpenContactsDiscovery = { navController.navigate("contacts") },
                                onCreateGroup = { title, desc, members, hex ->
                                    viewModel.createGroup(account, title, desc, members, hex) { convId ->
                                        viewModel.selectConversation(convId)
                                        navController.navigate("chat/$convId")
                                    }
                                },
                                onPostStatus = { audience, type, text, thumb, hex ->
                                    viewModel.postStatus(account, audience, type, text, thumb, hex)
                                },
                                onViewStatus = { viewModel.markStatusViewed(it) },
                                onReactStatus = { st, emoji -> viewModel.reactToStatus(st, emoji) },
                                onDeleteStatus = { viewModel.deleteStatus(it) },
                                onStartCallWithContact = { contact, callType ->
                                    viewModel.startCall(account, listOf(contact.contactUid), callType) { session ->
                                        navController.navigate("call/${session.id}")
                                    }
                                },
                                onOpenCallSession = { callId -> navController.navigate("call/$callId") },
                                onOpenSettingsSubPage = { sub -> navController.navigate("settings/${sub.name}") },
                                onLockApp = { viewModel.lockAppNow() },
                                onSignOut = onSignOut
                            )
                        }

                        composable("contacts") {
                            ContactsDiscoveryScreen(
                                account = account,
                                contacts = contacts,
                                incomingRequests = incomingReqs,
                                outgoingRequests = outgoingReqs,
                                cryptoManager = viewModel.cryptoManager,
                                onSearchUser = { viewModel.searchUser(it) },
                                onSendChatRequest = { peer -> viewModel.sendChatRequest(account, peer) },
                                onStartDirectChat = { peer ->
                                    viewModel.startDirectChat(account, peer) { convId ->
                                        viewModel.selectConversation(convId)
                                        navController.navigate("chat/$convId")
                                    }
                                },
                                onOpenContactChat = { contact ->
                                    viewModel.openContactChat(account, contact) { convId ->
                                        viewModel.selectConversation(convId)
                                        navController.navigate("chat/$convId")
                                    }
                                },
                                onRespondRequest = { req, accept ->
                                    viewModel.respondToRequest(account, req, accept) { convId ->
                                        viewModel.selectConversation(convId)
                                        navController.navigate("chat/$convId")
                                    }
                                },
                                onVerifyContact = { uid, verified -> viewModel.verifySafetyNumber(uid, verified) },
                                onBlockUser = { viewModel.blockUser(it) },
                                onReportUser = { p, r, d -> viewModel.reportUser(p, r, d) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = "chat/{conversationId}",
                            arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                        ) { entry ->
                            val convId = entry.arguments?.getString("conversationId") ?: ""
                            LaunchedEffect(convId) { viewModel.selectConversation(convId) }
                            val conv = conversations.firstOrNull { it.id == convId }
                            if (conv != null) {
                                ChatDetailScreen(
                                    account = account,
                                    conversation = conv,
                                    allConversations = conversations,
                                    contacts = contacts,
                                    messagesState = activeMessagesState,
                                    onSendMessage = { text, kind, replyPrev, replyId, attName, attMeta, thumb, dur ->
                                        viewModel.sendMessage(
                                            account, conv, text, kind, replyPrev, replyId, attName, attMeta, thumb, dur
                                        )
                                    },
                                    onEditMessage = { msg, newText -> viewModel.editMessage(conv, msg, newText) },
                                    onDeleteMessage = { msgId -> viewModel.deleteMessage(conv.id, msgId) },
                                    onToggleReaction = { msg, emoji -> viewModel.toggleReaction(conv.id, msg, emoji) },
                                    onTogglePin = { msg -> viewModel.togglePinMessage(conv.id, msg) },
                                    onMarkRead = { msgs -> viewModel.markMessagesRead(conv.id, msgs, account.readReceiptsEnabled) },
                                    onForwardMessage = { dest, msg ->
                                        viewModel.sendMessage(account, dest, "Forwarded: ${msg.text}", msg.raw.messageKind)
                                    },
                                    onStartCall = { callType ->
                                        val others = conv.memberUids.filter { it != account.userId }
                                        if (others.isNotEmpty()) {
                                            viewModel.startCall(account, others, callType) { session ->
                                                navController.navigate("call/${session.id}")
                                            }
                                        }
                                    },
                                    onToggleArchive = { viewModel.toggleArchive(conv) },
                                    onToggleMute = { viewModel.toggleMute(conv) },
                                    onUpdateGroup = { t, d, sec -> viewModel.updateGroupDetails(conv.id, t, d, sec) },
                                    onAddGroupMember = { contact ->
                                        viewModel.addGroupMember(
                                            conv,
                                            com.example.data.model.PublicProfile(
                                                userId = contact.contactUid,
                                                username = contact.username,
                                                displayName = contact.displayName,
                                                privateId = contact.privateId
                                            )
                                        )
                                    },
                                    onToggleGroupAdmin = { target -> viewModel.toggleGroupAdmin(conv, target) },
                                    onRemoveGroupMember = { target -> viewModel.removeOrLeaveGroup(conv, target) },
                                    onLeaveGroup = {
                                        viewModel.removeOrLeaveGroup(conv, account.userId) {
                                            navController.popBackStack()
                                        }
                                    },
                                    onDeleteGroup = {
                                        viewModel.deleteGroup(conv.id) { navController.popBackStack() }
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            } else {
                                GlassBackground {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = GlassCyan)
                                    }
                                }
                            }
                        }

                        composable(
                            route = "settings/{subPage}",
                            arguments = listOf(navArgument("subPage") { type = NavType.StringType })
                        ) { entry ->
                            val raw = entry.arguments?.getString("subPage") ?: SettingsSubPage.ACCOUNT.name
                            val subPage = SettingsSubPage.entries.firstOrNull { it.name == raw } ?: SettingsSubPage.ACCOUNT
                            SettingsSubPageScreen(
                                subPage = subPage,
                                account = account,
                                localPrefs = localPrefs,
                                devices = devices,
                                blocked = blocked,
                                archivedChats = conversations.filter { account.userId in it.archivedBy },
                                onUpdateProfile = { dn, bio, thumb, hex ->
                                    viewModel.updateProfile(account, dn, bio, thumb, hex)
                                },
                                onUpdatePrivacy = { map, banner -> viewModel.updatePrivacy(map, banner) },
                                onSetAppLockPin = { pin -> viewModel.setAppLockPin(pin) },
                                onRotateKey = { viewModel.rotateIdentityKey() },
                                onRevokeDevice = { devId -> viewModel.revokeDevice(devId) },
                                onUpdateNotifPrefs = { hp, ca, ga, sa ->
                                    viewModel.updateNotificationPrefs(hp, ca, ga, sa)
                                },
                                onUnarchiveChat = { conv -> viewModel.toggleArchive(conv) },
                                onOpenChat = { convId ->
                                    viewModel.selectConversation(convId)
                                    navController.navigate("chat/$convId")
                                },
                                onUnblock = { uid -> viewModel.unblockUser(uid) },
                                onSignOut = onSignOut,
                                onDeleteAccount = {
                                    viewModel.deleteFullAccount(context, credentialManager, account) {
                                        onSignOut()
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = "call/{callId}",
                            arguments = listOf(navArgument("callId") { type = NavType.StringType })
                        ) { entry ->
                            val callId = entry.arguments?.getString("callId") ?: ""
                            val session = callSessions.firstOrNull { it.id == callId }
                                ?: startedCallSession?.takeIf { it.id == callId }
                            if (session == null) {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                            } else {
                                val peerUid = session.participantUids.firstOrNull { it != account.userId } ?: session.callerId
                                val peerContact = contacts.firstOrNull { it.contactUid == peerUid }
                                val peerProfileFlow = remember(peerUid) { viewModel.observePeerProfile(peerUid) }
                                val peerProfile by peerProfileFlow.collectAsStateWithLifecycle(initialValue = null)
                                val iceCandidatesFlow = remember(session.id) { viewModel.observeIceCandidates(session.id) }
                                CallSessionScreen(
                                    account = account,
                                    session = session,
                                    peerDisplayName = peerProfile?.displayName ?: peerContact?.displayName ?: session.callerDisplayName,
                                    peerUsername = peerProfile?.username ?: peerContact?.username ?: session.callerUsername,
                                    peerProfile = peerProfile,
                                    isDeviceOnline = isDeviceOnline,
                                    iceCandidatesFlow = iceCandidatesFlow,
                                    onAccept = { viewModel.acceptCall(session.id) },
                                    onSendOffer = { sdp -> viewModel.sendCallOffer(session.id, sdp) },
                                    onSendAnswer = { sdp -> viewModel.sendCallAnswer(session.id, sdp) },
                                    onSendIceCandidate = { mid, idx, cand ->
                                        viewModel.sendIceCandidate(session.id, mid, idx, cand)
                                    },
                                    onToggleMute = { viewModel.toggleCallMute(session) },
                                    onToggleCamera = { viewModel.toggleCallCamera(session) },
                                    onEndCall = { decline, elapsed, missed ->
                                        viewModel.clearStartedCallSession()
                                        viewModel.endOrDeclineCall(
                                            session = session,
                                            peerUsername = peerProfile?.username ?: peerContact?.username ?: session.callerUsername,
                                            peerDisplayName = peerProfile?.displayName ?: peerContact?.displayName ?: session.callerDisplayName,
                                            decline = decline,
                                            durationSeconds = elapsed,
                                            missed = missed
                                        )
                                        navController.popBackStack()
                                    }
                                )
                            }
                        }
                    }

                    // Global Full-Screen Glass Incoming Call Overlay (pops up on any screen!)
                    incomingCallForOverlay?.let { incoming ->
                        IncomingCallOverlay(
                            session = incoming,
                            onAccept = {
                                viewModel.acceptCall(incoming.id)
                                navController.navigate("call/${incoming.id}")
                            },
                            onDecline = {
                                viewModel.endOrDeclineCall(
                                    session = incoming,
                                    peerUsername = incoming.callerUsername,
                                    peerDisplayName = incoming.callerDisplayName,
                                    decline = true,
                                    durationSeconds = 0L,
                                    missed = false
                                )
                            }
                        )
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppLockGateScreen(
    onUnlock: (String) -> Boolean,
    onSignOut: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var wrongPin by remember { mutableStateOf(false) }

    GlassBackground {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            GlassCard(
                modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
                cornerRadius = 26.dp,
                highlightBorder = true
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = GlassCyan, modifier = Modifier.size(40.dp))
                    Text("PrivateConnect Locked", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text("Enter your App Lock PIN to decrypt chats.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    GlassTextField(
                        value = pin,
                        onValueChange = {
                            pin = it.filter(Char::isDigit).take(6)
                            wrongPin = false
                        },
                        label = "App Lock PIN",
                        isError = wrongPin,
                        supportingText = if (wrongPin) "Incorrect PIN" else null,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    GlassPrimaryButton(
                        text = "Unlock",
                        enabled = pin.length >= 4,
                        onClick = {
                            if (!onUnlock(pin)) wrongPin = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

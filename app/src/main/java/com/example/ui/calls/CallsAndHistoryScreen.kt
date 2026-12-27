package com.example.ui.calls

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.calls.CallAudioAndHaptics
import com.example.data.calls.WebRtcCallManager
import com.example.data.model.CallRecord
import com.example.data.model.CallSession
import com.example.data.model.ContactEntry
import com.example.data.model.IceCandidateRecord
import com.example.data.model.PublicProfile
import com.example.data.model.UserAccount
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSecure
import com.example.ui.theme.GlassBackground
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassCircleButton
import com.example.ui.theme.GlassCyan
import com.example.ui.theme.GlassPillBadge
import com.example.ui.theme.GlassPrimaryButton
import com.example.ui.theme.GlassPurple
import com.example.ui.theme.MidnightPrimary
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UserAvatar
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun CallsTabContent(
    contacts: List<ContactEntry>,
    callHistory: List<CallRecord>,
    isDeviceOnline: Boolean,
    onStartCallWithContact: (ContactEntry, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(cornerRadius = 22.dp, highlightBorder = true) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Encrypted Calling",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isDeviceOnline) {
                                "WebRTC HD audio/video ready • Ringing when peer net ON"
                            } else {
                                "Your internet is OFF • Reconnect to ring contacts"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    GlassPillBadge(
                        text = if (isDeviceOnline) "Online" else "Offline",
                        accentColor = if (isDeviceOnline) EmeraldSecure else AmberWarn,
                        icon = if (isDeviceOnline) Icons.Filled.Wifi else Icons.Filled.WifiOff
                    )
                }
            }
        }

        if (contacts.isNotEmpty()) {
            item {
                Text("Quick Call", style = MaterialTheme.typography.labelLarge, color = GlassCyan)
            }
            item {
                GlassCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        contacts.take(6).forEach { contact ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0x0DFFFFFF))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    displayName = contact.displayName,
                                    avatarColorHex = contact.avatarColorHex,
                                    avatarThumbB64 = contact.avatarThumb,
                                    size = 44.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(contact.displayName, color = TextPrimary, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                    Text("@${contact.username}", color = GlassCyan, style = MaterialTheme.typography.labelSmall)
                                }
                                GlassCircleButton(
                                    icon = Icons.Filled.Call,
                                    contentDescription = "Audio Call",
                                    size = 48.dp,
                                    tint = EmeraldSecure,
                                    borderColor = EmeraldSecure.copy(alpha = 0.45f),
                                    containerBrush = Brush.linearGradient(
                                        listOf(EmeraldSecure.copy(alpha = 0.22f), Color.White.copy(alpha = 0.06f))
                                    ),
                                    onClick = { onStartCallWithContact(contact, "audio") }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                GlassCircleButton(
                                    icon = Icons.Filled.Videocam,
                                    contentDescription = "Video Call",
                                    size = 48.dp,
                                    tint = GlassCyan,
                                    borderColor = GlassCyan.copy(alpha = 0.45f),
                                    containerBrush = Brush.linearGradient(
                                        listOf(GlassCyan.copy(alpha = 0.22f), GlassPurple.copy(alpha = 0.12f))
                                    ),
                                    onClick = { onStartCallWithContact(contact, "video") }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Recent Calls (${callHistory.size})", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        }

        if (callHistory.isEmpty()) {
            item {
                GlassCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(GlassPurple.copy(alpha = 0.22f))
                                .border(1.dp, GlassCyan.copy(alpha = 0.4f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, tint = GlassCyan, modifier = Modifier.size(26.dp))
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("No calls yet", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Start an encrypted voice or video call with any @username contact without sharing phone numbers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(callHistory, key = { it.id }) { rec ->
                val dateStr = remember(rec.createdAt) {
                    rec.createdAt?.toDate()?.let {
                        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(it)
                    } ?: ""
                }
                val isMissed = rec.direction == "missed" || rec.status == "missed"
                val matchedContact = remember(contacts, rec.peerUid) {
                    contacts.firstOrNull { it.contactUid == rec.peerUid }
                        ?: ContactEntry(
                            contactUid = rec.peerUid,
                            username = rec.peerUsername,
                            displayName = rec.peerDisplayName
                        )
                }

                GlassCard(cornerRadius = 20.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(rec.peerDisplayName, "#7957FF", size = 46.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                rec.peerDisplayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isMissed) CrimsonDanger else TextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = when (rec.direction) {
                                        "missed" -> Icons.AutoMirrored.Filled.CallMissed
                                        "incoming" -> Icons.AutoMirrored.Filled.CallReceived
                                        else -> Icons.AutoMirrored.Filled.CallMade
                                    },
                                    contentDescription = null,
                                    tint = if (isMissed) CrimsonDanger else EmeraldSecure,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "@${rec.peerUsername} • ${if (rec.durationSeconds > 0) "${rec.durationSeconds}s" else rec.status.replaceFirstChar { it.uppercase() }} • $dateStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        GlassCircleButton(
                            icon = if (rec.callType.contains("video")) Icons.Filled.Videocam else Icons.Filled.Call,
                            contentDescription = "Call back",
                            size = 48.dp,
                            tint = GlassCyan,
                            onClick = { onStartCallWithContact(matchedContact, rec.callType) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-screen Glass Incoming Call overlay shown globally when an incoming call arrives
 * (status == "ringing" or "calling"). Plays real device ringtone + vibration.
 */
@Composable
fun IncomingCallOverlay(
    session: CallSession,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val context = LocalContext.current
    val audio = remember(context) { CallAudioAndHaptics(context) }

    DisposableEffect(session.id) {
        audio.startIncomingRingtone()
        onDispose { audio.stopTones() }
    }

    val isVideo = session.callType.contains("video")

    GlassBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(modifier = Modifier.height(20.dp))
                    GlassPillBadge(
                        text = if (isVideo) "Incoming Video Call • Ringing" else "Incoming Voice Call • Ringing",
                        accentColor = EmeraldSecure,
                        icon = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassPillBadge(
                        text = "End-to-End Encrypted",
                        accentColor = GlassCyan,
                        icon = Icons.Filled.Lock
                    )
                }

                // Glowing Glass Avatar with fast ringing waves
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(260.dp)
                ) {
                    PulsingGlassWaves(
                        color = EmeraldSecure,
                        secondaryColor = GlassCyan,
                        durationMs = 1500
                    )
                    GlassCard(
                        cornerRadius = 999.dp,
                        highlightBorder = true,
                        modifier = Modifier.size(144.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            UserAvatar(
                                displayName = session.callerDisplayName,
                                avatarColorHex = "#7957FF",
                                size = 122.dp,
                                isOnline = true
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = session.callerDisplayName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "@${session.callerUsername}",
                        style = MaterialTheme.typography.titleMedium,
                        color = GlassCyan
                    )
                    Spacer(modifier = Modifier.height(36.dp))

                    GlassCard(
                        cornerRadius = 36.dp,
                        highlightBorder = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp, horizontal = 24.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LabeledCallCircle(
                                icon = Icons.Filled.CallEnd,
                                label = "Decline",
                                bgBrush = Brush.linearGradient(listOf(CrimsonDanger, Color(0xFFB91C45))),
                                onClick = {
                                    audio.stopTones()
                                    onDecline()
                                }
                            )
                            LabeledCallCircle(
                                icon = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                                label = "Accept",
                                bgBrush = Brush.linearGradient(listOf(EmeraldSecure, Color(0xFF0FA87A))),
                                onClick = {
                                    audio.stopTones()
                                    onAccept()
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
fun CallSessionScreen(
    account: UserAccount,
    session: CallSession,
    peerDisplayName: String,
    peerUsername: String,
    peerProfile: PublicProfile?,
    isDeviceOnline: Boolean,
    iceCandidatesFlow: Flow<List<IceCandidateRecord>>,
    onAccept: () -> Unit,
    onSendOffer: (String) -> Unit,
    onSendAnswer: (String) -> Unit,
    onSendIceCandidate: (sdpMid: String, sdpMLineIndex: Int, candidate: String) -> Unit,
    onToggleMute: () -> Unit,
    onToggleCamera: () -> Unit,
    onEndCall: (decline: Boolean, elapsedSeconds: Long, missed: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isVideo = session.callType.contains("video")
    val isCaller = session.callerId == account.userId
    val isMuted = account.userId in session.mutedUids
    val isCameraOff = account.userId in session.cameraOffUids

    val audio = remember(context) { CallAudioAndHaptics(context) }

    // Permissions handling
    val requiredPermissions = remember(isVideo) {
        if (isVideo) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        else arrayOf(Manifest.permission.RECORD_AUDIO)
    }

    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequested by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        micGranted = result[Manifest.permission.RECORD_AUDIO] ?: micGranted
        cameraGranted = result[Manifest.permission.CAMERA] ?: cameraGranted
    }

    LaunchedEffect(Unit) {
        if (!permissionRequested) {
            permissionRequested = true
            val missing = requiredPermissions.any {
                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
            }
            if (missing) {
                permissionLauncher.launch(requiredPermissions)
            }
        }
    }

    var elapsedSec by remember(session.id) { mutableLongStateOf(0L) }
    var speakerOn by remember(isVideo) { mutableStateOf(isVideo) }
    var rtcInitialized by remember(session.id) { mutableStateOf(false) }
    var offerSent by remember(session.id) { mutableStateOf(false) }
    var answerSent by remember(session.id) { mutableStateOf(false) }

    val rtcManager = remember(session.id) {
        WebRtcCallManager(
            context = context,
            isVideoCall = isVideo,
            onLocalIceCandidate = { sdpMid, idx, candidate ->
                onSendIceCandidate(sdpMid, idx, candidate)
            },
            onLocalSdpReady = { type, sdp ->
                if (type == "offer") onSendOffer(sdp)
                else if (type == "answer") onSendAnswer(sdp)
            }
        )
    }

    val localVideoTrack by rtcManager.localVideoTrack.collectAsState()
    val remoteVideoTrack by rtcManager.remoteVideoTrack.collectAsState()
    val iceState by rtcManager.iceState.collectAsState()
    val mediaError by rtcManager.mediaError.collectAsState()
    val isFrontCamera by rtcManager.isFrontCamera.collectAsState()
    val iceCandidates by iceCandidatesFlow.collectAsState(initial = emptyList())

    // Enter communication audio mode & clean up WebRTC + audio on leave
    DisposableEffect(session.id) {
        audio.enterCallAudioMode(speakerOn)
        onDispose {
            audio.release()
            rtcManager.release()
        }
    }

    // Initialize WebRTC once permissions are resolved (or immediately for audio/video preview)
    LaunchedEffect(micGranted, cameraGranted, session.id) {
        if (!rtcInitialized && (micGranted || (isVideo && cameraGranted))) {
            rtcInitialized = true
            rtcManager.initialize(enableMic = micGranted, enableCamera = isVideo && cameraGranted)
        }
    }

    // Caller immediately creates & publishes WebRTC SDP Offer once ready
    LaunchedEffect(rtcInitialized, isCaller, session.id) {
        if (rtcInitialized && isCaller && !offerSent && session.offerSdp.isNullOrBlank()) {
            offerSent = true
            rtcManager.createOffer()
        }
    }

    // Caller applies remote Answer when recipient accepts
    LaunchedEffect(rtcInitialized, isCaller, session.answerSdp) {
        val ans = session.answerSdp
        if (rtcInitialized && isCaller && !ans.isNullOrBlank()) {
            rtcManager.applyRemoteAnswer(ans)
        }
    }

    // Recipient applies remote Offer & creates Answer once accepted ("connected")
    LaunchedEffect(rtcInitialized, isCaller, session.status, session.offerSdp) {
        val offer = session.offerSdp
        if (rtcInitialized && !isCaller && session.status == "connected" && !answerSent && !offer.isNullOrBlank()) {
            answerSent = true
            rtcManager.applyRemoteOfferAndCreateAnswer(offer)
        }
    }

    // Apply incoming remote ICE candidates
    LaunchedEffect(iceCandidates) {
        iceCandidates
            .filter { it.senderId != account.userId }
            .forEach { cand ->
                rtcManager.addRemoteIceCandidate(cand.sdpMid, cand.sdpMLineIndex, cand.candidate)
            }
    }

    // Keep hardware mic/camera/speaker in sync with UI toggles
    LaunchedEffect(isMuted) { rtcManager.setMicMuted(isMuted) }
    LaunchedEffect(isCameraOff) { rtcManager.setCameraEnabled(!isCameraOff) }
    LaunchedEffect(speakerOn) { audio.setSpeakerphone(speakerOn) }

    // Distinct outgoing audio feedback:
    // "calling" (peer internet OFF / no ACK yet) -> soft low pulse
    // "ringing" (peer internet ON & device ACKed) -> classic ringback tone!
    // Incoming "ringing" -> real device ringtone + vibration
    // "connected" -> stop all ringtones
    LaunchedEffect(session.status, isCaller, isDeviceOnline) {
        when {
            session.status == "connected" -> audio.stopTones()
            !isCaller && (session.status == "ringing" || session.status == "calling") -> audio.startIncomingRingtone()
            isCaller && session.status == "ringing" -> audio.startOutgoingRingback(scope)
            isCaller && session.status == "calling" -> audio.startOutgoingCallingPulse(scope)
            else -> audio.stopTones()
        }
    }

    // Live call duration timer + 45s unanswered timeout
    LaunchedEffect(session.status) {
        if (session.status == "connected") {
            while (true) {
                delay(1000)
                elapsedSec++
            }
        } else if (isCaller && (session.status == "calling" || session.status == "ringing")) {
            delay(45_000L)
            audio.playEndCallTone()
            onEndCall(false, 0L, true)
        }
    }

    val isIncomingWaiting = !isCaller && (session.status == "calling" || session.status == "ringing")
    val displayPeerName = if (isCaller) peerDisplayName else session.callerDisplayName
    val displayPeerUsername = if (isCaller) peerUsername else session.callerUsername

    val statusColor = when {
        !isDeviceOnline -> AmberWarn
        session.status == "connected" -> EmeraldSecure
        session.status == "ringing" -> GlassCyan
        session.status == "calling" -> AmberWarn
        else -> TextSecondary
    }

    val statusHeadline = when {
        !isDeviceOnline -> "Connecting..."
        session.status == "connected" -> "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60)
        session.status == "ringing" -> "Ringing..."
        session.status == "calling" -> "Calling..."
        else -> session.status.replaceFirstChar { it.uppercase() }
    }

    val statusSubtext = when {
        !isDeviceOnline -> "Your internet is OFF • Reconnect to continue"
        session.status == "connected" -> when (iceState) {
            "connected" -> "HD Encrypted • WebRTC P2P active"
            "reconnecting" -> "Network weak • Reconnecting..."
            "failed" -> "Strict NAT detected • Trying direct route"
            else -> "Establishing encrypted media stream..."
        }
        session.status == "ringing" -> if (isIncomingWaiting) {
            "Incoming encrypted ${if (isVideo) "video" else "audio"} call"
        } else {
            "Recipient internet ON • Device is ringing"
        }
        session.status == "calling" -> if (peerProfile?.onlineStatus == "offline") {
            "Recipient internet OFF • Will ring when online"
        } else {
            "Waiting for recipient's device..."
        }
        else -> ""
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Base layer: full-bleed remote video when connected, else rich GlassBackground
        val showRemoteVideo = isVideo && remoteVideoTrack != null && session.status == "connected"
        val showLocalFullPreview = isVideo && !showRemoteVideo && localVideoTrack != null && !isCameraOff

        if (showRemoteVideo) {
            WebRtcVideoView(
                track = remoteVideoTrack,
                eglContext = rtcManager.eglBase.eglBaseContext,
                mirror = false,
                modifier = Modifier.fillMaxSize()
            )
            // Soft dark glass scrim so top/bottom controls stay crystal-clear
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MidnightPrimary.copy(alpha = 0.58f),
                                Color.Transparent,
                                MidnightPrimary.copy(alpha = 0.68f)
                            )
                        )
                    )
            )
        } else if (showLocalFullPreview) {
            WebRtcVideoView(
                track = localVideoTrack,
                eglContext = rtcManager.eglBase.eglBaseContext,
                mirror = isFrontCamera,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MidnightPrimary.copy(alpha = 0.58f),
                                GlassPurple.copy(alpha = 0.14f),
                                MidnightPrimary.copy(alpha = 0.72f)
                            )
                        )
                    )
            )
        } else {
            GlassBackground { }
        }

        // Foreground Glass UI Layer
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: encrypted status pill + local PiP camera preview when remote video is active
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.align(Alignment.TopCenter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GlassPillBadge(
                        text = if (isVideo) "E2EE Video Call" else "E2EE Voice Call",
                        accentColor = EmeraldSecure,
                        icon = Icons.Filled.Lock
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassPillBadge(
                        text = statusHeadline,
                        accentColor = statusColor,
                        showDot = true
                    )
                    if (showRemoteVideo) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = displayPeerName,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Floating Glass PiP Self-View (when remote video is visible)
                if (showRemoteVideo && localVideoTrack != null && !isCameraOff) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .width(104.dp)
                            .height(142.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(
                                1.5.dp,
                                Brush.linearGradient(listOf(GlassCyan, Color.White.copy(alpha = 0.6f), GlassPurple)),
                                RoundedCornerShape(18.dp)
                            )
                    ) {
                        WebRtcVideoView(
                            track = localVideoTrack,
                            eglContext = rtcManager.eglBase.eglBaseContext,
                            mirror = isFrontCamera,
                            isOverlay = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Center hero (shown when remote video is not occupying screen)
            if (!showRemoteVideo) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(220.dp)
                    ) {
                        if (session.status == "ringing" || session.status == "calling") {
                            PulsingGlassWaves(
                                color = if (session.status == "ringing") GlassCyan else AmberWarn,
                                secondaryColor = if (session.status == "ringing") EmeraldSecure else GlassPurple,
                                durationMs = if (session.status == "ringing") 1450 else 2800
                            )
                        }
                        GlassCard(
                            cornerRadius = 999.dp,
                            highlightBorder = true,
                            modifier = Modifier.size(132.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                UserAvatar(
                                    displayName = displayPeerName,
                                    avatarColorHex = peerProfile?.avatarColorHex ?: "#7957FF",
                                    avatarThumbB64 = peerProfile?.avatarThumb,
                                    size = 112.dp,
                                    isOnline = session.status == "ringing" || session.status == "connected" ||
                                        peerProfile?.onlineStatus == "online"
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = displayPeerName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "@$displayPeerUsername",
                        style = MaterialTheme.typography.bodyLarge,
                        color = GlassCyan
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    GlassCard(cornerRadius = 16.dp) {
                        Text(
                            text = mediaError ?: statusSubtext,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (mediaError != null) AmberWarn else TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    // Show runtime permission button if denied
                    if (!micGranted || (isVideo && !cameraGranted)) {
                        Spacer(modifier = Modifier.height(12.dp))
                        GlassPrimaryButton(
                            text = if (isVideo) "Allow Mic & Camera" else "Allow Microphone",
                            onClick = { permissionLauncher.launch(requiredPermissions) }
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            // Bottom Floating Glass Control Dock
            GlassCard(
                cornerRadius = 34.dp,
                highlightBorder = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isIncomingWaiting) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp, horizontal = 24.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LabeledCallCircle(
                            icon = Icons.Filled.CallEnd,
                            label = "Decline",
                            bgBrush = Brush.linearGradient(listOf(CrimsonDanger, Color(0xFFB91C45))),
                            onClick = {
                                audio.playEndCallTone()
                                onEndCall(true, elapsedSec, false)
                            }
                        )
                        LabeledCallCircle(
                            icon = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                            label = "Accept",
                            bgBrush = Brush.linearGradient(listOf(EmeraldSecure, Color(0xFF0FA87A))),
                            onClick = {
                                audio.stopTones()
                                onAccept()
                            }
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LabeledCallCircle(
                            icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                            label = if (isMuted) "Unmute" else "Mute",
                            bgBrush = if (isMuted) {
                                Brush.linearGradient(listOf(GlassPurple, GlassPurple.copy(alpha = 0.7f)))
                            } else {
                                Brush.linearGradient(listOf(Color(0x36FFFFFF), Color(0x18FFFFFF)))
                            },
                            size = 52.dp,
                            onClick = onToggleMute
                        )
                        if (isVideo) {
                            LabeledCallCircle(
                                icon = if (isCameraOff) Icons.Filled.VideocamOff else Icons.Filled.Videocam,
                                label = if (isCameraOff) "Cam Off" else "Camera",
                                bgBrush = if (isCameraOff) {
                                    Brush.linearGradient(listOf(GlassPurple, GlassPurple.copy(alpha = 0.7f)))
                                } else {
                                    Brush.linearGradient(listOf(Color(0x36FFFFFF), Color(0x18FFFFFF)))
                                },
                                size = 52.dp,
                                onClick = onToggleCamera
                            )
                            LabeledCallCircle(
                                icon = Icons.Filled.Cameraswitch,
                                label = "Flip",
                                bgBrush = Brush.linearGradient(listOf(Color(0x36FFFFFF), Color(0x18FFFFFF))),
                                size = 52.dp,
                                onClick = { rtcManager.switchCamera() }
                            )
                        }
                        LabeledCallCircle(
                            icon = if (speakerOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            label = if (speakerOn) "Speaker" else "Earpiece",
                            bgBrush = if (speakerOn) {
                                Brush.linearGradient(listOf(GlassCyan.copy(alpha = 0.55f), GlassPurple.copy(alpha = 0.35f)))
                            } else {
                                Brush.linearGradient(listOf(Color(0x36FFFFFF), Color(0x18FFFFFF)))
                            },
                            size = 52.dp,
                            onClick = { speakerOn = !speakerOn }
                        )
                        LabeledCallCircle(
                            icon = Icons.Filled.CallEnd,
                            label = "End",
                            bgBrush = Brush.linearGradient(listOf(CrimsonDanger, Color(0xFFB91C45))),
                            size = 56.dp,
                            modifier = Modifier.testTag("end_call_button"),
                            onClick = {
                                audio.playEndCallTone()
                                onEndCall(false, elapsedSec, false)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WebRtcVideoView(
    track: VideoTrack?,
    eglContext: EglBase.Context,
    mirror: Boolean,
    isOverlay: Boolean = false,
    modifier: Modifier = Modifier
) {
    var rendererRef by remember { mutableStateOf<SurfaceViewRenderer?>(null) }

    DisposableEffect(track, rendererRef) {
        val renderer = rendererRef
        if (renderer != null && track != null) {
            runCatching { track.addSink(renderer) }
        }
        onDispose {
            if (renderer != null && track != null) {
                runCatching { track.removeSink(renderer) }
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            SurfaceViewRenderer(ctx).apply {
                init(eglContext, null)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                setZOrderMediaOverlay(isOverlay)
                setMirror(mirror)
                rendererRef = this
            }
        },
        update = { view ->
            view.setMirror(mirror)
        },
        onRelease = { view ->
            runCatching {
                track?.removeSink(view)
                view.release()
            }
        },
        modifier = modifier
    )
}

@Composable
private fun PulsingGlassWaves(
    color: Color,
    secondaryColor: Color,
    durationMs: Int
) {
    val transition = rememberInfiniteTransition(label = "call_waves")
    val p1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave1"
    )
    val p2 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMs, delayMillis = durationMs / 2, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave2"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val minR = size.minDimension * 0.28f
        val maxR = size.minDimension * 0.50f
        listOf(p1 to color, p2 to secondaryColor).forEach { (progress, c) ->
            val r = minR + (maxR - minR) * progress
            val alpha = (1f - progress).coerceIn(0f, 1f) * 0.58f
            drawCircle(
                color = c.copy(alpha = alpha),
                radius = r,
                center = center,
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = c.copy(alpha = alpha * 0.22f),
                radius = r,
                center = center
            )
        }
    }
}

@Composable
private fun LabeledCallCircle(
    icon: ImageVector,
    label: String,
    bgBrush: Brush,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 62.dp
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(bgBrush)
                .border(1.dp, Color.White.copy(alpha = 0.34f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size((size.value * 0.44f).dp.coerceIn(22.dp, 28.dp))
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary.copy(alpha = 0.9f)
        )
    }
}

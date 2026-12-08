package com.example.ui.calls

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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.CallRecord
import com.example.data.model.CallSession
import com.example.data.model.ContactEntry
import com.example.data.model.UserAccount
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSecure
import com.example.ui.theme.GlassBackground
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassCyan
import com.example.ui.theme.GlassPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UserAvatar
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun CallsTabContent(
    contacts: List<ContactEntry>,
    callHistory: List<CallRecord>,
    onStartCallWithContact: (ContactEntry, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (contacts.isNotEmpty()) {
            item {
                Text("Quick Encrypted Call", style = MaterialTheme.typography.labelLarge, color = GlassCyan)
            }
            item {
                GlassCard(cornerRadius = 20.dp) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        contacts.take(4).forEach { contact ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(contact.displayName, contact.avatarColorHex, contact.avatarThumb, size = 40.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(contact.displayName, color = TextPrimary, style = MaterialTheme.typography.bodyLarge)
                                    Text("@${contact.username}", color = GlassCyan, style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { onStartCallWithContact(contact, "audio") }) {
                                    Icon(Icons.Filled.Call, contentDescription = "Audio Call", tint = EmeraldSecure)
                                }
                                IconButton(onClick = { onStartCallWithContact(contact, "video") }) {
                                    Icon(Icons.Filled.Videocam, contentDescription = "Video Call", tint = GlassCyan)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Call History (${callHistory.size})", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        }

        if (callHistory.isEmpty()) {
            item {
                GlassCard(cornerRadius = 20.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No calls yet", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Start a voice or video call from any encrypted chat or contact without exposing phone numbers.",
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
                    rec.createdAt?.toDate()?.let { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(it) } ?: ""
                }
                GlassCard(cornerRadius = 18.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(rec.peerDisplayName, "#7957FF", size = 44.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.peerDisplayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = when (rec.direction) {
                                        "missed" -> Icons.AutoMirrored.Filled.CallMissed
                                        "incoming" -> Icons.AutoMirrored.Filled.CallReceived
                                        else -> Icons.AutoMirrored.Filled.CallMade
                                    },
                                    contentDescription = null,
                                    tint = if (rec.direction == "missed") CrimsonDanger else EmeraldSecure,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "@${rec.peerUsername} • ${rec.durationSeconds}s • $dateStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Icon(
                            imageVector = if (rec.callType.contains("video")) Icons.Filled.Videocam else Icons.Filled.Call,
                            contentDescription = null,
                            tint = GlassCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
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
    onAccept: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleCamera: () -> Unit,
    onEndCall: (decline: Boolean, elapsedSeconds: Long) -> Unit
) {
    var elapsedSec by remember(session.id) { mutableLongStateOf(0L) }
    var speakerOn by remember { mutableStateOf(session.callType.contains("video")) }
    val isMuted = account.userId in session.mutedUids
    val isCameraOff = account.userId in session.cameraOffUids
    val isIncomingRinging = session.status == "ringing" && session.callerId != account.userId

    LaunchedEffect(session.status) {
        if (session.status == "connected") {
            while (true) {
                delay(1000)
                elapsedSec++
            }
        }
    }

    GlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(EmeraldSecure.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = EmeraldSecure, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Encrypted Signaling Active", color = EmeraldSecure, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(modifier = Modifier.height(28.dp))
                UserAvatar(
                    displayName = if (session.callerId == account.userId) peerDisplayName else session.callerDisplayName,
                    avatarColorHex = "#7957FF",
                    size = 112.dp
                )
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = if (session.callerId == account.userId) peerDisplayName else session.callerDisplayName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = "@${if (session.callerId == account.userId) peerUsername else session.callerUsername}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GlassCyan
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = when (session.status) {
                        "ringing" -> if (isIncomingRinging) "Incoming ${session.callType.replace('_', ' ')} call..." else "Ringing..."
                        "connected" -> "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60)
                        else -> session.status.replaceFirstChar { it.uppercase() }
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                GlassCard(cornerRadius = 14.dp) {
                    Text(
                        text = "Live Firestore call signaling connected. P2P WebRTC media relay requires external TURN server deployment.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            if (isIncomingRinging) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CallCircleControl(
                        icon = Icons.Filled.CallEnd,
                        label = "Decline",
                        bg = CrimsonDanger,
                        onClick = { onEndCall(true, elapsedSec) }
                    )
                    CallCircleControl(
                        icon = Icons.Filled.Call,
                        label = "Accept",
                        bg = EmeraldSecure,
                        onClick = onAccept
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CallCircleControl(
                        icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        label = if (isMuted) "Unmute" else "Mute",
                        bg = if (isMuted) GlassPurple else Color(0x28FFFFFF),
                        onClick = onToggleMute
                    )
                    if (session.callType.contains("video")) {
                        CallCircleControl(
                            icon = if (isCameraOff) Icons.Filled.VideocamOff else Icons.Filled.Videocam,
                            label = if (isCameraOff) "Cam Off" else "Camera",
                            bg = if (isCameraOff) GlassPurple else Color(0x28FFFFFF),
                            onClick = onToggleCamera
                        )
                    }
                    CallCircleControl(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        label = if (speakerOn) "Speaker" else "Earpiece",
                        bg = if (speakerOn) GlassCyan.copy(alpha = 0.4f) else Color(0x28FFFFFF),
                        onClick = { speakerOn = !speakerOn }
                    )
                    CallCircleControl(
                        icon = Icons.Filled.CallEnd,
                        label = "End",
                        bg = CrimsonDanger,
                        onClick = { onEndCall(false, elapsedSec) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CallCircleControl(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    bg: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

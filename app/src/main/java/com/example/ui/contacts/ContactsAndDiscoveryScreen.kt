package com.example.ui.contacts

import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.crypto.CryptoManager
import com.example.data.model.ChatRequest
import com.example.data.model.ContactEntry
import com.example.data.model.PublicProfile
import com.example.data.model.UserAccount
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSecure
import com.example.ui.theme.GlassBackground
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassCyan
import com.example.ui.theme.GlassPrimaryButton
import com.example.ui.theme.GlassPurple
import com.example.ui.theme.GlassTextField
import com.example.ui.theme.MidnightSecondary
import com.example.ui.theme.QrMatrixView
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UserAvatar
import kotlinx.coroutines.launch

@Composable
fun ContactsDiscoveryScreen(
    account: UserAccount,
    contacts: List<ContactEntry>,
    incomingRequests: List<ChatRequest>,
    outgoingRequests: List<ChatRequest>,
    cryptoManager: CryptoManager,
    onSearchUser: suspend (String) -> Result<PublicProfile?>,
    onSendChatRequest: (PublicProfile) -> Unit,
    onStartDirectChat: (PublicProfile) -> Unit,
    onOpenContactChat: (ContactEntry) -> Unit,
    onRespondRequest: (ChatRequest, Boolean) -> Unit,
    onVerifyContact: (String, Boolean) -> Unit,
    onBlockUser: (PublicProfile) -> Unit,
    onReportUser: (PublicProfile, String, String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var searchResult by remember { mutableStateOf<PublicProfile?>(null) }
    var searchMessage by remember { mutableStateOf<String?>(null) }
    var showMyQrDialog by remember { mutableStateOf(false) }
    var inspectingProfile by remember { mutableStateOf<PublicProfile?>(null) }
    var inspectingContact by remember { mutableStateOf<ContactEntry?>(null) }

    GlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("contacts_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Contacts & Discovery", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text("Search by @username or PC-ID only", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                IconButton(onClick = { showMyQrDialog = true }, modifier = Modifier.testTag("my_qr_button")) {
                    Icon(Icons.Filled.QrCode2, contentDescription = "My QR Code", tint = GlassCyan)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    GlassCard(cornerRadius = 22.dp, highlightBorder = true) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Find People Privately", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Phone numbers and Gmail addresses are never searchable.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            GlassTextField(
                                value = query,
                                onValueChange = { query = it },
                                label = "Enter @username or PC-829451",
                                placeholder = "@khushi123 or PC-829451",
                                trailingIcon = {
                                    if (searching) {
                                        CircularProgressIndicator(Modifier.size(20.dp), color = GlassCyan, strokeWidth = 2.dp)
                                    } else {
                                        IconButton(onClick = {
                                            scope.launch {
                                                searching = true
                                                searchMessage = null
                                                searchResult = null
                                                onSearchUser(query)
                                                    .onSuccess { profile ->
                                                        searchResult = profile
                                                        if (profile == null) {
                                                            searchMessage = "No PrivateConnect user matched \"$query\"."
                                                        }
                                                    }
                                                    .onFailure { err ->
                                                        searchMessage = err.message
                                                    }
                                                searching = false
                                            }
                                        }) {
                                            Icon(Icons.Filled.Search, contentDescription = "Search", tint = GlassCyan)
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("username_search_input")
                            )
                            if (searchMessage != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(searchMessage!!, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            searchResult?.let { found ->
                                Spacer(modifier = Modifier.height(12.dp))
                                GlassCard(cornerRadius = 18.dp, backgroundColor = Color(0x2236D9FF)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UserAvatar(
                                            displayName = found.displayName,
                                            avatarColorHex = found.avatarColorHex,
                                            avatarThumbB64 = found.avatarThumb,
                                            size = 48.dp,
                                            isOnline = found.onlineStatus == "online"
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(found.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            Text("@${found.username} • ${found.privateId}", style = MaterialTheme.typography.labelSmall, color = GlassCyan)
                                        }
                                        IconButton(onClick = { onSendChatRequest(found) }) {
                                            Icon(Icons.Filled.PersonAdd, contentDescription = "Send Chat Request", tint = GlassCyan)
                                        }
                                        IconButton(onClick = { onStartDirectChat(found) }) {
                                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Message", tint = EmeraldSecure)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (incomingRequests.isNotEmpty()) {
                    item {
                        Text("Incoming Chat Requests (${incomingRequests.size})", style = MaterialTheme.typography.titleMedium, color = GlassCyan)
                    }
                    items(incomingRequests, key = { it.id }) { req ->
                        GlassCard(cornerRadius = 18.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(displayName = req.senderDisplayName, avatarColorHex = "#36D9FF", size = 44.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.senderDisplayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text("@${req.senderUsername} • ${req.senderPrivateId}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                                IconButton(onClick = { onRespondRequest(req, true) }) {
                                    Icon(Icons.Filled.Check, contentDescription = "Accept", tint = EmeraldSecure)
                                }
                                IconButton(onClick = { onRespondRequest(req, false) }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Decline", tint = CrimsonDanger)
                                }
                            }
                        }
                    }
                }

                if (outgoingRequests.isNotEmpty()) {
                    item {
                        Text("Sent Requests (${outgoingRequests.size})", style = MaterialTheme.typography.titleMedium, color = TextSecondary)
                    }
                    items(outgoingRequests, key = { it.id }) { req ->
                        GlassCard(cornerRadius = 16.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.recipientDisplayName, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                                    Text("@${req.recipientUsername} • Pending acceptance", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Connected Contacts (${contacts.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                if (contacts.isEmpty()) {
                    item {
                        GlassCard(cornerRadius = 20.dp) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("No contacts yet", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Search for a friend using their @username or PC-XXXXXX ID, or share your QR profile card.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(contacts, key = { it.contactUid }) { contact ->
                        GlassCard(
                            cornerRadius = 18.dp,
                            onClick = { onOpenContactChat(contact) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    displayName = contact.displayName,
                                    avatarColorHex = contact.avatarColorHex,
                                    avatarThumbB64 = contact.avatarThumb,
                                    size = 46.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(contact.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        if (contact.verified) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(Icons.Filled.VerifiedUser, contentDescription = "Verified", tint = EmeraldSecure, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text("@${contact.username} • ${contact.privateId}", style = MaterialTheme.typography.labelSmall, color = GlassCyan)
                                }
                                IconButton(onClick = {
                                    inspectingContact = contact
                                    inspectingProfile = PublicProfile(
                                        userId = contact.contactUid,
                                        username = contact.username,
                                        displayName = contact.displayName,
                                        privateId = contact.privateId,
                                        avatarColorHex = contact.avatarColorHex,
                                        avatarThumb = contact.avatarThumb,
                                        identityPublicKey = contact.identityPublicKey,
                                        keyFingerprint = contact.keyFingerprint
                                    )
                                }) {
                                    Icon(Icons.Filled.VerifiedUser, contentDescription = "Verify Safety Number", tint = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMyQrDialog) {
        val shareLink = "https://privateconnect.app/u/@${account.username}?id=${account.privateId}"
        AlertDialog(
            onDismissRequest = { showMyQrDialog = false },
            containerColor = MidnightSecondary,
            title = { Text("My PrivateConnect Card", color = TextPrimary) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    QrMatrixView(
                        payload = "pc://u/${account.username}/${account.privateId}",
                        modifier = Modifier.size(190.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(account.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("@${account.username} • ${account.privateId}", style = MaterialTheme.typography.labelSmall, color = GlassCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Gmail & phone number are strictly hidden.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Connect with me privately on PrivateConnect: @${account.username} (${account.privateId}) $shareLink")
                    }
                    context.startActivity(Intent.createChooser(intent, "Share PrivateConnect Profile"))
                }) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Link", color = GlassCyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMyQrDialog = false }) { Text("Close", color = TextSecondary) }
            }
        )
    }

    inspectingProfile?.let { profile ->
        UserProfileSafetyDialog(
            localAccount = account,
            peer = profile,
            isVerified = inspectingContact?.verified == true,
            cryptoManager = cryptoManager,
            onToggleVerify = { verified ->
                onVerifyContact(profile.userId, verified)
                inspectingContact = inspectingContact?.copy(verified = verified)
            },
            onBlock = {
                onBlockUser(profile)
                inspectingProfile = null
            },
            onReport = { reason ->
                onReportUser(profile, reason, "Reported from user profile card")
                inspectingProfile = null
            },
            onDismiss = { inspectingProfile = null }
        )
    }
}

@Composable
fun UserProfileSafetyDialog(
    localAccount: UserAccount,
    peer: PublicProfile,
    isVerified: Boolean,
    cryptoManager: CryptoManager,
    onToggleVerify: (Boolean) -> Unit,
    onBlock: () -> Unit,
    onReport: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var safetyNumber by remember { mutableStateOf("Computing...") }
    LaunchedEffect(localAccount.userId, peer.userId, peer.identityPublicKey) {
        safetyNumber = if (peer.identityPublicKey.isNotBlank() && localAccount.identityPublicKey.isNotBlank()) {
            cryptoManager.computeSafetyNumber(
                localUid = localAccount.userId,
                localPubB64 = localAccount.identityPublicKey,
                peerUid = peer.userId,
                peerPubB64 = peer.identityPublicKey
            )
        } else {
            "Peer key pending"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSecondary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(peer.displayName, peer.avatarColorHex, peer.avatarThumb, size = 40.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(peer.displayName, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                    Text("@${peer.username} • ${peer.privateId}", color = GlassCyan, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("60-Digit E2EE Safety Number", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x18FFFFFF))
                        .border(1.dp, EmeraldSecure.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = safetyNumber,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldSecure,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "Compare these digits with @${peer.username} to confirm end-to-end encryption integrity. Neither email nor phone number is shared.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                GlassPrimaryButton(
                    text = if (isVerified) "Verified Contact ✓ (Tap to Clear)" else "Mark Safety Number Verified",
                    onClick = { onToggleVerify(!isVerified) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onBlock, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Block, contentDescription = null, tint = CrimsonDanger, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Block", color = CrimsonDanger)
                    }
                    OutlinedButton(onClick = { onReport("Spam or abuse") }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Flag, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Report", color = TextSecondary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = GlassCyan) }
        }
    )
}

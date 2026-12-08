package com.example.ui.chat

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.data.model.DecryptedChatMessage
import com.example.data.model.EncryptedMessage
import com.example.data.model.UserAccount
import com.example.ui.dashboard.UiState
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSecure
import com.example.ui.theme.GlassBackground
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassCyan
import com.example.ui.theme.GlassPurple
import com.example.ui.theme.GlassSurfaceReceived
import com.example.ui.theme.GlassSurfaceSent
import com.example.ui.theme.MidnightSecondary
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UserAvatar
import com.example.ui.util.ImageUtils
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ChatDetailScreen(
    account: UserAccount,
    conversation: Conversation,
    allConversations: List<Conversation>,
    contacts: List<ContactEntry>,
    messagesState: UiState<List<DecryptedChatMessage>>,
    onSendMessage: (
        text: String,
        kind: String,
        replyPreview: String?,
        replyToId: String?,
        attachmentName: String?,
        attachmentMeta: String?,
        mediaThumb: String?,
        voiceDurationSec: Int?
    ) -> Unit,
    onEditMessage: (EncryptedMessage, String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onToggleReaction: (EncryptedMessage, String) -> Unit,
    onTogglePin: (EncryptedMessage) -> Unit,
    onMarkRead: (List<EncryptedMessage>) -> Unit,
    onForwardMessage: (Conversation, DecryptedChatMessage) -> Unit,
    onStartCall: (String) -> Unit,
    onToggleArchive: () -> Unit,
    onToggleMute: () -> Unit,
    onUpdateGroup: (String, String, Long) -> Unit,
    onAddGroupMember: (ContactEntry) -> Unit,
    onToggleGroupAdmin: (String) -> Unit,
    onRemoveGroupMember: (String) -> Unit,
    onLeaveGroup: () -> Unit,
    onDeleteGroup: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var messageText by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showEmojiTray by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showGroupInfo by remember { mutableStateOf(false) }
    var replyingTo by remember { mutableStateOf<DecryptedChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<DecryptedChatMessage?>(null) }
    var actionTarget by remember { mutableStateOf<DecryptedChatMessage?>(null) }
    var forwardTarget by remember { mutableStateOf<DecryptedChatMessage?>(null) }
    var recordingVoice by remember { mutableStateOf(false) }
    var voiceSeconds by remember { mutableIntStateOf(0) }

    val peerUid = remember(conversation, account.userId) {
        conversation.memberUids.firstOrNull { it != account.userId } ?: account.userId
    }
    val headerTitle = remember(conversation, account.userId) {
        if (conversation.type == "group") conversation.title.ifBlank { "Private Group" }
        else conversation.memberLabels[peerUid] ?: "@private_user"
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val thumb = ImageUtils.compressUriToBase64(context, uri, maxDim = 320, quality = 65)
            if (thumb != null) {
                onSendMessage(
                    "Encrypted photo attachment",
                    "image",
                    replyingTo?.text?.take(48),
                    replyingTo?.raw?.id,
                    "Photo.jpg",
                    "E2EE image",
                    thumb,
                    null
                )
                replyingTo = null
            }
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val (name, sizeLabel) = ImageUtils.readFileSummary(context, uri)
            onSendMessage(
                "Shared encrypted document: $name",
                "document",
                replyingTo?.text?.take(48),
                replyingTo?.raw?.id,
                name,
                sizeLabel,
                null,
                null
            )
            replyingTo = null
        }
    }

    LaunchedEffect(recordingVoice) {
        if (recordingVoice) {
            voiceSeconds = 0
            while (recordingVoice) {
                delay(1000)
                voiceSeconds++
            }
        }
    }

    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            onMarkRead(messages.map { it.raw })
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val filteredMessages = remember(messages, searchQuery, searchMode) {
        if (!searchMode || searchQuery.isBlank()) messages
        else messages.filter { it.text.contains(searchQuery, ignoreCase = true) }
    }

    val pinnedMsg = remember(messages) { messages.firstOrNull { it.raw.pinned } }

    GlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Glass Chat Header
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                cornerRadius = 20.dp,
                highlightBorder = true
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    UserAvatar(
                        displayName = headerTitle.removePrefix("@"),
                        avatarColorHex = conversation.avatarColorHex,
                        avatarThumbB64 = conversation.avatarThumb,
                        size = 40.dp,
                        isOnline = conversation.type == "direct"
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = conversation.type == "group") { showGroupInfo = true }
                    ) {
                        Text(headerTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = EmeraldSecure, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (conversation.type == "group") "${conversation.memberUids.size} members • E2EE" else "End-to-End Encrypted",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSecure
                            )
                        }
                    }
                    IconButton(onClick = { onStartCall(if (conversation.type == "group") "group_audio" else "audio") }) {
                        Icon(Icons.Filled.Call, contentDescription = "Audio Call", tint = GlassCyan)
                    }
                    IconButton(onClick = { onStartCall(if (conversation.type == "group") "group_video" else "video") }) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Video Call", tint = GlassCyan)
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Chat Options", tint = TextPrimary)
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = MidnightSecondary
                        ) {
                            DropdownMenuItem(
                                text = { Text("Search messages", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = GlassCyan) },
                                onClick = { showOverflowMenu = false; searchMode = !searchMode }
                            )
                            if (conversation.type == "group") {
                                DropdownMenuItem(
                                    text = { Text("Group info & members", color = TextPrimary) },
                                    leadingIcon = { Icon(Icons.Filled.Group, contentDescription = null, tint = GlassCyan) },
                                    onClick = { showOverflowMenu = false; showGroupInfo = true }
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (account.userId in conversation.mutedBy) "Unmute chat" else "Mute notifications",
                                        color = TextPrimary
                                    )
                                },
                                onClick = { showOverflowMenu = false; onToggleMute() }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (account.userId in conversation.archivedBy) "Unarchive chat" else "Archive chat",
                                        color = TextPrimary
                                    )
                                },
                                onClick = { showOverflowMenu = false; onToggleArchive() }
                            )
                        }
                    }
                }
            }

            if (searchMode) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search encrypted messages...", color = TextMuted) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = GlassCyan,
                            unfocusedBorderColor = GlassBorder
                        )
                    )
                    IconButton(onClick = { searchMode = false; searchQuery = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close search", tint = TextSecondary)
                    }
                }
            }

            if (pinnedMsg != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GlassPurple.copy(alpha = 0.22f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.PushPin, contentDescription = null, tint = GlassCyan, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pinned: ${pinnedMsg.text.take(64)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Messages List
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredMessages.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(top = 36.dp), contentAlignment = Alignment.Center) {
                            GlassCard(cornerRadius = 20.dp) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = EmeraldSecure, modifier = Modifier.size(28.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Zero-Knowledge Channel", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "Messages and attachments are encrypted with P-256 ECDH & AES-256-GCM before leaving your device.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(filteredMessages, key = { it.raw.id }) { msg ->
                        EncryptedMessageBubble(
                            msg = msg,
                            isMine = msg.raw.senderId == account.userId,
                            isGroup = conversation.type == "group",
                            onLongPress = { actionTarget = msg },
                            onReactQuick = { emoji -> onToggleReaction(msg.raw, emoji) }
                        )
                    }
                }
            }

            // Reply / Edit Banner
            if (replyingTo != null || editingMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(GlassCyan.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (editingMessage != null) "Editing: ${editingMessage!!.text.take(48)}"
                        else "Replying to @${replyingTo!!.raw.senderUsername}: ${replyingTo!!.text.take(44)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = GlassCyan,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            replyingTo = null
                            editingMessage = null
                            messageText = ""
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Emoji & Sticker Quick Tray
            if (showEmojiTray) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    cornerRadius = 18.dp
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            listOf("🔒", "🛡️", "✨", "💜", "🩵", "🔥", "😂", "👍").forEach { emoji ->
                                Text(
                                    text = emoji,
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { messageText += emoji }
                                        .padding(6.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            listOf("🔐 Stay Private", "⚡ Encrypted!", "👋 Hey there!").forEach { sticker ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(GlassPurple.copy(alpha = 0.25f))
                                        .clickable {
                                            onSendMessage(sticker, "sticker", null, null, null, null, null, null)
                                            showEmojiTray = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(sticker, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Glass Message Composer
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                cornerRadius = 24.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showEmojiTray = !showEmojiTray }) {
                        Icon(Icons.Filled.EmojiEmotions, contentDescription = "Emoji & Stickers", tint = GlassCyan)
                    }
                    if (recordingVoice) {
                        Text(
                            text = "Recording voice note • ${voiceSeconds}s",
                            color = CrimsonDanger,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        )
                        IconButton(onClick = {
                            recordingVoice = false
                            val dur = voiceSeconds.coerceAtLeast(1)
                            onSendMessage(
                                "Voice message (${dur}s)",
                                "voice",
                                replyingTo?.text?.take(48),
                                replyingTo?.raw?.id,
                                "voice_${dur}s.m4a",
                                "${dur}s encrypted audio",
                                null,
                                dur
                            )
                            replyingTo = null
                        }) {
                            Icon(Icons.Filled.Stop, contentDescription = "Send Voice Note", tint = EmeraldSecure)
                        }
                    } else {
                        OutlinedTextField(
                            value = messageText,
                            onValueChange = { messageText = it },
                            placeholder = { Text("Encrypted message...", color = TextMuted) },
                            maxLines = 4,
                            modifier = Modifier.weight(1f).testTag("message_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                cursorColor = GlassCyan
                            )
                        )
                        IconButton(onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Filled.Image, contentDescription = "Send Image", tint = TextSecondary)
                        }
                        IconButton(onClick = { documentPicker.launch(arrayOf("*/*")) }) {
                            Icon(Icons.Filled.AttachFile, contentDescription = "Attach Document", tint = TextSecondary)
                        }
                        if (messageText.isBlank()) {
                            IconButton(onClick = { recordingVoice = true }) {
                                Icon(Icons.Filled.Mic, contentDescription = "Record Voice Message", tint = GlassCyan)
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    val editing = editingMessage
                                    if (editing != null) {
                                        onEditMessage(editing.raw, messageText)
                                        editingMessage = null
                                    } else {
                                        onSendMessage(
                                            messageText,
                                            "text",
                                            replyingTo?.text?.take(48),
                                            replyingTo?.raw?.id,
                                            null,
                                            null,
                                            null,
                                            null
                                        )
                                        replyingTo = null
                                    }
                                    messageText = ""
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(GlassPurple, GlassCyan)))
                                    .testTag("send_message_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    actionTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            containerColor = MidnightSecondary,
            title = { Text("Message Options", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf("❤️", "👍", "😂", "🔥", "🛡️").forEach { emoji ->
                            Text(
                                text = emoji,
                                style = MaterialTheme.typography.headlineSmall,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        onToggleReaction(target.raw, emoji)
                                        actionTarget = null
                                    }
                                    .padding(6.dp)
                            )
                        }
                    }
                    MessageActionRow(Icons.AutoMirrored.Filled.Reply, "Reply") {
                        replyingTo = target
                        actionTarget = null
                    }
                    MessageActionRow(Icons.Filled.ContentCopy, "Copy") {
                        clipboard.setText(AnnotatedString(target.text))
                        actionTarget = null
                    }
                    MessageActionRow(Icons.AutoMirrored.Filled.Forward, "Forward") {
                        forwardTarget = target
                        actionTarget = null
                    }
                    MessageActionRow(Icons.Filled.PushPin, if (target.raw.pinned) "Unpin" else "Pin") {
                        onTogglePin(target.raw)
                        actionTarget = null
                    }
                    if (target.raw.senderId == account.userId && !target.raw.deletedForEveryone) {
                        MessageActionRow(Icons.Filled.Edit, "Edit") {
                            editingMessage = target
                            messageText = target.text
                            actionTarget = null
                        }
                        MessageActionRow(Icons.Filled.Delete, "Delete for everyone", tint = CrimsonDanger) {
                            onDeleteMessage(target.raw.id)
                            actionTarget = null
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionTarget = null }) { Text("Close", color = TextSecondary) }
            }
        )
    }

    forwardTarget?.let { msg ->
        AlertDialog(
            onDismissRequest = { forwardTarget = null },
            containerColor = MidnightSecondary,
            title = { Text("Forward Privately To...", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    allConversations.filter { it.id != conversation.id }.forEach { dest ->
                        val label = if (dest.type == "group") dest.title
                        else dest.memberLabels.entries.firstOrNull { it.key != account.userId }?.value ?: "Chat"
                        GlassCard(
                            cornerRadius = 14.dp,
                            onClick = {
                                onForwardMessage(dest, msg)
                                forwardTarget = null
                            }
                        ) {
                            Text(label, color = TextPrimary, modifier = Modifier.padding(14.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { forwardTarget = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showGroupInfo && conversation.type == "group") {
        GroupInfoDialog(
            conversation = conversation,
            currentUid = account.userId,
            contacts = contacts,
            onUpdateDetails = onUpdateGroup,
            onAddContactMember = onAddGroupMember,
            onToggleAdmin = onToggleGroupAdmin,
            onRemoveMember = onRemoveGroupMember,
            onLeaveGroup = {
                showGroupInfo = false
                onLeaveGroup()
            },
            onDeleteGroup = {
                showGroupInfo = false
                onDeleteGroup()
            },
            onDismiss = { showGroupInfo = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EncryptedMessageBubble(
    msg: DecryptedChatMessage,
    isMine: Boolean,
    isGroup: Boolean,
    onLongPress: () -> Unit,
    onReactQuick: (String) -> Unit
) {
    val timeStr = remember(msg.raw.createdAt) {
        val date = msg.raw.createdAt?.toDate()
        if (date != null) SimpleDateFormat("HH:mm", Locale.getDefault()).format(date) else "..."
    }
    val bubbleShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isMine) 20.dp else 6.dp,
        bottomEnd = if (isMine) 6.dp else 20.dp
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(bubbleShape)
                .background(if (isMine) GlassSurfaceSent else GlassSurfaceReceived)
                .border(
                    width = 1.dp,
                    color = if (isMine) GlassPurple.copy(alpha = 0.55f) else GlassBorder,
                    shape = bubbleShape
                )
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongPress
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column {
                if (isGroup && !isMine) {
                    Text(
                        text = "@${msg.raw.senderUsername}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GlassCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                if (!msg.replyPreview.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x18FFFFFF))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(msg.replyPreview, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                if (!msg.mediaThumb.isNullOrBlank()) {
                    val bmp = remember(msg.mediaThumb) {
                        runCatching {
                            val bytes = Base64.decode(msg.mediaThumb, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }.getOrNull()
                    }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Encrypted attachment",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
                if (!msg.attachmentName.isNullOrBlank() && msg.raw.messageKind == "document") {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x1A36D9FF))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.AttachFile, contentDescription = null, tint = GlassCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("${msg.attachmentName} (${msg.attachmentMeta ?: ""})", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = if (msg.raw.deletedForEveryone || msg.decryptionFailed) FontStyle.Italic else FontStyle.Normal,
                    color = if (msg.decryptionFailed) TextMuted else TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (msg.raw.edited) {
                        Text("edited", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Text(timeStr, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    if (isMine) {
                        val isRead = msg.raw.readBy.size > 1
                        val isDelivered = msg.raw.deliveredTo.size > 1
                        Icon(
                            imageVector = if (isRead || isDelivered) Icons.Filled.DoneAll else Icons.Filled.Done,
                            contentDescription = null,
                            tint = if (isRead) GlassCyan else TextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        if (msg.raw.reactions.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(top = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                msg.raw.reactions.forEach { (emoji, uids) ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x24FFFFFF))
                            .clickable { onReactQuick(emoji) }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("$emoji ${uids.size}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = TextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, color = tint, style = MaterialTheme.typography.bodyMedium)
    }
}

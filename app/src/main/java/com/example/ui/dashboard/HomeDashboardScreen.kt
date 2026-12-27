package com.example.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CallRecord
import com.example.data.model.CallSession
import com.example.data.model.ChatRequest
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.data.model.LocalAppPreferences
import com.example.data.model.StatusUpdate
import com.example.data.model.UserAccount
import com.example.ui.calls.CallsTabContent
import com.example.ui.chat.CreateGroupDialog
import com.example.ui.settings.SettingsSubPage
import com.example.ui.settings.SettingsTabContent
import com.example.ui.theme.EmeraldSecure
import com.example.ui.theme.EncryptionBadge
import com.example.ui.theme.GlassBackground
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassCyan
import com.example.ui.theme.GlassPurple
import com.example.ui.theme.MidnightSecondary
import com.example.ui.theme.PrivateConnectLogo
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UserAvatar
import com.example.ui.updates.UpdatesTabContent
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    account: UserAccount,
    localPrefs: LocalAppPreferences,
    conversations: List<Conversation>,
    contacts: List<ContactEntry>,
    incomingRequests: List<ChatRequest>,
    statuses: List<StatusUpdate>,
    callHistory: List<CallRecord>,
    activeCallSessions: List<CallSession>,
    isDeviceOnline: Boolean,
    onOpenChat: (String) -> Unit,
    onOpenContactsDiscovery: () -> Unit,
    onCreateGroup: (title: String, description: String, members: List<ContactEntry>, colorHex: String) -> Unit,
    onPostStatus: (audienceUids: List<String>, statusType: String, textContent: String, mediaThumb: String?, backgroundHex: String) -> Unit,
    onViewStatus: (StatusUpdate) -> Unit,
    onReactStatus: (StatusUpdate, String) -> Unit,
    onDeleteStatus: (String) -> Unit,
    onStartCallWithContact: (ContactEntry, String) -> Unit,
    onOpenCallSession: (String) -> Unit,
    onOpenSettingsSubPage: (SettingsSubPage) -> Unit,
    onLockApp: () -> Unit,
    onSignOut: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showFabMenu by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }

    val activeChats = remember(conversations, account.userId, searchQuery) {
        conversations
            .filter { account.userId !in it.archivedBy }
            .filter { conv ->
                if (searchQuery.isBlank()) true
                else {
                    conv.title.contains(searchQuery, ignoreCase = true) ||
                        conv.memberLabels.values.any { it.contains(searchQuery, ignoreCase = true) }
                }
            }
    }
    val archivedCount = remember(conversations, account.userId) {
        conversations.count { account.userId in it.archivedBy }
    }
    val incomingRingingCall = remember(activeCallSessions, account.userId) {
        activeCallSessions.firstOrNull {
            (it.status == "ringing" || it.status == "calling") && it.callerId != account.userId
        }
    }

    GlassBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Top Glass Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PrivateConnectLogo(size = 40.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PrivateConnect", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text("@${account.username} • ${account.privateId}", style = MaterialTheme.typography.labelSmall, color = GlassCyan)
                    }
                    if (localPrefs.appLockPinHash != null) {
                        IconButton(onClick = onLockApp) {
                            Icon(Icons.Filled.Lock, contentDescription = "Lock App", tint = EmeraldSecure)
                        }
                    }
                    Box {
                        IconButton(
                            onClick = onOpenContactsDiscovery,
                            modifier = Modifier.testTag("open_discovery_button")
                        ) {
                            Icon(Icons.Filled.PersonSearch, contentDescription = "Search @username", tint = GlassCyan)
                        }
                        if (incomingRequests.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(GlassPurple),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${incomingRequests.size}", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }
                    UserAvatar(
                        displayName = account.displayName,
                        avatarColorHex = account.avatarColorHex,
                        avatarThumbB64 = account.avatarThumb,
                        size = 38.dp,
                        isOnline = true,
                        modifier = Modifier.clickable { onOpenSettingsSubPage(SettingsSubPage.ACCOUNT) }
                    )
                }

                // Live Incoming Call Banner
                incomingRingingCall?.let { call ->
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        cornerRadius = 18.dp,
                        highlightBorder = true,
                        onClick = { onOpenCallSession(call.id) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, tint = EmeraldSecure)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Incoming ${call.callType} call", style = MaterialTheme.typography.labelLarge, color = EmeraldSecure)
                                Text("@${call.callerUsername} • Tap to answer", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (selectedTab) {
                        0 -> ChatsTabContent(
                            account = account,
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            conversations = activeChats,
                            archivedCount = archivedCount,
                            statuses = statuses,
                            onOpenChat = onOpenChat,
                            onOpenArchived = { onOpenSettingsSubPage(SettingsSubPage.ARCHIVED) },
                            onOpenUpdates = { selectedTab = 1 },
                            onOpenDiscovery = onOpenContactsDiscovery
                        )
                        1 -> UpdatesTabContent(
                            account = account,
                            contacts = contacts,
                            statuses = statuses,
                            onPostStatus = onPostStatus,
                            onViewStatus = onViewStatus,
                            onReactStatus = onReactStatus,
                            onDeleteStatus = onDeleteStatus
                        )
                        2 -> CallsTabContent(
                            contacts = contacts,
                            callHistory = callHistory,
                            isDeviceOnline = isDeviceOnline,
                            onStartCallWithContact = onStartCallWithContact
                        )
                        else -> SettingsTabContent(
                            account = account,
                            onOpenSubPage = onOpenSettingsSubPage,
                            onSignOut = onSignOut
                        )
                    }
                }
            }

            // Floating Action Button on Chats tab
            if (selectedTab == 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(end = 20.dp, bottom = 92.dp)
                ) {
                    FloatingActionButton(
                        onClick = { showFabMenu = true },
                        containerColor = GlassPurple,
                        contentColor = Color.White,
                        shape = CircleShape,
                        modifier = Modifier.testTag("new_chat_fab")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "New Chat or Group")
                    }
                    DropdownMenu(
                        expanded = showFabMenu,
                        onDismissRequest = { showFabMenu = false },
                        containerColor = MidnightSecondary
                    ) {
                        DropdownMenuItem(
                            text = { Text("New Chat by @username / PC-ID", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Filled.PersonSearch, contentDescription = null, tint = GlassCyan) },
                            onClick = {
                                showFabMenu = false
                                onOpenContactsDiscovery()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("New Encrypted Group", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Filled.GroupAdd, contentDescription = null, tint = GlassCyan) },
                            onClick = {
                                showFabMenu = false
                                showCreateGroupDialog = true
                            }
                        )
                    }
                }
            }

            // Floating Glass Bottom Navigation Bar
            GlassBottomNavBar(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }

    if (showCreateGroupDialog) {
        CreateGroupDialog(
            contacts = contacts,
            onCreate = { title, desc, members, hex ->
                showCreateGroupDialog = false
                onCreateGroup(title, desc, members, hex)
            },
            onDismiss = { showCreateGroupDialog = false }
        )
    }
}

@Composable
private fun ChatsTabContent(
    account: UserAccount,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    conversations: List<Conversation>,
    archivedCount: Int,
    statuses: List<StatusUpdate>,
    onOpenChat: (String) -> Unit,
    onOpenArchived: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenDiscovery: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Filter conversations by @username...", color = TextMuted) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = GlassCyan) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = Color(0x16FFFFFF),
                    unfocusedContainerColor = Color(0x10FFFFFF),
                    focusedBorderColor = GlassCyan,
                    unfocusedBorderColor = GlassBorder
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (statuses.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(statuses, key = { it.id }) { status ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable(onClick = onOpenUpdates)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, Brush.linearGradient(listOf(GlassPurple, GlassCyan)), CircleShape)
                                    .padding(3.dp)
                            ) {
                                UserAvatar(
                                    displayName = status.displayName,
                                    avatarColorHex = status.backgroundHex,
                                    avatarThumbB64 = status.mediaThumb,
                                    size = 52.dp
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "@${status.username}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (archivedCount > 0) {
            item {
                GlassCard(cornerRadius = 16.dp, onClick = onOpenArchived) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Archive, contentDescription = null, tint = GlassCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Archived Chats ($archivedCount)", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Encrypted Chats", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                EncryptionBadge(label = "Zero-Knowledge E2EE")
            }
        }

        if (conversations.isEmpty()) {
            item {
                GlassCard(cornerRadius = 22.dp, highlightBorder = true) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Start Your First Private Chat", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Find friends using their @username or PC-XXXXXX ID. Neither phone numbers nor Gmail addresses are ever shared.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.horizontalGradient(listOf(GlassPurple, GlassCyan)))
                                .clickable(onClick = onOpenDiscovery)
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.PersonSearch, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Find by @username", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        } else {
            items(conversations, key = { it.id }) { conv ->
                val peerUid = conv.memberUids.firstOrNull { it != account.userId } ?: account.userId
                val title = if (conv.type == "group") conv.title.ifBlank { "Encrypted Group" }
                else conv.memberLabels[peerUid] ?: "@user"
                val timeStr = remember(conv.lastMessageAt) {
                    conv.lastMessageAt?.toDate()?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(it) } ?: ""
                }
                val isMuted = account.userId in conv.mutedBy

                GlassCard(
                    cornerRadius = 20.dp,
                    onClick = { onOpenChat(conv.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            displayName = title.removePrefix("@"),
                            avatarColorHex = conv.avatarColorHex,
                            avatarThumbB64 = conv.avatarThumb,
                            size = 50.dp,
                            isOnline = conv.type == "direct"
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isMuted) {
                                    Icon(Icons.Filled.NotificationsOff, contentDescription = "Muted", tint = TextMuted, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(timeStr, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = EmeraldSecure, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = conv.lastMessagePreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassBottomNavBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        Triple("Chats", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
        Triple("Updates", Icons.Filled.DonutLarge, Icons.Outlined.DonutLarge),
        Triple("Calls", Icons.Filled.Call, Icons.Outlined.Call),
        Triple("Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
    )
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 26.dp,
        highlightBorder = true
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, (label, filledIcon, outlinedIcon) ->
                val selected = selectedTab == index
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (selected) Brush.horizontalGradient(listOf(GlassPurple.copy(alpha = 0.35f), GlassCyan.copy(alpha = 0.25f)))
                            else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        )
                        .clickable { onSelectTab(index) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("nav_tab_${label.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = if (selected) filledIcon else outlinedIcon,
                        contentDescription = label,
                        tint = if (selected) GlassCyan else TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) TextPrimary else TextSecondary
                    )
                }
            }
        }
    }
}

package com.example.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.model.BlockedEntry
import com.example.data.model.Conversation
import com.example.data.model.DeviceSession
import com.example.data.model.LocalAppPreferences
import com.example.data.model.UserAccount
import com.example.data.repository.onGoogleSignInClicked
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSecure
import com.example.ui.theme.GlassBackground
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassCyan
import com.example.ui.theme.GlassPrimaryButton
import com.example.ui.theme.GlassPurple
import com.example.ui.theme.GlassTextField
import com.example.ui.theme.MidnightSecondary
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UserAvatar
import com.example.ui.util.ImageUtils

enum class SettingsSubPage {
    HUB, ACCOUNT, PRIVACY, SECURITY, DEVICES, NOTIFICATIONS, ARCHIVED, BLOCKED
}

@Composable
fun SettingsTabContent(
    account: UserAccount,
    onOpenSubPage: (SettingsSubPage) -> Unit,
    onSignOut: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(
                cornerRadius = 24.dp,
                highlightBorder = true,
                onClick = { onOpenSubPage(SettingsSubPage.ACCOUNT) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        displayName = account.displayName,
                        avatarColorHex = account.avatarColorHex,
                        avatarThumbB64 = account.avatarThumb,
                        size = 58.dp,
                        isOnline = true
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(account.displayName, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text("@${account.username} • ${account.privateId}", style = MaterialTheme.typography.labelSmall, color = GlassCyan)
                        Text(
                            "Google Email: Private (Hidden from others)",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldSecure
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextSecondary)
                }
            }
        }

        item {
            SettingsMenuItem(
                icon = Icons.Filled.Person,
                title = "Account & Profile",
                subtitle = "Edit profile, view private Gmail, reconnect or delete",
                onClick = { onOpenSubPage(SettingsSubPage.ACCOUNT) }
            )
        }
        item {
            SettingsMenuItem(
                icon = Icons.Filled.PrivacyTip,
                title = "Privacy Dashboard",
                subtitle = "Email & phone visibility (Nobody), read receipts, timer",
                onClick = { onOpenSubPage(SettingsSubPage.PRIVACY) }
            )
        }
        item {
            SettingsMenuItem(
                icon = Icons.Filled.EnhancedEncryption,
                title = "Security & E2EE Keys",
                subtitle = "Key fingerprint, App Lock PIN, 2-step security",
                onClick = { onOpenSubPage(SettingsSubPage.SECURITY) }
            )
        }
        item {
            SettingsMenuItem(
                icon = Icons.Filled.Devices,
                title = "Linked Devices",
                subtitle = "Active sessions & identity key fingerprints",
                onClick = { onOpenSubPage(SettingsSubPage.DEVICES) }
            )
        }
        item {
            SettingsMenuItem(
                icon = Icons.Filled.Notifications,
                title = "Notifications",
                subtitle = "Hide message content on lock screen",
                onClick = { onOpenSubPage(SettingsSubPage.NOTIFICATIONS) }
            )
        }
        item {
            SettingsMenuItem(
                icon = Icons.Filled.Archive,
                title = "Archived Chats",
                subtitle = "View or restore archived encrypted conversations",
                onClick = { onOpenSubPage(SettingsSubPage.ARCHIVED) }
            )
        }
        item {
            SettingsMenuItem(
                icon = Icons.Filled.Block,
                title = "Blocked Users",
                subtitle = "Manage blocked @usernames",
                onClick = { onOpenSubPage(SettingsSubPage.BLOCKED) }
            )
        }
        item {
            GlassCard(
                cornerRadius = 18.dp,
                onClick = onSignOut,
                modifier = Modifier.testTag("sign_out_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = CrimsonDanger)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Sign Out", style = MaterialTheme.typography.titleMedium, color = CrimsonDanger)
                }
            }
        }
    }
}

@Composable
private fun SettingsMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    GlassCard(cornerRadius = 18.dp, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = GlassCyan, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextSecondary)
        }
    }
}

@Composable
fun SettingsSubPageScreen(
    subPage: SettingsSubPage,
    account: UserAccount,
    localPrefs: LocalAppPreferences,
    devices: List<DeviceSession>,
    blocked: List<BlockedEntry>,
    archivedChats: List<Conversation>,
    onUpdateProfile: (displayName: String, bio: String, avatarThumb: String?, avatarColorHex: String) -> Unit,
    onUpdatePrivacy: (Map<String, Any>, String) -> Unit,
    onSetAppLockPin: (String?) -> Unit,
    onRotateKey: () -> Unit,
    onRevokeDevice: (String) -> Unit,
    onUpdateNotifPrefs: (hidePreview: Boolean?, callAlerts: Boolean?, groupAlerts: Boolean?, securityAlerts: Boolean?) -> Unit,
    onUnarchiveChat: (Conversation) -> Unit,
    onOpenChat: (String) -> Unit,
    onUnblock: (String) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showEmailRevealed by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var reconnectStatus by remember { mutableStateOf<String?>(null) }

    GlassBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text(
                    text = when (subPage) {
                        SettingsSubPage.ACCOUNT -> "Account Settings"
                        SettingsSubPage.PRIVACY -> "Privacy Dashboard"
                        SettingsSubPage.SECURITY -> "Security & Encryption"
                        SettingsSubPage.DEVICES -> "Linked Devices"
                        SettingsSubPage.NOTIFICATIONS -> "Notification Settings"
                        SettingsSubPage.ARCHIVED -> "Archived Chats"
                        SettingsSubPage.BLOCKED -> "Blocked Users"
                        SettingsSubPage.HUB -> "Settings"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (subPage) {
                    SettingsSubPage.ACCOUNT -> {
                        item {
                            GlassCard(cornerRadius = 22.dp, highlightBorder = true) {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        UserAvatar(account.displayName, account.avatarColorHex, account.avatarThumb, size = 56.dp)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(account.displayName, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                            Text("@${account.username} • ${account.privateId}", style = MaterialTheme.typography.labelSmall, color = GlassCyan)
                                        }
                                        IconButton(onClick = { showEditProfileDialog = true }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit Profile", tint = GlassCyan)
                                        }
                                    }
                                    Text(account.bio, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    OutlinedButton(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, "Connect with me on PrivateConnect: @${account.username} (${account.privateId})")
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share Profile"))
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, tint = GlassCyan, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Share Profile Link", color = GlassCyan)
                                    }
                                }
                            }
                        }
                        item {
                            GlassCard(cornerRadius = 20.dp) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = EmeraldSecure, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Registered Google Email (Owner-Only)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    }
                                    Text(
                                        text = if (showEmailRevealed) account.privateEmail else "••••••••@gmail.com (Hidden from all users)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GlassCyan
                                    )
                                    Text(
                                        "Visibility: Nobody. Stored strictly in owner-only document /users/${account.userId.take(8)}...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                    TextButton(onClick = { showEmailRevealed = !showEmailRevealed }) {
                                        Text(if (showEmailRevealed) "Hide Email" else "Reveal My Registered Email", color = GlassCyan)
                                    }
                                }
                            }
                        }
                        item {
                            GlassCard(cornerRadius = 20.dp) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    GlassPrimaryButton(
                                        text = "Reconnect with Google Sign-In",
                                        onClick = {
                                            onGoogleSignInClicked(
                                                context = context,
                                                credentialManager = credentialManager,
                                                onAuthSuccess = { reconnectStatus = "Google session re-verified successfully." },
                                                onAuthError = { reconnectStatus = it },
                                                scope = scope
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (reconnectStatus != null) {
                                        Text(reconnectStatus!!, color = EmeraldSecure, style = MaterialTheme.typography.bodySmall)
                                    }
                                    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                                        Text("Log Out", color = TextPrimary)
                                    }
                                    OutlinedButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.fillMaxWidth()) {
                                        Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = CrimsonDanger, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Delete PrivateConnect Account", color = CrimsonDanger)
                                    }
                                }
                            }
                        }
                    }

                    SettingsSubPage.PRIVACY -> {
                        item {
                            LockedPrivacyRow("Email Address Visibility", "Nobody (Enforced in backend rules)")
                        }
                        item {
                            LockedPrivacyRow("Phone Number Visibility", "Nobody (Not collected or stored)")
                        }
                        item {
                            VisibilitySelectorRow(
                                label = "Profile Photo Visibility",
                                current = account.profilePhotoVisibility,
                                onSelect = { onUpdatePrivacy(mapOf("profilePhotoVisibility" to it), "Photo visibility updated") }
                            )
                        }
                        item {
                            VisibilitySelectorRow(
                                label = "About / Bio Visibility",
                                current = account.aboutVisibility,
                                onSelect = { onUpdatePrivacy(mapOf("aboutVisibility" to it), "About visibility updated") }
                            )
                        }
                        item {
                            VisibilitySelectorRow(
                                label = "Online Status Visibility",
                                current = account.onlineStatusVisibility,
                                onSelect = { onUpdatePrivacy(mapOf("onlineStatusVisibility" to it), "Online status updated") }
                            )
                        }
                        item {
                            VisibilitySelectorRow(
                                label = "Last Seen Visibility",
                                current = account.lastSeenVisibility,
                                onSelect = { onUpdatePrivacy(mapOf("lastSeenVisibility" to it), "Last seen updated") }
                            )
                        }
                        item {
                            PrivacyToggleRow(
                                title = "Read Receipts",
                                subtitle = "Show blue checkmarks when you read messages",
                                checked = account.readReceiptsEnabled,
                                onCheckedChange = { onUpdatePrivacy(mapOf("readReceiptsEnabled" to it), "Read receipts updated") }
                            )
                        }
                        item {
                            PrivacyToggleRow(
                                title = "Typing Indicators",
                                subtitle = "Share active typing state in encrypted chats",
                                checked = account.typingIndicatorsEnabled,
                                onCheckedChange = { onUpdatePrivacy(mapOf("typingIndicatorsEnabled" to it), "Typing indicators updated") }
                            )
                        }
                        item {
                            GlassCard(cornerRadius = 18.dp) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Default Disappearing Messages", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(0L to "Off", 300L to "5m", 3600L to "1h", 86400L to "24h", 604800L to "7d").forEach { (sec, label) ->
                                            val sel = account.disappearingSeconds == sec
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (sel) GlassCyan.copy(alpha = 0.25f) else Color(0x16FFFFFF))
                                                    .clickable { onUpdatePrivacy(mapOf("disappearingSeconds" to sec), "Disappearing timer set") }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text(label, color = if (sel) GlassCyan else TextSecondary, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SettingsSubPage.SECURITY -> {
                        item {
                            GlassCard(cornerRadius = 20.dp, highlightBorder = true) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Device Identity Key Fingerprint", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(account.keyFingerprint, style = MaterialTheme.typography.labelSmall, color = EmeraldSecure)
                                    Text(
                                        "Private key wrapped by AndroidKeyStore AES-256-GCM. Messages use ephemeral P-256 ECDH + HKDF-SHA256.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                    OutlinedButton(onClick = onRotateKey, modifier = Modifier.fillMaxWidth()) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = GlassCyan, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Rotate Device Identity Key", color = GlassCyan)
                                    }
                                }
                            }
                        }
                        item {
                            GlassCard(cornerRadius = 18.dp, onClick = { showPinDialog = true }) {
                                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = GlassCyan)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("App Lock PIN", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(
                                            if (localPrefs.appLockPinHash != null) "Enabled • Tap to change or disable" else "Disabled • Tap to set a 4-digit PIN",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            PrivacyToggleRow(
                                title = "Two-Step Verification",
                                subtitle = "Require secondary security confirmation on sensitive changes",
                                checked = account.twoStepEnabled,
                                onCheckedChange = { onUpdatePrivacy(mapOf("twoStepEnabled" to it), "Two-step setting updated") }
                            )
                        }
                        item {
                            PrivacyToggleRow(
                                title = "Security Notifications",
                                subtitle = "Alert when a contact's identity key fingerprint changes",
                                checked = account.securityNotificationsEnabled,
                                onCheckedChange = { onUpdatePrivacy(mapOf("securityNotificationsEnabled" to it), "Security alerts updated") }
                            )
                        }
                    }

                    SettingsSubPage.DEVICES -> {
                        items(devices, key = { it.id }) { dev ->
                            GlassCard(cornerRadius = 18.dp) {
                                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Devices, contentDescription = null, tint = EmeraldSecure)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dev.deviceName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(dev.platform, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        Text("Key: ${dev.keyFingerprint.take(23)}...", style = MaterialTheme.typography.labelSmall, color = GlassCyan)
                                    }
                                    TextButton(onClick = { onRevokeDevice(dev.id) }) {
                                        Text("Revoke", color = CrimsonDanger)
                                    }
                                }
                            }
                        }
                    }

                    SettingsSubPage.NOTIFICATIONS -> {
                        item {
                            PrivacyToggleRow(
                                title = "Hide Message Content on Lock Screen",
                                subtitle = "Notifications show 'New encrypted message' only",
                                checked = localPrefs.hideLockScreenPreview,
                                onCheckedChange = { onUpdateNotifPrefs(it, null, null, null) }
                            )
                        }
                        item {
                            PrivacyToggleRow(
                                title = "Incoming Call Alerts",
                                subtitle = "Ring for audio & video signaling invites",
                                checked = localPrefs.callAlertsEnabled,
                                onCheckedChange = { onUpdateNotifPrefs(null, it, null, null) }
                            )
                        }
                        item {
                            PrivacyToggleRow(
                                title = "Group Message Alerts",
                                subtitle = "Notifications for encrypted group channels",
                                checked = localPrefs.groupAlertsEnabled,
                                onCheckedChange = { onUpdateNotifPrefs(null, null, it, null) }
                            )
                        }
                        item {
                            PrivacyToggleRow(
                                title = "Security Key Alerts",
                                subtitle = "Alert when safety numbers change",
                                checked = localPrefs.securityAlertsEnabled,
                                onCheckedChange = { onUpdateNotifPrefs(null, null, null, it) }
                            )
                        }
                    }

                    SettingsSubPage.ARCHIVED -> {
                        if (archivedChats.isEmpty()) {
                            item {
                                GlassCard(cornerRadius = 18.dp) {
                                    Text("No archived chats.", color = TextSecondary, modifier = Modifier.padding(20.dp))
                                }
                            }
                        } else {
                            items(archivedChats, key = { it.id }) { conv ->
                                val title = if (conv.type == "group") conv.title
                                else conv.memberLabels.entries.firstOrNull { it.key != account.userId }?.value ?: "Chat"
                                GlassCard(cornerRadius = 18.dp, onClick = { onOpenChat(conv.id) }) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        UserAvatar(title.removePrefix("@"), conv.avatarColorHex, size = 42.dp)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(title, color = TextPrimary, modifier = Modifier.weight(1f))
                                        TextButton(onClick = { onUnarchiveChat(conv) }) {
                                            Text("Unarchive", color = GlassCyan)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SettingsSubPage.BLOCKED -> {
                        if (blocked.isEmpty()) {
                            item {
                                GlassCard(cornerRadius = 18.dp) {
                                    Text("No blocked users.", color = TextSecondary, modifier = Modifier.padding(20.dp))
                                }
                            }
                        } else {
                            items(blocked, key = { it.blockedUid }) { entry ->
                                GlassCard(cornerRadius = 18.dp) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(entry.displayName, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                                            Text("@${entry.username} • ${entry.privateId}", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                                        }
                                        TextButton(onClick = { onUnblock(entry.blockedUid) }) {
                                            Text("Unblock", color = GlassCyan)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SettingsSubPage.HUB -> Unit
                }
            }
        }
    }

    if (showEditProfileDialog) {
        var displayName by remember { mutableStateOf(account.displayName) }
        var bio by remember { mutableStateOf(account.bio) }
        var thumb by remember { mutableStateOf(account.avatarThumb) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) thumb = ImageUtils.compressUriToBase64(context, uri)
        }
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            containerColor = MidnightSecondary,
            title = { Text("Edit Profile", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Change Profile Photo", color = GlassCyan)
                    }
                    GlassTextField(value = displayName, onValueChange = { displayName = it.take(50) }, label = "Display Name")
                    GlassTextField(value = bio, onValueChange = { bio = it.take(200) }, label = "About / Bio", singleLine = false)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateProfile(displayName, bio, thumb, account.avatarColorHex)
                    showEditProfileDialog = false
                }) { Text("Save", color = GlassCyan) }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            containerColor = MidnightSecondary,
            title = { Text("Configure App Lock PIN", color = TextPrimary) },
            text = {
                GlassTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                    label = "4-6 digit PIN",
                    visualTransformation = PasswordVisualTransformation()
                )
            },
            confirmButton = {
                TextButton(enabled = pin.length >= 4, onClick = {
                    onSetAppLockPin(pin)
                    showPinDialog = false
                }) { Text("Enable PIN", color = GlassCyan) }
            },
            dismissButton = {
                Row {
                    if (localPrefs.appLockPinHash != null) {
                        TextButton(onClick = { onSetAppLockPin(null); showPinDialog = false }) {
                            Text("Disable", color = CrimsonDanger)
                        }
                    }
                    TextButton(onClick = { showPinDialog = false }) { Text("Cancel", color = TextSecondary) }
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = MidnightSecondary,
            title = { Text("Delete Account Permanently?", color = CrimsonDanger) },
            text = {
                Text(
                    "This deletes your @${account.username} handle, ${account.privateId} reservation, profile, and Google-linked PrivateConnect account. You may be asked to re-confirm via Google Sign-In.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeleteAccount()
                }) { Text("Delete Forever", color = CrimsonDanger) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun LockedPrivacyRow(title: String, value: String) {
    GlassCard(cornerRadius = 18.dp) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(value, style = MaterialTheme.typography.bodySmall, color = EmeraldSecure)
            }
            Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = EmeraldSecure, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun VisibilitySelectorRow(label: String, current: String, onSelect: (String) -> Unit) {
    GlassCard(cornerRadius = 18.dp) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("everyone" to "Everyone", "contacts" to "Contacts", "nobody" to "Nobody").forEach { (key, title) ->
                    val selected = current == key
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) GlassPurple.copy(alpha = 0.45f) else Color(0x16FFFFFF))
                            .clickable { onSelect(key) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(title, color = if (selected) Color.White else TextSecondary, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    GlassCard(cornerRadius = 18.dp) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GlassCyan)
            )
        }
    }
}

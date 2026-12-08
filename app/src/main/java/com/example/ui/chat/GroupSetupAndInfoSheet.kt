package com.example.ui.chat

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.ui.theme.AvatarPaletteHex
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSecure
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassCyan
import com.example.ui.theme.GlassPrimaryButton
import com.example.ui.theme.GlassTextField
import com.example.ui.theme.MidnightSecondary
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UserAvatar

@Composable
fun CreateGroupDialog(
    contacts: List<ContactEntry>,
    onCreate: (title: String, description: String, members: List<ContactEntry>, colorHex: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var colorHex by remember { mutableStateOf(AvatarPaletteHex[0]) }
    val selectedUids = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSecondary,
        title = { Text("New Encrypted Group", color = TextPrimary) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Members are identified strictly by @username — Gmail addresses are never shared.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                GlassTextField(value = title, onValueChange = { title = it.take(80) }, label = "Group Name")
                Spacer(modifier = Modifier.height(10.dp))
                GlassTextField(value = description, onValueChange = { description = it.take(240) }, label = "Group Description")
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AvatarPaletteHex.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(hex)))
                                .border(
                                    width = if (colorHex == hex) 2.dp else 1.dp,
                                    color = if (colorHex == hex) Color.White else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text("Select Contacts (${selectedUids.size})", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                if (contacts.isEmpty()) {
                    Text("Add contacts via @username search first.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                } else {
                    contacts.forEach { contact ->
                        val checked = contact.contactUid in selectedUids
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedUids.remove(contact.contactUid)
                                    else selectedUids.add(contact.contactUid)
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it) selectedUids.add(contact.contactUid)
                                    else selectedUids.remove(contact.contactUid)
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(contact.displayName, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                                Text("@${contact.username}", color = GlassCyan, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val chosen = contacts.filter { it.contactUid in selectedUids }
                    onCreate(title, description, chosen, colorHex)
                }
            ) {
                Text("Create Group", color = if (title.isNotBlank()) GlassCyan else TextMuted)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun GroupInfoDialog(
    conversation: Conversation,
    currentUid: String,
    contacts: List<ContactEntry>,
    onUpdateDetails: (title: String, description: String, disappearingSeconds: Long) -> Unit,
    onAddContactMember: (ContactEntry) -> Unit,
    onToggleAdmin: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onLeaveGroup: () -> Unit,
    onDeleteGroup: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isAdmin = currentUid in conversation.adminUids
    var title by remember { mutableStateOf(conversation.title) }
    var description by remember { mutableStateOf(conversation.description) }
    var disappearingSeconds by remember { mutableLongStateOf(conversation.disappearingSeconds) }
    var showAddMemberPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSecondary,
        title = { Text("Group Info & Permissions", color = TextPrimary) },
        text = {
            Column(modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                if (isAdmin) {
                    GlassTextField(value = title, onValueChange = { title = it.take(80) }, label = "Group Name")
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassTextField(value = description, onValueChange = { description = it.take(240) }, label = "Description")
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Disappearing Messages Timer", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0L to "Off", 300L to "5m", 3600L to "1h", 86400L to "24h").forEach { (sec, label) ->
                            val selected = disappearingSeconds == sec
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) GlassCyan.copy(alpha = 0.25f) else Color(0x14FFFFFF))
                                    .border(1.dp, if (selected) GlassCyan else Color.White.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                                    .clickable { disappearingSeconds = sec }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(label, color = if (selected) GlassCyan else TextSecondary, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    GlassPrimaryButton(
                        text = "Save Group Settings",
                        onClick = { onUpdateDetails(title, description, disappearingSeconds) },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(conversation.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    if (conversation.description.isNotBlank()) {
                        Text(conversation.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                conversation.inviteCode?.let { code ->
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Join \"${conversation.title}\" on PrivateConnect: https://privateconnect.app/g/$code")
                            }
                            context.startActivity(Intent.createChooser(intent, "Share Group Invite"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, tint = GlassCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share Group Invite ($code)", color = GlassCyan)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Members (${conversation.memberUids.size})", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    if (isAdmin) {
                        TextButton(onClick = { showAddMemberPicker = !showAddMemberPicker }) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = GlassCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add", color = GlassCyan)
                        }
                    }
                }

                if (showAddMemberPicker) {
                    val candidates = contacts.filter { it.contactUid !in conversation.memberUids }
                    if (candidates.isEmpty()) {
                        Text("All contacts are already in this group.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    } else {
                        candidates.forEach { contact ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAddContactMember(contact) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("+ @${contact.username} (${contact.displayName})", color = EmeraldSecure, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                conversation.memberUids.forEach { memberUid ->
                    val label = conversation.memberLabels[memberUid] ?: "member"
                    val memberIsAdmin = memberUid in conversation.adminUids
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(displayName = label.removePrefix("@"), avatarColorHex = "#7957FF", size = 34.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (memberUid == currentUid) "$label (You)" else label, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                            if (memberIsAdmin) {
                                Text("Admin", color = EmeraldSecure, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (isAdmin && memberUid != currentUid) {
                            IconButton(onClick = { onToggleAdmin(memberUid) }) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = "Toggle Admin", tint = if (memberIsAdmin) EmeraldSecure else TextSecondary)
                            }
                            IconButton(onClick = { onRemoveMember(memberUid) }) {
                                Icon(Icons.Filled.PersonRemove, contentDescription = "Remove Member", tint = CrimsonDanger)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onLeaveGroup, modifier = Modifier.weight(1f)) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = CrimsonDanger, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Leave", color = CrimsonDanger)
                    }
                    if (isAdmin) {
                        OutlinedButton(onClick = onDeleteGroup, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = CrimsonDanger, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete", color = CrimsonDanger)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = GlassCyan) }
        }
    )
}

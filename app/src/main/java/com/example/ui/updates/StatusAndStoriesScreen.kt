package com.example.ui.updates

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ContactEntry
import com.example.data.model.StatusUpdate
import com.example.data.model.UserAccount
import com.example.ui.theme.AvatarPaletteHex
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSecure
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassCyan
import com.example.ui.theme.GlassPrimaryButton
import com.example.ui.theme.GlassPurple
import com.example.ui.theme.GlassTextField
import com.example.ui.theme.MidnightPrimary
import com.example.ui.theme.MidnightSecondary
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UserAvatar
import com.example.ui.util.ImageUtils
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun UpdatesTabContent(
    account: UserAccount,
    contacts: List<ContactEntry>,
    statuses: List<StatusUpdate>,
    onPostStatus: (audienceUids: List<String>, statusType: String, textContent: String, mediaThumb: String?, backgroundHex: String) -> Unit,
    onViewStatus: (StatusUpdate) -> Unit,
    onReactStatus: (StatusUpdate, String) -> Unit,
    onDeleteStatus: (String) -> Unit
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var viewingStatus by remember { mutableStateOf<StatusUpdate?>(null) }

    val myStatuses = remember(statuses, account.userId) { statuses.filter { it.userId == account.userId } }
    val contactStatuses = remember(statuses, account.userId) { statuses.filter { it.userId != account.userId } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(cornerRadius = 22.dp, highlightBorder = true) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCreateDialog = true }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        UserAvatar(
                            displayName = account.displayName,
                            avatarColorHex = account.avatarColorHex,
                            avatarThumbB64 = account.avatarThumb,
                            size = 54.dp
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(GlassCyan),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add Status", tint = MidnightPrimary, modifier = Modifier.size(14.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Post 24h Status Update", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "Share encrypted text or photo updates with selected contacts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        if (myStatuses.isNotEmpty()) {
            item {
                Text("My Status (${myStatuses.size})", style = MaterialTheme.typography.labelLarge, color = GlassCyan)
            }
            items(myStatuses, key = { it.id }) { status ->
                StatusRowCard(
                    status = status,
                    isMine = true,
                    onClick = {
                        viewingStatus = status
                        onViewStatus(status)
                    },
                    onDelete = { onDeleteStatus(status.id) }
                )
            }
        }

        item {
            Text("Recent Updates (${contactStatuses.size})", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        }

        if (contactStatuses.isEmpty()) {
            item {
                GlassCard(cornerRadius = 20.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No active stories yet", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Status updates from your @username contacts appear here and disappear automatically after 24 hours.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(contactStatuses, key = { it.id }) { status ->
                StatusRowCard(
                    status = status,
                    isMine = false,
                    onClick = {
                        viewingStatus = status
                        onViewStatus(status)
                    },
                    onDelete = null
                )
            }
        }
    }

    if (showCreateDialog) {
        var textContent by remember { mutableStateOf("") }
        var mediaThumb by remember { mutableStateOf<String?>(null) }
        var bgHex by remember { mutableStateOf(AvatarPaletteHex[0]) }
        var shareWithAll by remember { mutableStateOf(true) }
        val customAudience = remember { mutableStateListOf<String>() }

        val picker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) mediaThumb = ImageUtils.compressUriToBase64(context, uri, maxDim = 360, quality = 68)
        }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = MidnightSecondary,
            title = { Text("Create 24h Status", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassTextField(
                        value = textContent,
                        onValueChange = { textContent = it.take(500) },
                        label = "Status Caption / Thought",
                        singleLine = false
                    )
                    OutlinedButton(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = GlassCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (mediaThumb == null) "Attach Photo Status" else "Photo Attached ✓", color = GlassCyan)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AvatarPaletteHex.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(android.graphics.Color.parseColor(hex)))
                                    .border(if (bgHex == hex) 2.dp else 1.dp, Color.White, CircleShape)
                                    .clickable { bgHex = hex }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { shareWithAll = !shareWithAll },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = shareWithAll, onCheckedChange = { shareWithAll = it })
                        Text("Share with all contacts (${contacts.size})", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                    if (!shareWithAll && contacts.isNotEmpty()) {
                        contacts.take(6).forEach { c ->
                            val checked = c.contactUid in customAudience
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (checked) customAudience.remove(c.contactUid) else customAudience.add(c.contactUid)
                                },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = checked, onCheckedChange = {
                                    if (it) customAudience.add(c.contactUid) else customAudience.remove(c.contactUid)
                                })
                                Text("@${c.username}", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = textContent.isNotBlank() || mediaThumb != null,
                    onClick = {
                        val audience = if (shareWithAll) contacts.map { it.contactUid } else customAudience.toList()
                        val type = if (mediaThumb != null) "photo" else "text"
                        onPostStatus(audience, type, textContent, mediaThumb, bgHex)
                        showCreateDialog = false
                    }
                ) { Text("Post Status", color = GlassCyan) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    viewingStatus?.let { status ->
        AlertDialog(
            onDismissRequest = { viewingStatus = null },
            containerColor = MidnightSecondary,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UserAvatar(status.displayName, status.backgroundHex, size = 36.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(status.displayName, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                        Text("@${status.username}", color = GlassCyan, style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { viewingStatus = null }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    if (!status.mediaThumb.isNullOrBlank()) {
                        val bmp = remember(status.mediaThumb) {
                            runCatching {
                                val bytes = Base64.decode(status.mediaThumb, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                            }.getOrNull()
                        }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "Status photo",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                    if (status.textContent.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            runCatching { Color(android.graphics.Color.parseColor(status.backgroundHex)) }.getOrDefault(GlassPurple),
                                            MidnightPrimary
                                        )
                                    )
                                )
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(status.textContent, color = Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Visibility, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("${status.viewerUids.size} views • Expires in 24h", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        listOf("❤️", "🔥", "👏", "😮").forEach { emoji ->
                            val count = status.reactions[emoji]?.size ?: 0
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0x1EFFFFFF))
                                    .clickable { onReactStatus(status, emoji) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(if (count > 0) "$emoji $count" else emoji, color = TextPrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingStatus = null }) { Text("Close", color = GlassCyan) }
            }
        )
    }
}

@Composable
private fun StatusRowCard(
    status: StatusUpdate,
    isMine: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val timeStr = remember(status.createdAt) {
        status.createdAt?.toDate()?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(it) } ?: "Just now"
    }
    GlassCard(cornerRadius = 18.dp, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .border(2.dp, Brush.linearGradient(listOf(GlassPurple, GlassCyan)), CircleShape)
                    .padding(3.dp)
            ) {
                UserAvatar(
                    displayName = status.displayName,
                    avatarColorHex = status.backgroundHex,
                    avatarThumbB64 = status.mediaThumb,
                    size = 44.dp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(if (isMine) "My Status" else status.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    "@${status.username} • $timeStr • ${status.viewerUids.size} views",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete status", tint = CrimsonDanger)
                }
            }
        }
    }
}

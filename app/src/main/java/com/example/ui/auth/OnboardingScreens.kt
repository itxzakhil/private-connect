package com.example.ui.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.UserAccount
import com.example.data.repository.AccountRepository
import com.example.ui.theme.AvatarPaletteHex
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.EmeraldSecure
import com.example.ui.theme.GlassBackground
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassCyan
import com.example.ui.theme.GlassPrimaryButton
import com.example.ui.theme.GlassTextField
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UserAvatar
import com.example.ui.util.ImageUtils
import kotlinx.coroutines.delay

@Composable
fun OnboardingFlowScreen(
    account: UserAccount,
    isSaving: Boolean,
    errorMessage: String?,
    onCheckUsername: suspend (String) -> Result<Boolean>,
    onCompleteProfile: (username: String, displayName: String, bio: String, avatarThumb: String?, avatarColorHex: String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) } // 0 = Username Creation, 1 = Profile Setup
    var username by remember { mutableStateOf("") }
    var usernameAvailable by remember { mutableStateOf<Boolean?>(null) }
    var usernameChecking by remember { mutableStateOf(false) }
    var usernameError by remember { mutableStateOf<String?>(null) }

    var displayName by remember(account.userId) { mutableStateOf(account.displayName) }
    var bio by remember { mutableStateOf("Chat Freely. Stay Private.") }
    var avatarColorHex by remember { mutableStateOf(AvatarPaletteHex.first()) }
    var avatarThumb by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            avatarThumb = ImageUtils.compressUriToBase64(context, uri)
        }
    }

    LaunchedEffect(username) {
        val clean = username.trim().lowercase().removePrefix("@")
        if (clean.isEmpty()) {
            usernameAvailable = null
            usernameError = null
            return@LaunchedEffect
        }
        if (!AccountRepository.USERNAME_REGEX.matches(clean)) {
            usernameAvailable = false
            usernameError = "3-24 lowercase letters, numbers, or underscores only"
            return@LaunchedEffect
        }
        usernameChecking = true
        usernameError = null
        delay(350)
        val res = onCheckUsername(clean)
        usernameChecking = false
        res.onSuccess { available ->
            usernameAvailable = available
            usernameError = if (!available) "@$clean is already taken" else null
        }.onFailure { err ->
            usernameAvailable = false
            usernameError = err.message ?: "Unable to verify username"
        }
    }

    GlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step == 1) {
                    IconButton(onClick = { step = 0 }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                } else {
                    Spacer(modifier = Modifier.width(48.dp))
                }
                Text(
                    text = if (step == 0) "Step 1 of 2 • Identity" else "Step 2 of 2 • Profile",
                    style = MaterialTheme.typography.labelMedium,
                    color = GlassCyan
                )
                TextButton(onClick = onSignOut) {
                    Text("Switch Account", color = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            GlassCard(
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                cornerRadius = 26.dp,
                highlightBorder = true
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (step == 0) {
                        Text(
                            text = "Claim Your @Username",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Others find and message you via @username or your PrivateConnect ID — never your Gmail.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x1836D9FF))
                                .border(1.dp, GlassCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Assigned Private ID: ${account.privateId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = GlassCyan
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        GlassTextField(
                            value = username,
                            onValueChange = { input ->
                                username = input.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }.take(24)
                            },
                            label = "Unique Username",
                            placeholder = "khushi123",
                            prefixText = "@",
                            isError = usernameError != null,
                            supportingText = usernameError ?: if (usernameAvailable == true) "@$username is available!" else "3-24 characters: a-z, 0-9, _",
                            trailingIcon = {
                                when {
                                    usernameChecking -> CircularProgressIndicator(Modifier.size(20.dp), color = GlassCyan, strokeWidth = 2.dp)
                                    usernameAvailable == true -> Icon(Icons.Filled.CheckCircle, contentDescription = "Available", tint = EmeraldSecure)
                                    usernameError != null -> Icon(Icons.Filled.ErrorOutline, contentDescription = "Unavailable", tint = CrimsonDanger)
                                }
                            },
                            modifier = Modifier.testTag("username_input")
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        GlassPrimaryButton(
                            text = "Continue to Profile Setup",
                            enabled = usernameAvailable == true && !usernameChecking,
                            onClick = { step = 1 },
                            modifier = Modifier.fillMaxWidth().testTag("username_next_button")
                        )
                    } else {
                        Text(
                            text = "Set Up Your Profile",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "@$username • ${account.privateId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GlassCyan
                        )
                        Spacer(modifier = Modifier.height(20.dp))

                        Box(
                            modifier = Modifier.clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            UserAvatar(
                                displayName = displayName.ifBlank { "P" },
                                avatarColorHex = avatarColorHex,
                                avatarThumbB64 = avatarThumb,
                                size = 92.dp
                            )
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(GlassCyan)
                                    .border(2.dp, Color(0xFF0B1020), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AddAPhoto,
                                    contentDescription = "Choose photo",
                                    tint = Color(0xFF0B1020),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AvatarPaletteHex.forEach { hex ->
                                val color = Color(android.graphics.Color.parseColor(hex))
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (avatarColorHex == hex) 2.5.dp else 1.dp,
                                            color = if (avatarColorHex == hex) Color.White else Color.White.copy(alpha = 0.25f),
                                            shape = CircleShape
                                        )
                                        .clickable { avatarColorHex = hex }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))
                        GlassTextField(
                            value = displayName,
                            onValueChange = { displayName = it.take(50) },
                            label = "Display Name",
                            placeholder = "Khushi",
                            modifier = Modifier.testTag("display_name_input")
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        GlassTextField(
                            value = bio,
                            onValueChange = { bio = it.take(200) },
                            label = "About / Bio",
                            placeholder = "Available for encrypted chat",
                            singleLine = false,
                            modifier = Modifier.testTag("bio_input")
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(EmeraldSecure.copy(alpha = 0.12f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = EmeraldSecure, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Device E2EE Identity Key Ready", style = MaterialTheme.typography.labelMedium, color = EmeraldSecure)
                                Text(
                                    text = account.keyFingerprint.take(29) + "...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(errorMessage, color = CrimsonDanger, style = MaterialTheme.typography.bodySmall)
                        }

                        Spacer(modifier = Modifier.height(22.dp))
                        GlassPrimaryButton(
                            text = if (isSaving) "Creating Encrypted Profile..." else "Enter PrivateConnect",
                            enabled = !isSaving && displayName.isNotBlank(),
                            onClick = {
                                onCompleteProfile(username, displayName, bio, avatarThumb, avatarColorHex)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("complete_onboarding_button")
                        )
                    }
                }
            }
        }
    }
}

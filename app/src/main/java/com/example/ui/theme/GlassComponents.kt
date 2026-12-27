package com.example.ui.theme

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

@Composable
fun GlassBackground(
    modifier: Modifier = Modifier,
    showAuraImage: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "glass_aura")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_shift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF070B1A), MidnightSecondary, Color(0xFF090F22))
                )
            )
    ) {
        if (showAuraImage) {
            Image(
                painter = painterResource(id = R.drawable.img_glass_aura_1796741159870),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.30f),
                contentScale = ContentScale.Crop
            )
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Top-left luminous purple orb
            val p1 = Offset(size.width * (0.14f + 0.16f * shift), size.height * (0.12f + 0.05f * shift))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(GlassPurple.copy(alpha = 0.42f), Color.Transparent),
                    center = p1,
                    radius = size.width * 0.72f
                ),
                center = p1,
                radius = size.width * 0.72f
            )
            // Bottom-right luminous cyan orb
            val p2 = Offset(size.width * (0.86f - 0.18f * shift), size.height * (0.80f - 0.08f * shift))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(GlassCyan.copy(alpha = 0.34f), Color.Transparent),
                    center = p2,
                    radius = size.width * 0.68f
                ),
                center = p2,
                radius = size.width * 0.68f
            )
            // Mid accent emerald prism orb for liquid-glass depth
            val p3 = Offset(size.width * (0.50f + 0.18f * (1f - shift)), size.height * 0.44f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(EmeraldSecure.copy(alpha = 0.14f), Color.Transparent),
                    center = p3,
                    radius = size.width * 0.48f
                ),
                center = p3,
                radius = size.width * 0.48f
            )
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    highlightBorder: Boolean = false,
    backgroundColor: Color = GlassSurface,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (highlightBorder) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.55f),
                GlassCyan.copy(alpha = 0.72f),
                GlassPurple.copy(alpha = 0.62f),
                Color.White.copy(alpha = 0.22f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.34f),
                GlassBorder,
                GlassCyan.copy(alpha = 0.16f),
                Color.White.copy(alpha = 0.08f)
            )
        )
    }

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (backgroundColor.alpha + 0.07f).coerceAtMost(0.24f)),
                        backgroundColor.copy(alpha = (backgroundColor.alpha + 0.02f).coerceAtMost(0.28f)),
                        MidnightSecondary.copy(alpha = 0.36f)
                    )
                )
            )
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickableModifier)
    ) {
        // Subtle specular top-edge glass shimmer line
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = cornerRadius * 0.6f)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (highlightBorder) 0.52f else 0.32f),
                            Color.Transparent
                        )
                    )
                )
        )
        content()
    }
}

@Composable
fun GlassPillBadge(
    text: String,
    accentColor: Color,
    icon: ImageVector? = null,
    showDot: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(
                Brush.horizontalGradient(
                    listOf(accentColor.copy(alpha = 0.22f), Color(0x1EFFFFFF))
                )
            )
            .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = accentColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun GlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp,
    tint: Color = Color.White,
    containerBrush: Brush = Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f))
    ),
    borderColor: Color = Color.White.copy(alpha = 0.36f)
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerBrush)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size((size.value * 0.44f).dp.coerceIn(18.dp, 28.dp))
        )
    }
}

@Composable
fun PrivateConnectLogo(
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(listOf(GlassPurple, GlassCyan)),
                shape = RoundedCornerShape(size * 0.28f)
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_privateconnect_emblem_1796741159549),
            contentDescription = "PrivateConnect Logo",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
fun GlassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(
                if (enabled) {
                    Brush.horizontalGradient(listOf(GlassPurple, Color(0xFF5488FF), GlassCyan))
                } else {
                    Brush.horizontalGradient(listOf(GlassPurple.copy(alpha = 0.35f), GlassCyan.copy(alpha = 0.35f)))
                }
            )
            .border(1.dp, Color.White.copy(alpha = 0.36f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) Color.White else Color.White.copy(alpha = 0.55f)
        )
    }
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    prefixText: String? = null,
    singleLine: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = TextSecondary) },
        placeholder = if (placeholder.isNotEmpty()) {
            { Text(placeholder, color = TextMuted) }
        } else null,
        prefix = if (prefixText != null) {
            { Text(prefixText, color = GlassCyan, fontWeight = FontWeight.SemiBold) }
        } else null,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        singleLine = singleLine,
        isError = isError,
        supportingText = if (supportingText != null) {
            {
                Text(
                    text = supportingText,
                    color = if (isError) CrimsonDanger else TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        } else null,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedContainerColor = Color(0x20FFFFFF),
            unfocusedContainerColor = Color(0x14FFFFFF),
            focusedBorderColor = GlassCyan,
            unfocusedBorderColor = GlassBorder,
            errorBorderColor = CrimsonDanger,
            cursorColor = GlassCyan
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun UserAvatar(
    displayName: String,
    avatarColorHex: String?,
    avatarThumbB64: String? = null,
    size: Dp = 48.dp,
    isOnline: Boolean = false,
    modifier: Modifier = Modifier
) {
    val parsedColor = remember(avatarColorHex) {
        runCatching { Color(android.graphics.Color.parseColor(avatarColorHex ?: "#7957FF")) }
            .getOrDefault(GlassPurple)
    }
    val bitmap = remember(avatarThumbB64) {
        if (avatarThumbB64.isNullOrBlank()) null
        else runCatching {
            val bytes = Base64.decode(avatarThumbB64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(parsedColor, GlassCyan.copy(alpha = 0.85f))
                    )
                )
                .border(1.5.dp, Color.White.copy(alpha = 0.36f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "$displayName avatar",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(
                    text = initial,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.42f).sp,
                    fontFamily = DisplayFontFamily
                )
            }
        }
        if (isOnline) {
            Box(
                modifier = Modifier
                    .size(size * 0.28f)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(EmeraldSecure)
                    .border(2.dp, MidnightPrimary, CircleShape)
            )
        }
    }
}

@Composable
fun EncryptionBadge(
    label: String = "E2EE Verified",
    modifier: Modifier = Modifier
) {
    GlassPillBadge(
        text = label,
        accentColor = EmeraldSecure,
        icon = Icons.Filled.Lock,
        modifier = modifier
    )
}

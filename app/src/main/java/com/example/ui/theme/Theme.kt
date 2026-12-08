package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val PrivateConnectColorScheme = darkColorScheme(
    primary = GlassPurple,
    onPrimary = Color.White,
    primaryContainer = MidnightElevated,
    onPrimaryContainer = TextPrimary,
    secondary = GlassCyan,
    onSecondary = MidnightPrimary,
    secondaryContainer = Color(0xFF132E4B),
    onSecondaryContainer = GlassCyanSoft,
    tertiary = EmeraldSecure,
    onTertiary = MidnightPrimary,
    background = MidnightPrimary,
    onBackground = TextPrimary,
    surface = MidnightSecondary,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF1C2442),
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    error = CrimsonDanger,
    onError = Color.White
)

private val PrivateConnectShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun PrivateConnectTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PrivateConnectColorScheme,
        typography = PrivateConnectTypography,
        shapes = PrivateConnectShapes,
        content = content
    )
}

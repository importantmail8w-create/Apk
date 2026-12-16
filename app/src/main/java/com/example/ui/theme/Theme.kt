package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PrismDarkColorScheme = darkColorScheme(
    primary = PrismCyan,
    onPrimary = CosmicVoid,
    primaryContainer = ColorTokens.CyanContainer,
    onPrimaryContainer = PrismCyan,
    secondary = PrismMagenta,
    onSecondary = TextPrimary,
    secondaryContainer = ColorTokens.MagentaContainer,
    onSecondaryContainer = PrismMagenta,
    tertiary = PrismGold,
    onTertiary = CosmicVoid,
    tertiaryContainer = ColorTokens.GoldContainer,
    onTertiaryContainer = PrismGold,
    background = CosmicVoid,
    onBackground = TextPrimary,
    surface = CosmicSurface,
    onSurface = TextPrimary,
    surfaceVariant = CosmicSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = CosmicCardBorder,
    error = PrismCoral,
    onError = TextPrimary
)

private object ColorTokens {
    val CyanContainer = androidx.compose.ui.graphics.Color(0xFF0A3248)
    val MagentaContainer = androidx.compose.ui.graphics.Color(0xFF421232)
    val GoldContainer = androidx.compose.ui.graphics.Color(0xFF3D2C05)
}

val PrismShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PrismBlockTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PrismDarkColorScheme,
        typography = AppTypography,
        shapes = PrismShapes,
        content = content
    )
}

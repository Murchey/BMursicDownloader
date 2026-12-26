package com.bmursic.bmusicdownloader.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Pine,
    onPrimary = Color.White,
    primaryContainer = MintMist,
    onPrimaryContainer = PineDeep,
    secondary = Tangerine,
    onSecondary = Color.White,
    secondaryContainer = Apricot,
    onSecondaryContainer = ApricotDeep,
    tertiary = Lagoon,
    onTertiary = Color.White,
    tertiaryContainer = LagoonMist,
    onTertiaryContainer = Color(0xFF07343E),
    background = Cream,
    onBackground = Ink,
    surface = Cream,
    onSurface = Ink,
    surfaceVariant = Sand,
    onSurfaceVariant = MutedInk,
    outline = OutlineWarm,
    outlineVariant = OutlineSoft,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorMist,
    onErrorContainer = Color(0xFF410002),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9F4EC),
    surfaceContainer = SandLight,
    surfaceContainerHigh = SandHigh,
    surfaceContainerHighest = Color(0xFFE8E0D4),
    scrim = Color(0xFF000000),
)

private val DarkColors = darkColorScheme(
    primary = DarkPine,
    onPrimary = DarkOnPine,
    primaryContainer = DarkMint,
    onPrimaryContainer = Color(0xFFB5EED3),
    secondary = DarkApricot,
    onSecondary = Color(0xFF4E250E),
    secondaryContainer = DarkApricotContainer,
    onSecondaryContainer = Color(0xFFFFDCC7),
    tertiary = DarkLagoon,
    onTertiary = Color(0xFF00363F),
    tertiaryContainer = DarkLagoonContainer,
    onTertiaryContainer = Color(0xFFBDECF6),
    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkBackground,
    onSurface = DarkText,
    surfaceVariant = Color(0xFF3E4A41),
    onSurfaceVariant = DarkMuted,
    outline = Color(0xFF89968C),
    outlineVariant = Color(0xFF3D4A41),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    surfaceContainerLowest = Color(0xFF0B100D),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = Color(0xFF1C2620),
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    scrim = Color(0xFF000000),
)

private val BMusicDownloaderShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(38.dp),
)

@Composable
fun BMusicDownloaderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = BMusicDownloaderTypography,
        shapes = BMusicDownloaderShapes,
        content = content,
    )
}


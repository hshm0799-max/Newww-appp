package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = CeruleanPrimary,
    onPrimary = PureWhite,
    primaryContainer = PaleAquaContainer,
    onPrimaryContainer = DeepSlateTeal,
    secondary = MonsoonEmerald,
    onSecondary = PureWhite,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = EmeraldDark,
    tertiary = LuminousAqua,
    onTertiary = PureWhite,
    tertiaryContainer = MistAqua,
    onTertiaryContainer = DeepSlateTeal,
    error = TerracottaAlert,
    onError = PureWhite,
    errorContainer = TerracottaContainer,
    onErrorContainer = TerracottaAlert,
    background = AlabasterSurface,
    onBackground = InkDark,
    surface = PureWhite,
    onSurface = InkDark,
    surfaceVariant = SoftMintSurface,
    onSurfaceVariant = InkMuted,
    outline = SurfaceBorderLight,
    outlineVariant = SoftMintSurface
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnPrimary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkSecondary,
    tertiary = LuminousAqua,
    onTertiary = DarkOnPrimary,
    tertiaryContainer = DarkCardHigh,
    onTertiaryContainer = DarkOnPrimaryContainer,
    error = DarkAlert,
    onError = DarkOnPrimary,
    errorContainer = DarkAlertContainer,
    onErrorContainer = DarkAlert,
    background = DarkSurface,
    onBackground = DarkText,
    surface = DarkCard,
    onSurface = DarkText,
    surfaceVariant = DarkCardHigh,
    onSurfaceVariant = DarkTextMuted,
    outline = DarkBorder,
    outlineVariant = DarkCardHigh
)

val JalRakshaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JalRakshaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = JalRakshaTypography,
        shapes = JalRakshaShapes,
        content = content
    )
}

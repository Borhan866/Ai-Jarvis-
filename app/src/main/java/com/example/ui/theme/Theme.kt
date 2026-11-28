package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val OpenJarvisDarkColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = Color.White,
    primaryContainer = DeepVioletContainer,
    onPrimaryContainer = OnDeepVioletContainer,
    secondary = OrchidGlow,
    onSecondary = CanvasVoid,
    secondaryContainer = CardPlumBright,
    onSecondaryContainer = OnDeepVioletContainer,
    tertiary = EmeraldReady,
    onTertiary = CanvasVoid,
    tertiaryContainer = EmeraldPillDark,
    onTertiaryContainer = EmeraldOnPillDark,
    background = CanvasVoid,
    onBackground = TextPrimaryDark,
    surface = CanvasDeep,
    onSurface = TextPrimaryDark,
    surfaceVariant = CardPlumElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = CanvasVoid,
    surfaceContainerLow = CanvasDeep,
    surfaceContainer = CardPlum,
    surfaceContainerHigh = CardPlumElevated,
    surfaceContainerHighest = CardPlumBright,
    outline = VioletBorder,
    outlineVariant = VioletBorderSubtle,
    error = CoralAlert,
    onError = CanvasVoid,
    errorContainer = CoralContainerDark,
    onErrorContainer = Color(0xFFFFD9DF)
)

private val OpenJarvisLightColorScheme = lightColorScheme(
    primary = VioletPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = VioletContainerLight,
    onPrimaryContainer = VioletOnContainerLight,
    secondary = OrchidSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFAE8FF),
    onSecondaryContainer = Color(0xFF701A75),
    tertiary = EmeraldTertiaryLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    background = LightCanvas,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAF8FF),
    surfaceContainer = Color(0xFFF3EFFB),
    surfaceContainerHigh = Color(0xFFE9E2F8),
    surfaceContainerHighest = Color(0xFFDCD3F2),
    outline = LightOutline,
    outlineVariant = Color(0xFFE9E2F8),
    error = Color(0xFFE11D48),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF881337)
)

val OpenJarvisShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun OpenJarvisTheme(
    themeMode: String = "Dark",
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        "Light" -> false
        "System" -> isSystemInDarkTheme()
        else -> true
    }
    val colorScheme = if (useDark) OpenJarvisDarkColorScheme else OpenJarvisLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = OpenJarvisTypography,
        shapes = OpenJarvisShapes,
        content = content
    )
}

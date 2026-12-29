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

private val LightColors = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = TealOnContainerLight,
    secondary = SageSecondary,
    onSecondary = Color.White,
    secondaryContainer = SageContainerLight,
    onSecondaryContainer = SageOnContainerLight,
    tertiary = AmberTertiary,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = AmberOnContainerLight,
    error = CoralError,
    onError = Color.White,
    errorContainer = CoralContainerLight,
    onErrorContainer = CoralOnContainerLight,
    background = MintBackgroundLight,
    onBackground = SlateTextLight,
    surface = Color.White,
    onSurface = SlateTextLight,
    surfaceVariant = MintSurfaceVariantLight,
    onSurfaceVariant = SlateMutedLight,
    outline = OutlineLight,
    outlineVariant = Color(0xFFD9E6E4),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F6F5),
    surfaceContainer = Color(0xFFEAF3F1),
    surfaceContainerHigh = Color(0xFFE1ECEA),
    surfaceContainerHighest = Color(0xFFD7E5E3),
)

private val DarkColors = darkColorScheme(
    primary = TealPrimaryLight,
    onPrimary = TealOnPrimaryDark,
    primaryContainer = TealContainerDark,
    onPrimaryContainer = TealOnContainerDark,
    secondary = SageSecondaryDark,
    onSecondary = Color(0xFF0A322B),
    secondaryContainer = SageContainerDark,
    onSecondaryContainer = SageOnContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = Color(0xFF422500),
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = AmberOnContainerDark,
    error = CoralErrorDark,
    onError = Color(0xFF690005),
    errorContainer = CoralContainerDark,
    onErrorContainer = CoralOnContainerDark,
    background = DeepBackgroundDark,
    onBackground = LightTextDark,
    surface = DeepSurfaceDark,
    onSurface = LightTextDark,
    surfaceVariant = DeepSurfaceVariantDark,
    onSurfaceVariant = MutedTextDark,
    outline = OutlineDark,
    outlineVariant = Color(0xFF233636),
    surfaceContainerLowest = Color(0xFF0A1212),
    surfaceContainerLow = Color(0xFF121E1E),
    surfaceContainer = Color(0xFF162424),
    surfaceContainerHigh = Color(0xFF1C2D2D),
    surfaceContainerHighest = Color(0xFF223636),
)

val JagaAnakShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun JagaAnakTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        typography = JagaAnakTypography,
        shapes = JagaAnakShapes,
        content = content
    )
}

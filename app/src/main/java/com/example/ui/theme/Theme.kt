package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = IosBlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0A2E5C),
    onPrimaryContainer = Color(0xFFCCE5FF),
    secondary = IosGreenDark,
    onSecondary = Color(0xFF00260B),
    secondaryContainer = Color(0xFF0A3818),
    onSecondaryContainer = Color(0xFFC2F7CE),
    tertiary = IosIndigoDark,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF232259),
    onTertiaryContainer = Color(0xFFE0DFFF),
    background = IosDarkBg,
    onBackground = IosDarkLabelPrimary,
    surface = IosDarkBg,
    onSurface = IosDarkLabelPrimary,
    surfaceVariant = IosDarkCardElevated,
    onSurfaceVariant = IosDarkLabelSecondary,
    surfaceContainerLowest = IosDarkBg,
    surfaceContainerLow = Color(0xFF141416),
    surfaceContainer = IosDarkCard,
    surfaceContainerHigh = IosDarkCardElevated,
    surfaceContainerHighest = IosDarkCardHigh,
    outline = IosDarkSeparator,
    outlineVariant = IosDarkSeparator,
    error = IosRedDark,
    onError = Color.White,
)

private val LightColorScheme = lightColorScheme(
    primary = IosBlueLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEEFF),
    onPrimaryContainer = Color(0xFF003166),
    secondary = IosGreenLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD4F8DD),
    onSecondaryContainer = Color(0xFF003A10),
    tertiary = IosIndigoLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE3E2FF),
    onTertiaryContainer = Color(0xFF1B1966),
    background = IosLightBg,
    onBackground = IosLightLabelPrimary,
    surface = IosLightBg,
    onSurface = IosLightLabelPrimary,
    surfaceVariant = IosLightCardElevated,
    onSurfaceVariant = IosLightLabelSecondary,
    surfaceContainerLowest = IosLightCard,
    surfaceContainerLow = Color(0xFFF9F9FB),
    surfaceContainer = IosLightCard,
    surfaceContainerHigh = IosLightCardElevated,
    surfaceContainerHighest = IosLightCardHigh,
    outline = IosLightSeparator,
    outlineVariant = IosLightSeparator,
    error = IosRedLight,
    onError = Color.White,
)

val IosShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun TNotFTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = IosShapes,
        content = content,
    )
}

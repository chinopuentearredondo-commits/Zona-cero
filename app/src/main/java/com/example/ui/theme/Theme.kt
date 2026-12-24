package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val ZonaCeroColorScheme = darkColorScheme(
    primary = GeigerGreen,
    onPrimary = TacticalBg,
    primaryContainer = GeigerGreenDim,
    onPrimaryContainer = GeigerGreen,
    secondary = GeigerAmber,
    onSecondary = TacticalBg,
    secondaryContainer = MilitaryOliveDark,
    onSecondaryContainer = TacticalText,
    tertiary = WaterBlue,
    onTertiary = TacticalBg,
    background = TacticalBg,
    onBackground = TacticalText,
    surface = TacticalSurface,
    onSurface = TacticalText,
    surfaceVariant = TacticalSurfaceVariant,
    onSurfaceVariant = TacticalTextMuted,
    error = GeigerRed,
    onError = TacticalText,
    outline = TacticalBorder,
)

private val TacticalShapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(10.dp),
)

@Composable
fun ZonaCeroTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ZonaCeroColorScheme,
        typography = Typography,
        shapes = TacticalShapes,
        content = content,
    )
}

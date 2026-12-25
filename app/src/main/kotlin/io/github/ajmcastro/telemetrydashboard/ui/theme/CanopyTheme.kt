package io.github.ajmcastro.telemetrydashboard.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val night = darkColorScheme(
    background = Color(0xFF0B1620),
    surface = Color(0xFF0B1620),
    surfaceContainer = Color(0xFF14232F),
    surfaceContainerHighest = Color(0xFF263A49),
    onBackground = Color(0xFFF2F6F8),
    onSurface = Color(0xFFF2F6F8),
    onSurfaceVariant = Color(0xFFA9BBC6),
    primary = Color(0xFF5CC8E8),
    onPrimary = Color(0xFF05202A),
    tertiary = Color(0xFFFFB454),
    outline = Color(0xFF5F7583),
)

private val day = lightColorScheme(
    background = Color(0xFFE6EEF2),
    surface = Color(0xFFE6EEF2),
    surfaceContainer = Color(0xFFF8FBFC),
    surfaceContainerHighest = Color(0xFFCBD9E0),
    onBackground = Color(0xFF0A1C26),
    onSurface = Color(0xFF0A1C26),
    onSurfaceVariant = Color(0xFF3F5663),
    primary = Color(0xFF00617A),
    onPrimary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF8A4B00),
    outline = Color(0xFF6B828F),
)

/** Colours of the parked screens. Day and night follow the car. The third colour means "attention" and nothing else. */
@Composable
fun CanopyTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) night else day, content = content)

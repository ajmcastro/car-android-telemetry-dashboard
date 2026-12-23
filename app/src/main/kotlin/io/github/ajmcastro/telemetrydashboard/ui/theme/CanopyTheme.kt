package io.github.ajmcastro.telemetrydashboard.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val night = darkColorScheme(
    background = Color(0xFF0B1620),
    surface = Color(0xFF0B1620),
    surfaceContainer = Color(0xFF14232F),
    onBackground = Color(0xFFF2F6F8),
    onSurface = Color(0xFFF2F6F8),
    onSurfaceVariant = Color(0xFFA9BBC6),
    primary = Color(0xFF5CC8E8),
    onPrimary = Color(0xFF05202A),
    outline = Color(0xFF5F7583),
)

/** Colours of the parked screens. The day theme follows with the dashboard. */
@Composable
fun CanopyTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = night, content = content)

package app.rainisland.launcher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val RainColors = darkColorScheme(
    primary = Color(0xFF7DDBB6),
    onPrimary = Color(0xFF083028),
    background = Color.Transparent,
    surface = Color(0xFF10181E),
    onSurface = Color(0xFFF3F6F5),
    onSurfaceVariant = Color(0xFFB7C4C0),
)

@Composable
fun RainTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RainColors,
        content = content,
    )
}

package app.rainisland.island.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Tokens from the Vitor Hesse brand book v2.2.
object Brand {
    val Paper = Color(0xFFF2F2F2)
    val Surface = Color(0xFFFFFFFF)
    val Night = Color(0xFF1B2340)
    val Slate = Color(0xFF5A6178)
    val Mist = Color(0xFFDADCE3)
    val Rainlight = Color(0xFF4F5BD5)
    val Pink = Color(0xFFE0457F)

    val Midnight = Color(0xFF0F0F12)
    val SurfaceDark = Color(0xFF17171B)
    val Fog = Color(0xFFECECEF)
    val SlateDark = Color(0xFF9A9BA6)
    val MistDark = Color(0xFF26262B)
    val RainlightDark = Color(0xFF9AA3FF)
    val PinkDark = Color(0xFFF58AB4)
}

private val Light = lightColorScheme(
    primary = Brand.Rainlight,
    onPrimary = Color.White,
    background = Brand.Paper,
    onBackground = Brand.Night,
    surface = Brand.Surface,
    onSurface = Brand.Night,
    onSurfaceVariant = Brand.Slate,
    outline = Brand.Mist,
    tertiary = Brand.Pink,
)

private val Dark = darkColorScheme(
    primary = Brand.RainlightDark,
    onPrimary = Brand.Midnight,
    background = Brand.Midnight,
    onBackground = Brand.Fog,
    surface = Brand.SurfaceDark,
    onSurface = Brand.Fog,
    onSurfaceVariant = Brand.SlateDark,
    outline = Brand.MistDark,
    tertiary = Brand.PinkDark,
)

@Composable
fun RainTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        content = content,
    )
}

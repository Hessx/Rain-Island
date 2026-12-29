package app.rainisland.island.ui

import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import app.rainisland.island.EventKind

/** Every island color in one place. The shell stays pure black; color means "what is this?". */
object IslandStyle {
    val Shell = Color.Black
    val Raised = Color(0xFF1C1C22)
    val Track = Color(0xFF34343D)
    val Text = Color(0xFFF5F5F8)
    val TextSoft = Color(0xFFB4B7CA)

    fun accent(kind: EventKind): Color = when (kind) {
        EventKind.Music -> Color(0xFFA48BFF)
        EventKind.Trip -> Color(0xFFFF9D42)
        EventKind.Match -> Color(0xFF5FD38A)
        EventKind.Timer -> Color(0xFFFFC14D)
        EventKind.Device -> Color(0xFF74ADFF)
        EventKind.Call -> Color(0xFF30D158)
        EventKind.Message -> Brand.RainlightDark
    }
}

/** A thin colored edge along the bottom. The top stays black, so the camera still disappears. */
internal fun Modifier.accentEdge(color: Color, shape: Shape): Modifier = border(
    width = 1.dp,
    brush = Brush.verticalGradient(0.35f to Color.Transparent, 1f to color.copy(alpha = 0.55f)),
    shape = shape,
)

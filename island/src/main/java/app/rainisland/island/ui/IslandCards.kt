package app.rainisland.island.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rainisland.island.Extra
import app.rainisland.island.IslandEvent
import app.rainisland.island.IslandState
import app.rainisland.island.Playback
import kotlinx.coroutines.delay

/** Leaves room for the camera at the top of every open card. */
private val CardPadding = Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 16.dp)

private fun open(e: IslandEvent) {
    e.onOpen?.invoke()
    IslandState.collapse()
}

@Composable
internal fun MusicCard(e: IslandEvent) {
    val accent = IslandStyle.accent(e.kind)
    Column(CardPadding, verticalArrangement = Arrangement.SpaceBetween) {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = e.onOpen != null) { open(e) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val art = e.art
            if (art != null) {
                Image(
                    remember(art) { art.asImageBitmap() }, contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)),
                )
            } else {
                AppDot(e, 56.dp)
            }
            TitleAndText(e, Modifier.weight(1f))
        }
        e.playback?.takeIf { it.durationMs > 0 }?.let { SongProgress(it, accent) }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val playing = e.playback?.playing != false
            // The card stays open, so you can skip several songs in a row.
            IconButton("Previous", { drawSkip(forward = false) }) { e.onPrevious?.invoke() }
            IconButton(if (playing) "Pause" else "Play", { if (playing) drawPause() else drawPlay() }, accent) { e.onPrimary?.invoke() }
            IconButton("Next", { drawSkip(forward = true) }) { e.onSecondary?.invoke() }
        }
    }
}

@Composable
private fun SongProgress(p: Playback, accent: Color) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(p) {
        now = SystemClock.elapsedRealtime()
        while (p.playing) {
            delay(500)
            now = SystemClock.elapsedRealtime()
        }
    }
    val at = p.positionAt(now)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Small(clock(at))
        AccentBar(at.toFloat() / p.durationMs, accent, Modifier.weight(1f))
        Small(clock(p.durationMs))
    }
}

private fun clock(ms: Long): String = "%d:%02d".format(ms / 60_000, ms / 1_000 % 60)

/** A ride or a delivery. The arrival time is the biggest thing on the card. */
@Composable
internal fun TripCard(e: IslandEvent) {
    Column(
        CardPadding.clickable(enabled = e.onOpen != null) { open(e) },
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AppDot(e, 48.dp)
            TitleAndText(e, Modifier.weight(1f))
            if (e.detail.isNotEmpty()) Text(e.detail, color = IslandStyle.Text, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        }
        // Only when the app reports real progress. No made-up bar.
        e.progress?.let { AccentBar(it, IslandStyle.accent(e.kind)) }
    }
}

@Composable
internal fun MatchCard(e: IslandEvent, m: Extra.Match) {
    Column(CardPadding, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Team(m.home, Modifier.weight(1f))
            Text(if (m.homeGoals != null && m.awayGoals != null) "${m.homeGoals} – ${m.awayGoals}" else "vs", color = IslandStyle.Text, fontSize = 38.sp, fontWeight = FontWeight.Bold)
            Team(m.away, Modifier.weight(1f))
        }
        Text(m.clock, color = IslandStyle.accent(e.kind), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        if (e.text.isNotEmpty()) Small(e.text)
    }
}

@Composable
private fun Team(name: String, modifier: Modifier) =
    Text(name, modifier, color = IslandStyle.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2)

/** Shows only the batteries the device really reports. */
@Composable
internal fun DeviceCard(e: IslandEvent, d: Extra.Device) {
    Column(CardPadding, verticalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AppDot(e, 40.dp)
            TitleAndText(e, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf("Battery" to d.single, "Left" to d.left, "Right" to d.right, "Case" to d.case).forEach { (name, level) ->
                if (level != null) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row {
                        Small(name, Modifier.weight(1f))
                        Text("$level%", color = IslandStyle.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    AccentBar(level / 100f, if (level <= 20) Color(0xFFFF6B5E) else IslandStyle.accent(e.kind))
                }
            }
        }
    }
}

// ---- Pieces the cards share ----

@Composable
private fun TitleAndText(e: IslandEvent, modifier: Modifier) = Column(modifier) {
    Text(e.title, color = IslandStyle.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (e.text.isNotEmpty()) Text(e.text, color = IslandStyle.TextSoft, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Small(text: String, modifier: Modifier = Modifier) = Text(text, modifier, color = IslandStyle.TextSoft, fontSize = 13.sp)

@Composable
internal fun AccentBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(IslandStyle.Track)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(color))
    }
}

@Composable
private fun IconButton(label: String, icon: DrawScope.() -> Unit, fill: Color = Color.Transparent, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(fill)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Canvas(Modifier.size(20.dp)) { icon() } }
}

private fun DrawScope.triangle(left: Float, right: Float, color: Color) = drawPath(
    Path().apply { moveTo(left, 0f); lineTo(right, size.height / 2); lineTo(left, size.height); close() }, color,
)

private fun DrawScope.drawPlay() = triangle(size.width * 0.18f, size.width, Color.Black)

private fun DrawScope.drawPause() = listOf(0.12f, 0.60f).forEach {
    drawRoundRect(Color.Black, Offset(size.width * it, 0f), Size(size.width * 0.28f, size.height), CornerRadius(size.width * 0.08f))
}

private fun DrawScope.drawSkip(forward: Boolean) {
    val w = size.width
    if (forward) { triangle(0f, w / 2, IslandStyle.Text); triangle(w / 2, w, IslandStyle.Text) }
    else { triangle(w / 2, 0f, IslandStyle.Text); triangle(w, w / 2, IslandStyle.Text) }
}

package app.rainisland.island.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rainisland.island.Permissions
import app.rainisland.island.motion.MotionTokens
import app.rainisland.island.DemoEvents
import app.rainisland.island.IslandState
import app.rainisland.island.service.RainTimer
import app.rainisland.island.service.RideLog
import app.rainisland.island.service.ScoreSettings

private data class SetupStep(
    val title: String,
    val body: String,
    val done: Boolean,
    val action: String,
    val intent: Intent,
)

@Composable
fun OnboardingScreen() {
    val ctx = LocalContext.current
    // Re-check permissions every time the user comes back from Settings.
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        tick++
        onPauseOrDispose { }
    }
    val status by IslandState.status.collectAsStateWithLifecycle()

    val notif = remember(tick) { Permissions.hasNotificationAccess(ctx) }
    val overlay = remember(tick) { Permissions.hasOverlayService(ctx) }
    val battery = remember(tick) { Permissions.ignoresBatteryLimits(ctx) }

    val steps = listOf(
        SetupStep(
            "Allow restricted settings",
            "Android blocks the next two permissions for apps installed outside the Play Store. Open App info, tap ⋮ at the top right, then Allow restricted settings.",
            done = notif || overlay,
            action = "Open App info",
            intent = Permissions.appInfo(ctx),
        ),
        SetupStep(
            "Notification access",
            "Lets Rain island read the notifications it shows. They never leave your phone.",
            done = notif,
            action = "Turn on",
            intent = Permissions.notificationAccessSettings(),
        ),
        SetupStep(
            "Island overlay",
            if (overlay && !status.overlayConnected)
                "It's switched on in Settings but not running. Turn Rain Island off and on again in Accessibility. If it stops again, tell Claude."
            else
                "In Accessibility, open Installed apps, then Rain Island. This is the only way to draw over the camera. It does not read your screen.",
            done = overlay && status.overlayConnected,
            action = "Turn on",
            intent = Permissions.accessibilitySettings(),
        ),
        SetupStep(
            "Keep it running",
            "Stops One UI from putting Rain island to sleep. You can also add it to Never sleeping apps in Battery settings.",
            done = battery,
            action = "Allow",
            intent = Permissions.batterySettings(ctx),
        ),
    )
    val remaining = steps.count { !it.done }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PillPreview(ready = remaining == 0)
        Spacer(Modifier.height(8.dp))
        Text(
            if (remaining == 0) "Rain island is ready." else "Four steps and it's on.",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Light,
            fontSize = 36.sp,
            lineHeight = 40.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            if (remaining == 0) "Every permission is on. Try the island with the buttons below."
            else "$remaining left. Each one opens the right Settings page, then come back here.",
            fontSize = 17.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        steps.forEachIndexed { i, s -> StepRow(i + 1, s) { ctx.startActivity(s.intent) } }
        ListenerCheck(
            connected = status.listenerConnected,
            last = status.lastSeen?.let { "${it.app} · ${it.title}" },
        )
        TryIsland(enabled = status.overlayConnected)
        if (status.overlayConnected) PositionNudge()
        TimerCard()
        EarbudsCard()
        ScoresCard()
        RideLogCard()
    }
}

/** Starts Rain Island's own timer. Clock app timers show in the island by themselves. */
@Composable
private fun TimerCard() {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    var pending by remember { mutableStateOf<Pair<Int, String>?>(null) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pending?.let { (minutes, label) -> RainTimer.start(ctx, minutes, label) }
    }
    val start = { minutes: Int, label: String ->
        pending = minutes to label
        ask.launch(Manifest.permission.POST_NOTIFICATIONS) // Answers at once if already allowed.
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Start a timer", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DemoButton("5 min", Modifier.weight(1f)) { start(5, "Timer") }
            DemoButton("Focus 25", Modifier.weight(1f)) { start(25, "Focus") }
            DemoButton("Break 5", Modifier.weight(1f)) { start(5, "Break") }
        }
    }
}

/** Optional: only needed for the earbud battery. */
@Composable
private fun EarbudsCard() {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val permission = Manifest.permission.BLUETOOTH_CONNECT
    var allowed by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    if (allowed) return
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Earbud battery", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
        Text("Shows the battery when your earbuds connect.", fontSize = 15.sp, color = c.onSurfaceVariant)
        DemoButton("Allow Bluetooth", Modifier.fillMaxWidth()) { ask.launch(permission) }
    }
}

/** The team to follow, and your own free key from football-data.org. */
@Composable
private fun ScoresCard() {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    var s by remember { mutableStateOf(ScoreSettings.load(ctx)) }
    var saved by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Live scores", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
        OutlinedTextField(s.team, { s = s.copy(team = it); saved = false }, Modifier.fillMaxWidth(), label = { Text("Team") }, singleLine = true)
        OutlinedTextField(
            s.key, { s = s.copy(key = it); saved = false }, Modifier.fillMaxWidth(),
            label = { Text("football-data.org key") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
        )
        Text("Counter-Strike", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
        OutlinedTextField(s.esportsTeam, { s = s.copy(esportsTeam = it); saved = false }, Modifier.fillMaxWidth(), label = { Text("Team") }, singleLine = true)
        OutlinedTextField(
            s.esportsKey, { s = s.copy(esportsKey = it); saved = false }, Modifier.fillMaxWidth(),
            label = { Text("PandaScore token") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
        )
        DemoButton(if (saved) "Saved" else "Save", Modifier.fillMaxWidth()) { ScoreSettings.save(ctx, s); saved = true }
    }
}

/** Records real Uber, 99 and iFood notifications, so their wording can be matched. */
@Composable
private fun RideLogCard() {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    var on by remember { mutableStateOf(RideLog.isOn(ctx)) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Record rides and orders", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
        Text(
            "Saves what Uber, 99 and iFood post, on this phone only. It can include names and addresses, so check it before sharing.",
            fontSize = 15.sp, color = c.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DemoButton(if (on) "Stop" else "Record", Modifier.weight(1f)) { on = !on; RideLog.setOn(ctx, on) }
            DemoButton("Share", Modifier.weight(1f)) { RideLog.share(ctx) }
            DemoButton("Delete", Modifier.weight(1f)) { RideLog.clear(ctx) }
        }
    }
}

/** Moves the pill up or down 2 dp at a time, in case it doesn't sit exactly on the camera. */
@Composable
private fun PositionNudge() {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val offset by IslandState.offsetDp.collectAsStateWithLifecycle()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.surface)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Line up with the camera", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = c.onSurface, modifier = Modifier.weight(1f))
            Text(
                when {
                    offset == 0 -> "Centered"
                    offset < 0 -> "${-offset} dp up"
                    else -> "$offset dp down"
                },
                fontSize = 14.sp, fontFamily = FontFamily.Monospace, color = c.onSurfaceVariant,
            )
        }
        Text("Move the pill until the camera sits in its middle.", fontSize = 15.sp, color = c.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DemoButton("Higher", Modifier.weight(1f)) { IslandState.setOffset(ctx, offset - 2) }
            DemoButton("Lower", Modifier.weight(1f)) { IslandState.setOffset(ctx, offset + 2) }
            DemoButton("Reset", Modifier.weight(1f)) { IslandState.setOffset(ctx, 0) }
        }
    }
}

/** Sample events, so the island can be tried before real notifications are wired up. */
@Composable
private fun TryIsland(enabled: Boolean) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.surface)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Try the island", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
        Text(
            if (enabled) "Send a sample to the pill. Tap the pill to open it, tap again to close, long-press to clear."
            else "Turn on the island overlay (step 3) and the pill appears around the camera.",
            fontSize = 15.sp,
            color = c.onSurfaceVariant,
        )
        if (enabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DemoButton("Message", Modifier.weight(1f)) { IslandState.show(DemoEvents.message()) }
                DemoButton("Music", Modifier.weight(1f)) { IslandState.show(DemoEvents.music()) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DemoButton("Timer", Modifier.weight(1f)) { IslandState.show(DemoEvents.timer()) }
                DemoButton("Call", Modifier.weight(1f)) { IslandState.show(DemoEvents.call()) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DemoButton("Delivery", Modifier.weight(1f)) { IslandState.show(DemoEvents.trip()) }
                DemoButton("Match", Modifier.weight(1f)) { IslandState.show(DemoEvents.match()) }
                DemoButton("Earbuds", Modifier.weight(1f)) { IslandState.show(DemoEvents.earbuds()) }
            }
            DemoButton("Clear", Modifier.fillMaxWidth()) { IslandState.clearAll() }
        }
    }
}

@Composable
private fun DemoButton(label: String, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, c.outline, RoundedCornerShape(50))
            .clickableRole(onClick)
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = c.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/** A small preview of the resting pill at the top of the setup screen. */
@Composable
private fun PillPreview(ready: Boolean) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .animateContentSize(tween(MotionTokens.ShapeChangeMs, easing = MotionTokens.Settle))
                .clip(RoundedCornerShape(50))
                .background(Brand.Midnight)
                .heightIn(min = 40.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (ready) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Brand.PinkDark))
                Text("Ready", color = Brand.Fog, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            } else {
                Spacer(Modifier.width(92.dp))
            }
        }
    }
}

@Composable
private fun StepRow(n: Int, s: SetupStep, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.surface)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$n",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Light,
                fontSize = 28.sp,
                color = c.primary,
                modifier = Modifier.width(32.dp),
            )
            Text(s.title, fontSize = 18.sp, fontWeight = FontWeight.Medium, color = c.onSurface, modifier = Modifier.weight(1f))
            if (s.done) Text("Done", fontSize = 14.sp, color = c.primary, fontWeight = FontWeight.Medium)
        }
        Text(s.body, fontSize = 15.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 32.dp))
        if (!s.done) {
            Box(
                Modifier
                    .padding(start = 32.dp, top = 6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(c.onSurface)
                    .clickableRole(onClick)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(s.action, color = c.surface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun ListenerCheck(connected: Boolean, last: String?) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, c.outline, RoundedCornerShape(20.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (connected) Box(Modifier.size(6.dp).clip(CircleShape).background(c.tertiary))
            Text(
                if (connected) "Listening for notifications" else "Not listening yet",
                fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.onSurface,
            )
        }
        Text(
            last?.let { "Last seen: $it" } ?: "Send yourself a message to test it.",
            fontSize = 14.sp, fontFamily = FontFamily.Monospace, color = c.onSurfaceVariant,
        )
    }
}

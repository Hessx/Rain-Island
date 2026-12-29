package app.rainisland.island.ui

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rainisland.island.ChatLine
import app.rainisland.island.EventKind
import app.rainisland.island.Extra
import app.rainisland.island.IslandEvent
import app.rainisland.island.IslandState
import app.rainisland.island.Shape
import app.rainisland.island.motion.MotionTokens
import kotlin.math.abs
import kotlin.math.exp
import kotlinx.coroutines.delay

/** Sizes of the pill. Every shape is at least 40 dp tall so it is easy to hit with a thumb. */
object IslandSize {
    val RestWidth = 132.dp
    val RestHeight = 44.dp
    val CompactWidth = 260.dp
    val CompactHeight = 52.dp
    val ExpandedMaxWidth = 380.dp

    /** A conversation: header, the last messages and the reply field. */
    val ChatHeight = 360.dp

    /** A notification with no buttons (YouTube, email): picture, title, two lines. */
    val NoticeHeight = 132.dp

    /** A reply-only notification without a conversation: text plus the buttons. */
    val ExpandedHeight = 220.dp

    /** Music, timers and calls. */
    val ExpandedHeightShort = 172.dp

    /** Artwork, progress and three buttons. */
    val MusicHeight = 208.dp

    /** Rides, matches and devices. */
    val InfoHeight = 136.dp

    /** How far to swipe sideways before the next activity shows. */
    val SwipeToSwitch = 36.dp

    /** Kept clear in the middle of the compact pill, where the camera hole is. */
    val CameraGap = 28.dp
    val ExpandedRadius = 40.dp

    /** About the height of One UI's own notification pop-up, for the "catch". */
    val PopUpHeight = 104.dp

    /** How far to drag down before letting go opens the island. */
    val PullToOpen = 48.dp

    /** How far to drag up before letting go hides what it shows. */
    val SwipeToDismiss = 24.dp

    /** A full pull: the shape reaches its open size after this much drag. */
    val PullRange = 140.dp
}

private val Fog = Brand.Fog
private val Muted = Brand.SlateDark

/** Pure black at the edges, so the camera hole disappears into the pill. */
private val IslandBlack = Color.Black

private fun expandedHeight(e: IslandEvent?): Dp = when {
    e == null -> IslandSize.ExpandedHeightShort
    e.chat.isNotEmpty() -> IslandSize.ChatHeight
    e.kind == EventKind.Message && e.primaryAction == null && e.secondaryAction == null -> IslandSize.NoticeHeight
    e.kind == EventKind.Message -> IslandSize.ExpandedHeight
    e.kind == EventKind.Music && e.playback != null -> IslandSize.MusicHeight
    e.kind == EventKind.Trip || e.extra != null -> IslandSize.InfoHeight
    else -> IslandSize.ExpandedHeightShort
}

/** Gives less and less the further you pull, like stretching rubber. */
private fun rubber(d: Float, limit: Float): Float = if (d <= 0f) 0f else limit * (1f - exp(-d / limit))

private fun lerp(a: Dp, b: Dp, t: Float): Dp = a + (b - a) * t

/** The island itself. Drawn inside the overlay window by IslandOverlayService. */
@Composable
fun RainIsland() {
    val ui by IslandState.island.collectAsState()
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val density = LocalDensity.current.density
    val view = LocalView.current

    // Finger position while dragging, in dp. Positive is down.
    var drag by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }

    val current = if (ui.locked) ui.current?.redacted() else ui.current
    val expandedWidth = minOf(IslandSize.ExpandedMaxWidth, screenWidth - 24.dp)
    val openHeight = expandedHeight(current)
    val isOpen = ui.shape == Shape.Expanded && !ui.arriving

    var targetWidth = if (ui.catching) screenWidth - 16.dp else if (ui.arriving) IslandSize.CompactWidth else when (ui.shape) {
        Shape.Rest -> IslandSize.RestWidth
        Shape.Compact -> IslandSize.CompactWidth
        Shape.Expanded -> expandedWidth
    }
    var targetHeight = if (ui.catching) IslandSize.PopUpHeight else if (ui.arriving) IslandSize.CompactHeight else when (ui.shape) {
        Shape.Rest -> IslandSize.RestHeight
        Shape.Compact -> IslandSize.CompactHeight
        Shape.Expanded -> openHeight
    }
    // The shape follows the finger: pulling down grows it toward the open card,
    // past that it stretches like rubber; pushing up squeezes it.
    if (dragging && current != null) {
        if (drag > 0f && !isOpen) {
            val p = (drag / IslandSize.PullRange.value).coerceIn(0f, 1f)
            targetWidth = lerp(targetWidth, expandedWidth, p)
            targetHeight = lerp(targetHeight, openHeight, p) +
                rubber(drag - IslandSize.PullRange.value, 30f).dp
        } else if (drag > 0f) {
            targetHeight += rubber(drag, 26f).dp
        } else if (drag < 0f) {
            targetWidth -= rubber(-drag, 40f).dp
            targetHeight -= rubber(-drag, if (isOpen) 60f else 8f).dp
        }
    }

    val spec = if (ui.catching) {
        // Jump straight to the pop-up's size; the spring back to the pill is the animation.
        snap<Dp>()
    } else if (dragging) {
        spring<Dp>(MotionTokens.DragDamping, MotionTokens.DragStiffness)
    } else {
        spring<Dp>(MotionTokens.ShapeDamping, MotionTokens.ShapeStiffness)
    }
    val width by animateDpAsState(targetWidth, spec, label = "width")
    val height by animateDpAsState(targetHeight, spec, label = "height")
    // A thin ring while the pill travels, so it reads against a black status bar.
    val ring by animateDpAsState(if (ui.arriving) 1.dp else 0.dp, tween(MotionTokens.ShapeChangeMs), label = "ring")
    val radius = minOf(height / 2, IslandSize.ExpandedRadius)

    // A small tick when the island opens, so it feels like something gave way.
    LaunchedEffect(isOpen) {
        if (isOpen) view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    // The phone showed its own pop-up for this message. When it should be gone,
    // the island takes its place for a moment and pulls it into the pill.
    LaunchedEffect(current?.id) {
        if (current != null && current.peeks && !current.live && ui.shape == Shape.Rest) {
            delay(MotionTokens.PopUpHoldMs)
            IslandState.catchFromPopUp(current.id)
        }
    }
    LaunchedEffect(ui.catching) {
        if (ui.catching) {
            delay(MotionTokens.CatchFrameMs)
            IslandState.caught()
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    // A new message shows for a moment, then the pill shrinks back to rest.
    LaunchedEffect(current?.id, ui.shape, dragging) {
        if (current != null && !current.live && ui.shape == Shape.Compact && !dragging) {
            delay(MotionTokens.CompactHoldMs)
            IslandState.settle(current.id)
        }
    }
    // A timer leaves a moment after it reaches zero, unless its app removes it first.
    val endsAt = current?.endsAt
    LaunchedEffect(current?.key ?: current?.id, endsAt) {
        if (current != null && endsAt != null) {
            delay((endsAt - SystemClock.elapsedRealtime()).coerceAtLeast(0) + MotionTokens.EndedHoldMs)
            IslandState.remove(current.slot)
        }
    }

    val latest by rememberUpdatedState(ui)
    Box(
        Modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        // In a chat, taps go to the messages and the reply field;
                        // close it with a swipe up instead.
                        val open = latest.shape == Shape.Expanded
                        if (!(open && latest.current?.chat?.isNotEmpty() == true)) IslandState.toggleExpanded()
                    },
                    onLongPress = { IslandState.dismiss() },
                )
            }
            // One handler for both directions. It waits until the finger has
            // clearly moved, then commits to the stronger direction: sideways
            // switches activities, up hides, down pulls the island open. Two
            // separate detectors used to compete, and on the phone the
            // sideways swipe often lost.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    var axis = Axis.None
                    var dx = 0f
                    var dy = 0f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val delta = change.positionChange()
                        dx += delta.x
                        dy += delta.y
                        if (axis == Axis.None && (abs(dx) > slop || abs(dy) > slop)) {
                            axis = if (abs(dx) > abs(dy)) Axis.Across else Axis.Along
                            if (axis == Axis.Along) dragging = true
                        }
                        when (axis) {
                            Axis.Along -> { drag = dy / density; change.consume() }
                            Axis.Across -> change.consume()
                            Axis.None -> Unit
                        }
                    }
                    when (axis) {
                        Axis.Across -> if (abs(dx / density) > IslandSize.SwipeToSwitch.value) {
                            if (IslandState.cycle(if (dx < 0) 1 else -1)) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                        }
                        Axis.Along -> {
                            val d = drag
                            dragging = false
                            drag = 0f
                            when {
                                d < -IslandSize.SwipeToDismiss.value -> IslandState.dismiss()
                                d > IslandSize.PullToOpen.value && latest.shape != Shape.Expanded -> IslandState.expand()
                            }
                        }
                        Axis.None -> Unit
                    }
                }
            }
    ) {
        Box(
            Modifier
                .size(width, height)
                .clip(RoundedCornerShape(radius))
                .background(IslandBlack)
                .border(ring, Brand.MistDark, RoundedCornerShape(radius))
                .then(
                    if (current?.live == true && ui.shape != Shape.Rest) {
                        Modifier.accentEdge(IslandStyle.accent(current.kind), RoundedCornerShape(radius))
                    } else Modifier
                ),
        ) {
            AnimatedContent(
                targetState = (if (ui.arriving) null else ui.shape) to current,
                transitionSpec = {
                    fadeIn(tween(MotionTokens.ContentFadeMs, MotionTokens.ContentDelayMs)) togetherWith
                        fadeOut(tween(MotionTokens.ContentDelayMs))
                },
                // Updates to the same notification, song or chat keep the content in place.
                contentKey = { (shape, event) -> shape to (event?.key ?: event?.id) },
                label = "content",
            ) { (shape, event) ->
                when {
                    shape == null -> Arriving()
                    event == null || shape == Shape.Rest -> Box(Modifier.fillMaxSize())
                    shape == Shape.Compact -> CompactContent(event, ui.waiting.firstOrNull())
                    event.kind == EventKind.Music && event.playback != null -> MusicCard(event)
                    event.kind == EventKind.Trip -> TripCard(event)
                    event.extra is Extra.Match -> MatchCard(event, event.extra)
                    event.extra is Extra.Device -> DeviceCard(event, event.extra)
                    event.chat.isNotEmpty() -> ChatContent(event, ui.replying)
                    else -> ExpandedContent(event, ui.replying)
                }
            }
            // More than one thing is live: dots at the bottom of the open card,
            // one per activity, so you know there is more to swipe to.
            val count = ui.waiting.size + 1
            if (ui.shape == Shape.Expanded && !ui.arriving && count > 1 && current != null && current.live) {
                PageDots(count, ui.waiting.count { it.kind.ordinal < current.kind.ordinal }, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

private enum class Axis { None, Across, Along }

@Composable
private fun PageDots(count: Int, selected: Int, modifier: Modifier) {
    Row(modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(count) { i ->
            Box(Modifier.size(5.dp).clip(CircleShape).background(if (i == selected) Fog else Brand.MistDark))
        }
    }
}

/** What the pill says while it travels to the camera. */
@Composable
private fun Arriving() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Rain Island", color = Fog, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun CompactContent(e: IslandEvent, waiting: IslandEvent?) {
    // Two halves that read as one line, with the camera hole left clear between them.
    Row(
        Modifier.fillMaxSize().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppDot(e, 30.dp)
            Text(
                e.label, color = Fog, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(IslandSize.CameraGap))
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                detailText(e), color = if (e.live) IslandStyle.accent(e.kind) else Fog,
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            // Something else is live too: swipe sideways to see it.
            if (waiting != null) AppDot(waiting, 22.dp)
        }
    }
}

/** Header shared by every open card. Tapping it opens the app, like the notification. */
@Composable
private fun Header(e: IslandEvent, pictureSize: Dp, textLines: Int, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = e.onOpen != null) {
                e.onOpen?.invoke()
                IslandState.collapse()
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppDot(e, pictureSize)
        Column(Modifier.weight(1f)) {
            Text(e.title, color = Fog, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (textLines > 0 && e.text.isNotEmpty()) {
                Text(e.text, color = Muted, fontSize = 14.sp, maxLines = textLines, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing()
    }
}

@Composable
private fun ExpandedContent(e: IslandEvent, replying: Boolean) {
    Column(
        Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Header(e, 44.dp, textLines = if (replying) 1 else 2) {
            if (e.endsAt != null) Text(detailText(e), color = Fog, fontSize = 22.sp, fontWeight = FontWeight.Medium)
        }
        e.progress?.let { ProgressBar(it) }
        if (e.primaryAction == null && e.secondaryAction == null && e.onReply == null) return@Column
        Spacer(Modifier.weight(1f))
        if (replying && e.onReply != null) {
            ReplyRow(e.onReply, keepOpen = false)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                e.secondaryAction?.let { label ->
                    ActionPill(label, primary = false, Modifier.weight(1f)) {
                        e.onSecondary?.invoke()
                        IslandState.collapse()
                    }
                }
                e.primaryAction?.let { label ->
                    ActionPill(label, primary = true, Modifier.weight(1f)) {
                        if (e.onReply != null) {
                            IslandState.setReplying(true)
                        } else {
                            e.onPrimary?.invoke()
                            IslandState.collapse()
                        }
                    }
                }
            }
        }
    }
}

/**
 * A conversation: who it's with, the messages so far, and a reply field. It
 * stays open while you chat; new messages slide in at the bottom.
 */
@Composable
private fun ChatContent(e: IslandEvent, replying: Boolean) {
    Column(
        Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Header(e, 40.dp, textLines = 0)
        val list = rememberLazyListState()
        LaunchedEffect(e.chat.size) {
            if (e.chat.isNotEmpty()) list.animateScrollToItem(e.chat.lastIndex)
        }
        val group = e.chat.map { it.sender }.filter { it != "You" }.distinct().size > 1
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = list,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(e.chat) { line -> Bubble(line, showName = group && !line.mine) }
        }
        val reply = e.onReply
        when {
            reply == null -> Unit
            replying -> ReplyRow(reply, keepOpen = true)
            else -> MessageField { IslandState.setReplying(true) }
        }
    }
}

@Composable
private fun Bubble(line: ChatLine, showName: Boolean) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (line.mine) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            Modifier
                .widthIn(max = 260.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (line.mine) Brand.RainlightDark else Brand.SurfaceDark)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (showName) Text(line.sender, color = Brand.RainlightDark, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(line.text, color = if (line.mine) Brand.Midnight else Fog, fontSize = 15.sp)
        }
    }
}

/** Looks like the reply field; tapping it opens the real one with the keyboard. */
@Composable
private fun MessageField(onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(Brand.SurfaceDark)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text("Message", color = Muted, fontSize = 15.sp)
    }
}

/**
 * A one-line reply field. The window takes the keyboard only while this is open.
 * In a chat ([keepOpen]) it clears after sending so you can keep typing;
 * elsewhere the island closes once the reply is sent.
 */
@Composable
private fun ReplyRow(onReply: (String) -> Boolean, keepOpen: Boolean) {
    var text by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(MotionTokens.ShapeChangeMs.toLong())
        focus.requestFocus()
    }
    val send = {
        val message = text.trim()
        if (message.isNotEmpty()) {
            if (onReply(message)) {
                if (keepOpen) {
                    IslandState.appendMine(message)
                    text = ""
                } else {
                    IslandState.dismiss()
                }
            } else {
                failed = true
            }
        }
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(48.dp)
                .clip(CircleShape)
                .background(Brand.SurfaceDark)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (text.isEmpty()) {
                Text(if (failed) "Couldn't send. Try again" else "Message", color = Muted, fontSize = 15.sp)
            }
            BasicTextField(
                value = text,
                onValueChange = { text = it; failed = false },
                singleLine = true,
                textStyle = TextStyle(color = Fog, fontSize = 15.sp),
                cursorBrush = SolidColor(Brand.RainlightDark),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        ActionPill("Send", primary = true, Modifier.width(80.dp)) { send() }
    }
}

/** Timers count down live; everything else shows its fixed detail. */
@Composable
private fun detailText(e: IslandEvent): String {
    val endsAt = e.endsAt ?: return e.detail
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(endsAt) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(1_000 - now % 1_000)
        }
    }
    val left = ((endsAt - now).coerceAtLeast(0) + 999) / 1_000
    return "%d:%02d".format(left / 60, left % 60)
}

/**
 * Who it's from: the sender's photo or channel picture when there is one, with
 * the app's icon as a small badge; otherwise the app icon, or a colored letter.
 */
@Composable
internal fun AppDot(e: IslandEvent, size: Dp) {
    val avatar = e.avatar
    val icon = e.icon
    if (avatar != null) {
        Box(Modifier.size(size)) {
            val picture = remember(avatar) { avatar.asImageBitmap() }
            Image(
                picture, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
            if (icon != null) {
                val badge = remember(icon) { icon.asImageBitmap() }
                Image(
                    badge, contentDescription = null,
                    modifier = Modifier
                        .size(size * 0.42f)
                        .align(Alignment.BottomEnd)
                        .border(1.5.dp, IslandBlack, CircleShape)
                        .clip(CircleShape),
                )
            }
        }
        return
    }
    if (icon != null) {
        val image = remember(icon) { icon.asImageBitmap() }
        Image(image, contentDescription = null, modifier = Modifier.size(size).clip(CircleShape))
        return
    }
    Box(
        Modifier.size(size).clip(CircleShape).background(Color(e.accent)),
        contentAlignment = Alignment.Center,
    ) {
        Text(e.glyph, color = Color.White, fontSize = (size.value * 0.45f).sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ProgressBar(fraction: Float) {
    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Brand.MistDark)) {
        Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(Brand.RainlightDark))
    }
}

/** Buttons are 48 dp tall. Rainlight marks the main action. */
@Composable
private fun ActionPill(label: String, primary: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(if (primary) Brand.RainlightDark else Brand.SurfaceDark)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (primary) Brand.Midnight else Fog,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

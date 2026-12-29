package app.rainisland.island.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rainisland.island.IslandEvent
import app.rainisland.island.IslandState
import app.rainisland.island.Shape
import app.rainisland.island.motion.MotionTokens
import kotlinx.coroutines.delay

/** Sizes of the pill. Every shape is at least 40 dp tall so it is easy to hit with a thumb. */
object IslandSize {
    val RestWidth = 124.dp
    val RestHeight = 40.dp
    val CompactWidth = 260.dp
    val CompactHeight = 52.dp
    val ExpandedMaxWidth = 380.dp
    val ExpandedHeight = 220.dp
    val ExpandedRadius = 40.dp

    /** Invisible margin around the pill that still counts as a tap on it. */
    val TouchMargin = 12.dp

    /** How far a swipe up has to travel to dismiss. */
    val SwipeToDismiss = 24.dp
}

private val Fog = Brand.Fog
private val Muted = Brand.SlateDark

/** The island itself. Drawn inside the overlay window by IslandOverlayService. */
@Composable
fun RainIsland() {
    val ui by IslandState.island.collectAsState()
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp

    val targetWidth = if (ui.arriving) IslandSize.CompactWidth else when (ui.shape) {
        Shape.Rest -> IslandSize.RestWidth
        Shape.Compact -> IslandSize.CompactWidth
        Shape.Expanded -> minOf(IslandSize.ExpandedMaxWidth, screenWidth - 24.dp)
    }
    val targetHeight = if (ui.arriving) IslandSize.CompactHeight else when (ui.shape) {
        Shape.Rest -> IslandSize.RestHeight
        Shape.Compact -> IslandSize.CompactHeight
        Shape.Expanded -> IslandSize.ExpandedHeight
    }
    val spec = tween<Dp>(MotionTokens.ShapeChangeMs, easing = MotionTokens.Settle)
    val width by animateDpAsState(targetWidth, spec, label = "width")
    val height by animateDpAsState(targetHeight, spec, label = "height")
    // A thin ring while the pill travels, so it reads against a black status bar.
    val ring by animateDpAsState(if (ui.arriving) 1.dp else 0.dp, spec, label = "ring")
    val radius by animateDpAsState(
        if (ui.shape == Shape.Expanded && !ui.arriving) IslandSize.ExpandedRadius else targetHeight / 2,
        spec,
        label = "radius",
    )

    // A new message shows for a moment, then the pill shrinks back to rest.
    val current = ui.current
    LaunchedEffect(current?.id, ui.shape) {
        if (current != null && !current.live && ui.shape == Shape.Compact) {
            delay(MotionTokens.CompactHoldMs)
            IslandState.settle(current.id)
        }
    }
    // A timer leaves a moment after it reaches zero, unless its app removes it first.
    val endsAt = current?.endsAt
    LaunchedEffect(current?.key ?: current?.id, endsAt) {
        if (current != null && endsAt != null) {
            delay((endsAt - SystemClock.elapsedRealtime()).coerceAtLeast(0) + MotionTokens.EndedHoldMs)
            IslandState.removeKind(current.kind)
        }
    }

    val swipeDismiss = with(LocalDensity.current) { IslandSize.SwipeToDismiss.toPx() }
    Box(
        Modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { IslandState.toggleExpanded() },
                    onLongPress = { IslandState.dismiss() },
                )
            }
            // Swipe up on the pill to hide what it shows.
            .pointerInput(Unit) {
                var dragged = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = { if (dragged < -swipeDismiss) IslandState.dismiss() },
                    onVerticalDrag = { change, dy -> dragged += dy; change.consume() },
                )
            }
            .padding(IslandSize.TouchMargin),
    ) {
        Box(
            Modifier
                .size(width, height)
                .clip(RoundedCornerShape(radius))
                .background(Brand.Midnight)
                .border(ring, Brand.MistDark, RoundedCornerShape(radius)),
        ) {
            AnimatedContent(
                targetState = (if (ui.arriving) null else ui.shape) to current,
                transitionSpec = {
                    fadeIn(tween(MotionTokens.ContentFadeMs, MotionTokens.ContentDelayMs, MotionTokens.Out)) togetherWith
                        fadeOut(tween(MotionTokens.ContentDelayMs))
                },
                // Updates to the same notification or song keep the content in place.
                contentKey = { (shape, event) -> shape to (event?.key ?: event?.id) },
                label = "content",
            ) { (shape, event) ->
                when {
                    shape == null -> Arriving()
                    event == null || shape == Shape.Rest -> Box(Modifier.fillMaxSize())
                    shape == Shape.Compact -> CompactContent(event)
                    else -> ExpandedContent(event, ui.replying)
                }
            }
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
private fun CompactContent(e: IslandEvent) {
    Row(
        Modifier.fillMaxSize().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppDot(e, 30.dp)
            if (e.live) LiveDot()
            Text(e.label, color = Fog, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
        Text(detailText(e), color = Fog, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun ExpandedContent(e: IslandEvent, replying: Boolean) {
    Column(
        Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Tapping the title area opens the app, like tapping the notification.
        Row(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable(enabled = e.onOpen != null) {
                    e.onOpen?.invoke()
                    IslandState.collapse()
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppDot(e, 44.dp)
            Column(Modifier.weight(1f)) {
                Text(e.title, color = Fog, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(e.text, color = Muted, fontSize = 14.sp, maxLines = if (replying) 1 else 2, overflow = TextOverflow.Ellipsis)
            }
            if (e.endsAt != null) Text(detailText(e), color = Fog, fontSize = 22.sp, fontWeight = FontWeight.Medium)
        }
        e.progress?.let { ProgressBar(it) }
        Spacer(Modifier.weight(1f))
        if (replying && e.onReply != null) {
            ReplyRow(e.onReply)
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

/** A one-line reply field. The window takes the keyboard only while this is open. */
@Composable
private fun ReplyRow(onReply: (String) -> Boolean) {
    var text by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(MotionTokens.ShapeChangeMs.toLong())
        focus.requestFocus()
    }
    val send = {
        if (text.isNotBlank()) {
            if (onReply(text.trim())) {
                IslandState.dismiss()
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
                Text(if (failed) "Couldn't send. Try again" else "Reply", color = Muted, fontSize = 15.sp)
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
        ActionPill("Send", primary = true, Modifier.width(88.dp)) { send() }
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

@Composable
private fun AppDot(e: IslandEvent, size: Dp) {
    val icon = e.icon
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

/** Pink means "live" in the brand book: one small dot, never text. */
@Composable
private fun LiveDot() {
    Box(Modifier.size(6.dp).clip(CircleShape).background(Brand.PinkDark))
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

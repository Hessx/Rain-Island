package app.rainisland.launcher.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Wallpaper gestures. Swipe up opens the drawer so the person can browse.
 * Double tap opens search. Icons and the search bar sit above this layer,
 * so their own taps are not stolen.
 */
fun Modifier.homeGestures(
    onSwipeUp: () -> Unit,
    onDoubleTap: () -> Unit,
): Modifier = pointerInput(onSwipeUp, onDoubleTap) {
    val swipeDistance = 72.dp.toPx()
    val touchSlop = viewConfiguration.touchSlop
    val longPressTimeout = viewConfiguration.longPressTimeoutMillis
    val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis
    var lastTapUptime = 0L
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val pointerId = down.id
        var dragY = 0f
        var dragging = false
        val downTime = System.currentTimeMillis()
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
            dragY += change.position.y - change.previousPosition.y
            if (!dragging && dragY < -touchSlop) {
                dragging = true
            }
            if (dragging) change.consume()
            if (!change.pressed) {
                val upTime = System.currentTimeMillis()
                if (dragging) {
                    if (dragY <= -swipeDistance) onSwipeUp()
                } else if (upTime - downTime < longPressTimeout) {
                    if (lastTapUptime != 0L && upTime - lastTapUptime <= doubleTapTimeout) {
                        onDoubleTap()
                        lastTapUptime = 0L
                    } else {
                        lastTapUptime = upTime
                    }
                }
                break
            }
        }
    }
}

/** Drag the drawer header downward past the threshold to close it. */
fun Modifier.closeDrawerOnSwipeDown(onClose: () -> Unit): Modifier = pointerInput(onClose) {
    val swipeDistance = 72.dp.toPx()
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown()
        val pointerId = down.id
        var dragY = 0f
        var dragging = false
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
            dragY += change.position.y - change.previousPosition.y
            if (!dragging && dragY > touchSlop) {
                dragging = true
            }
            if (dragging) change.consume()
            if (!change.pressed) {
                if (dragging && dragY >= swipeDistance) onClose()
                break
            }
        }
    }
}

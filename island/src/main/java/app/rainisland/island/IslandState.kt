package app.rainisland.island

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The last notification seen, kept only so onboarding can prove the listener works. */
data class SeenNotification(val app: String, val title: String)

data class IslandStatus(
    val listenerConnected: Boolean = false,
    val overlayConnected: Boolean = false,
    val lastSeen: SeenNotification? = null,
)

/** The three sizes of the pill. */
enum class Shape { Rest, Compact, Expanded }

enum class EventKind { Message, Music, Timer, Call }

/**
 * One thing the island can show. Step 3 builds these from real notifications
 * and media sessions; for now the demo buttons in the app create them.
 */
data class IslandEvent(
    val id: Long,
    val kind: EventKind,
    /** Short label next to the icon in the compact pill, like a name or "Playing". */
    val label: String,
    /** Short value on the right of the compact pill, like "1 new" or "2:14". */
    val detail: String,
    val title: String,
    val text: String,
    /** Letter or symbol drawn on the app's colored dot. */
    val glyph: String,
    /** The app's own color, as ARGB. */
    val accent: Long,
    /** Live events (music, timers, calls) stay in the compact pill until they end. */
    val live: Boolean,
    val primaryAction: String,
    val secondaryAction: String,
    /** For timers: when it ends, in elapsed-realtime milliseconds. */
    val endsAt: Long? = null,
    /** For media: how far along, from 0 to 1. */
    val progress: Float? = null,
)

data class IslandUi(
    val shape: Shape = Shape.Rest,
    val current: IslandEvent? = null,
    /** True while the pill travels from the middle of the screen onto the camera. */
    val arriving: Boolean = false,
)

/** Shared state between the services, the island and the app's screens. */
object IslandState {
    private val _status = MutableStateFlow(IslandStatus())
    val status: StateFlow<IslandStatus> = _status.asStateFlow()

    private val _island = MutableStateFlow(IslandUi())
    val island: StateFlow<IslandUi> = _island.asStateFlow()

    /**
     * How far to move the pill up (negative) or down (positive) from where the
     * camera cutout says it should be, in dp. Saved on the phone.
     */
    private val _offsetDp = MutableStateFlow(0)
    val offsetDp: StateFlow<Int> = _offsetDp.asStateFlow()
    const val MaxOffsetDp = 24

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("island", Context.MODE_PRIVATE)

    fun loadOffset(ctx: Context) {
        _offsetDp.value = prefs(ctx).getInt("offset_dp", 0)
    }

    fun setOffset(ctx: Context, dp: Int) {
        val v = dp.coerceIn(-MaxOffsetDp, MaxOffsetDp)
        prefs(ctx).edit().putInt("offset_dp", v).apply()
        _offsetDp.value = v
    }

    fun setListenerConnected(on: Boolean) = _status.update { it.copy(listenerConnected = on) }
    fun setOverlayConnected(on: Boolean) = _status.update { it.copy(overlayConnected = on) }
    fun noteSeen(n: SeenNotification) = _status.update { it.copy(lastSeen = n) }

    fun setArriving(on: Boolean) = _island.update { it.copy(arriving = on) }

    /** A new event arrives: the pill grows to its compact shape. */
    fun show(event: IslandEvent) = _island.update { it.copy(shape = Shape.Compact, current = event) }

    /** Tap on the pill. */
    fun toggleExpanded() = _island.update { ui ->
        when {
            ui.current == null -> ui
            ui.shape == Shape.Expanded -> ui.copy(shape = if (ui.current.live) Shape.Compact else Shape.Rest)
            else -> ui.copy(shape = Shape.Expanded)
        }
    }

    /** A non-live event has been on screen long enough: shrink back, but keep it for a tap. */
    fun settle(eventId: Long) = _island.update { ui ->
        if (ui.current?.id == eventId && ui.shape == Shape.Compact) ui.copy(shape = Shape.Rest) else ui
    }

    /** Long-press, or the event ended. */
    fun dismiss() = _island.update { it.copy(shape = Shape.Rest, current = null) }
}

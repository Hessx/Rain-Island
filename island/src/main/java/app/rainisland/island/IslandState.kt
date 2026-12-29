package app.rainisland.island

import android.content.Context
import android.graphics.Bitmap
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

/**
 * What kind of thing the island shows. The order is the priority for live
 * events: a call beats a ride, a ride beats a timer, and so on down to music.
 */
enum class EventKind { Call, Trip, Timer, Match, Music, Device, Message }

/** Where a song is. The position is worked out on screen, so nothing has to poll. */
data class Playback(val positionMs: Long, val durationMs: Long, val speed: Float, val measuredAt: Long, val playing: Boolean) {
    fun positionAt(now: Long): Long =
        (positionMs + if (playing) ((now - measuredAt) * speed).toLong() else 0L).coerceIn(0L, durationMs)
}

/** Data only some cards need. */
sealed interface Extra {
    /** A football score, or maps won in a CS match. A missing score stays null: never a made-up 0. */
    data class Match(val home: String, val away: String, val homeGoals: Int?, val awayGoals: Int?, val clock: String) : Extra
    /** Battery percentages. Null means the device doesn't report it, so the card leaves it out. */
    data class Device(val single: Int? = null, val left: Int? = null, val right: Int? = null, val case: Int? = null) : Extra
}

/** One message in a conversation. [mine] is true for what you sent. */
data class ChatLine(
    val sender: String,
    val text: String,
    val mine: Boolean,
    val avatar: Bitmap? = null,
)

/**
 * One thing the island can show, built from a notification, a media session,
 * or a demo button. The actions are plain functions, so the island doesn't need
 * to know whether they send a PendingIntent or press play.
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
    /** Letter or symbol drawn on the colored dot when there is no app icon. */
    val glyph: String,
    /** The app's own color, as ARGB. */
    val accent: Long,
    /** Live events (music, timers, calls) stay in the compact pill until they end. */
    val live: Boolean,
    val primaryAction: String? = null,
    val secondaryAction: String? = null,
    /** For timers: when it ends, in elapsed-realtime milliseconds. */
    val endsAt: Long? = null,
    /** For media: how far along, from 0 to 1. */
    val progress: Float? = null,
    /** The app's own icon, when the event comes from a real app. */
    val icon: Bitmap? = null,
    /**
     * A picture of who or what sent it: the sender's profile photo in chats,
     * the channel's picture on YouTube. Shown instead of the app icon, with the
     * app icon as a small badge.
     */
    val avatar: Bitmap? = null,
    /** The conversation so far, oldest first. Empty for anything that isn't a chat. */
    val chat: List<ChatLine> = emptyList(),
    /** Notification key, so the event leaves when the notification does. */
    val key: String? = null,
    val onOpen: (() -> Unit)? = null,
    val onPrimary: (() -> Unit)? = null,
    val onSecondary: (() -> Unit)? = null,
    /** Present when the app accepts a typed reply. Returns false if sending failed. */
    val onReply: ((String) -> Boolean)? = null,
    val onPrevious: (() -> Unit)? = null,
    /** Album art. */
    val art: Bitmap? = null,
    val playback: Playback? = null,
    val extra: Extra? = null,
    /**
     * The phone will show its own pop-up for this message (importance high).
     * The island then stays small instead of covering the pop-up; the message
     * is still one tap away.
     */
    val peeks: Boolean = false,
) {
    /** Two events in the same slot are the same activity, so the newer one replaces the older. */
    val slot: String get() = key ?: kind.name

    /** What the lock screen may show: which app it is, but not who wrote or what. */
    fun redacted(): IslandEvent = if (kind != EventKind.Message) this else copy(
        label = "New message", detail = "", title = "New message", text = "", avatar = null,
        chat = emptyList(), primaryAction = null, onReply = null,
    )
}

data class IslandUi(
    val shape: Shape = Shape.Rest,
    val current: IslandEvent? = null,
    /** True while the pill travels from the middle of the screen onto the camera. */
    val arriving: Boolean = false,
    /** True while the reply field is open, so the window can take the keyboard. */
    val replying: Boolean = false,
    /** Other live events, most important first. The compact pill hints at the first one. */
    val waiting: List<IslandEvent> = emptyList(),
    val locked: Boolean = false,
    /** For one moment the island takes the size of the phone's pop-up, then shrinks into the pill. */
    val catching: Boolean = false,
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

    fun setLocked(on: Boolean) = _island.update {
        it.copy(locked = on, replying = false, shape = if (on && it.shape == Shape.Expanded) Shape.Compact else it.shape)
    }

    fun setArriving(on: Boolean) = _island.update { it.copy(arriving = on) }

    // ---- What the island shows ----
    //
    // A message is "transient": it shows for a few seconds, then gives the pill
    // back to whatever is live. Live events (call, timer, music) are kept one
    // per slot, so two deliveries can run together. The most important one shows
    // (see EventKind) unless you swiped sideways to another one.

    private var transient: IslandEvent? = null
    private val live = LinkedHashMap<String, IslandEvent>()

    /** The live event you swiped to. A new activity clears it. */
    private var picked: String? = null

    /** Live events you hid. They stay hidden through updates, until they end. */
    private val hidden = HashSet<String>()

    // What you hid, so a tap on the empty pill can bring it back while it's
    // still going (a song still playing, a message still in the shade).
    private val hiddenLatest = HashMap<String, IslandEvent>()
    private var dismissedMessage: IslandEvent? = null

    private fun ranked(): List<IslandEvent> = live.values.sortedWith(
        compareByDescending<IslandEvent> { it.slot == picked }.thenBy { it.kind.ordinal },
    )

    private fun topLive(): IslandEvent? = ranked().firstOrNull()

    private fun waitingBehind(shown: IslandEvent?): List<IslandEvent> = ranked().filter { it.slot != shown?.slot }

    /** Swipe sideways: show the next live event. */
    fun cycle(step: Int): Boolean = synchronized(this) {
        val order = live.values.sortedBy { it.kind.ordinal }
        if (order.isEmpty()) return@synchronized false
        val at = order.indexOfFirst { it.slot == _island.value.current?.slot }
        val next = if (at < 0) order.first() else order[(at + step).mod(order.size)]
        if (next.slot == _island.value.current?.slot) return@synchronized false
        transient = null
        picked = next.slot
        _island.update {
            it.copy(
                shape = if (it.shape == Shape.Rest) Shape.Compact else it.shape,
                current = next, waiting = waitingBehind(next), replying = false,
            )
        }
        true
    }

    // Chat history per conversation (notification key). Apps often send only
    // the newest few messages, so the island remembers what it has already seen.
    private val chats = HashMap<String, List<ChatLine>>()
    const val MaxChatLines = 30

    private fun withHistory(e: IslandEvent): IslandEvent {
        val key = e.key ?: return e
        if (e.chat.isEmpty()) return e
        val merged = (chats[key].orEmpty() + e.chat).distinctBy { it.mine to it.text }.takeLast(MaxChatLines)
        chats[key] = merged
        return e.copy(chat = merged)
    }

    /**
     * You sent a reply from the island. Show it in the conversation right away;
     * when the app posts its updated notification, the two copies merge.
     */
    fun appendMine(text: String) = synchronized(this) {
        val cur = _island.value.current ?: return@synchronized
        if (cur.chat.isEmpty()) return@synchronized
        val updated = cur.copy(chat = (cur.chat + ChatLine("You", text, mine = true)).takeLast(MaxChatLines))
        cur.key?.let { chats[it] = updated.chat }
        if (transient === cur) transient = updated
        _island.update { it.copy(current = updated) }
    }

    /** A new or updated event. New events open the compact pill; updates keep the shape. */
    fun show(incoming: IslandEvent) = synchronized(this) {
        val event = withHistory(incoming)
        val previous = _island.value.current
        // A new message in the conversation you have open: stay open and add it,
        // so you can keep chatting without the island closing on you.
        val sameOpenChat = !event.live && event.key != null && previous?.key == event.key &&
            _island.value.shape == Shape.Expanded
        // Live events update often (a song's progress, a call connecting); those
        // updates keep the pill's shape. A new message always pops it open.
        if (event.live && event.slot in hidden) {
            hiddenLatest[event.slot] = event
            return@synchronized
        }
        val isUpdate = event.live && event.slot in live
        if (event.live) {
            if (!isUpdate) picked = null
            live[event.slot] = event
        } else {
            transient = event
            dismissedMessage = null
        }
        val shown = transient ?: topLive()
        _island.update { old ->
            val ui = old.copy(waiting = waitingBehind(shown))
            when {
                // The phone's own pop-up is about to show this message: don't
                // grow over it. A live activity in the pill keeps its place.
                event.peeks && !event.live && !sameOpenChat ->
                    if (old.current?.live == true && old.shape != Shape.Rest) ui
                    else ui.copy(shape = Shape.Rest, current = event, replying = false)
                // A live update while a message is showing: keep showing the message.
                shown !== event -> ui
                sameOpenChat -> ui.copy(current = event)
                isUpdate -> ui.copy(current = event)
                else -> ui.copy(shape = Shape.Compact, current = event, replying = false)
            }
        }
    }

    /** The event's source ended (notification removed, music stopped, call over). */
    fun remove(key: String) = synchronized(this) {
        // Chat apps often clear their notification once you reply. If that
        // conversation is open in the island, keep it open so you can go on.
        hidden.remove(key)
        hiddenLatest.remove(key)
        if (dismissedMessage?.key == key) dismissedMessage = null
        val ui = _island.value
        if (ui.shape == Shape.Expanded && ui.current?.key == key && ui.current?.chat?.isNotEmpty() == true) return@synchronized
        chats.remove(key)
        if (transient?.key == key) transient = null
        live.remove(key)
        refresh()
    }

    /** The notification is still there, but it no longer describes something live. */
    fun endLive(key: String) = synchronized(this) {
        hidden.remove(key)
        hiddenLatest.remove(key)
        if (live.remove(key) != null) refresh()
    }

    fun removeKind(kind: EventKind) = synchronized(this) {
        hidden.removeAll { slot -> kind == EventKind.Music && slot.startsWith("media:") }
        hiddenLatest.values.removeAll { it.kind == kind }
        if (dismissedMessage?.kind == kind) dismissedMessage = null
        live.entries.removeAll { it.value.kind == kind }
        if (transient?.kind == kind) transient = null
        refresh()
    }

    /** Tap on the pill. */
    fun toggleExpanded() {
        if (_island.value.current == null) {
            restore()
            return
        }
        _island.update { ui -> toggled(ui) }
    }

    private fun toggled(ui: IslandUi): IslandUi =
        when {
            ui.current == null -> ui
            ui.shape == Shape.Expanded -> ui.copy(
                shape = if (ui.current.live) Shape.Compact else Shape.Rest,
                replying = false,
            )
            else -> ui.copy(shape = Shape.Expanded)
        }

    /**
     * A tap on the empty pill: open the last thing you hid, if it's still
     * going. Returns false when there is nothing to bring back.
     */
    fun restore(): Boolean = synchronized(this) {
        val slot = hiddenLatest.keys.firstOrNull()
        if (slot != null) {
            val e = hiddenLatest.remove(slot) ?: return@synchronized false
            hidden.remove(slot)
            live[slot] = e
            picked = slot
            _island.update { it.copy(shape = Shape.Expanded, current = e, waiting = waitingBehind(e), replying = false) }
            return@synchronized true
        }
        val m = dismissedMessage ?: return@synchronized false
        dismissedMessage = null
        transient = m
        _island.update { it.copy(shape = Shape.Expanded, current = m, waiting = waitingBehind(m), replying = false) }
        true
    }

    /** Drag down on the pill. */
    fun expand() {
        if (_island.value.current == null) {
            restore()
            return
        }
        _island.update { ui -> ui.copy(shape = Shape.Expanded) }
    }

    fun collapse() = _island.update { ui ->
        ui.copy(shape = if (ui.current?.live == true) Shape.Compact else Shape.Rest, replying = false)
    }

    fun setReplying(on: Boolean) = _island.update { it.copy(replying = on) }

    /**
     * A message has been on screen long enough. If something live is waiting,
     * show that again; otherwise shrink to rest and keep the message one tap away.
     */
    /**
     * The phone's own pop-up for this message should be gone by now: the
     * island "catches" it, growing to where the pop-up was and shrinking into
     * the compact pill. Skipped if the message was opened, cleared or replaced.
     */
    fun catchFromPopUp(eventId: Long) = synchronized(this) {
        val ui = _island.value
        val cur = ui.current ?: return@synchronized
        if (cur.id != eventId || cur.live || ui.shape != Shape.Rest) return@synchronized
        _island.update { it.copy(shape = Shape.Compact, catching = true) }
    }

    fun caught() = _island.update { it.copy(catching = false) }

    fun settle(eventId: Long) = synchronized(this) {
        val ui = _island.value
        if (ui.current?.id != eventId || ui.shape != Shape.Compact) return@synchronized
        val next = topLive()
        if (next != null) {
            transient = null
            _island.update { it.copy(shape = Shape.Compact, current = next, waiting = waitingBehind(next)) }
        } else if (ui.current.kind == EventKind.Device) {
            // "Connected, 80%" is old news after a few seconds, so nothing is kept.
            transient = null
            refresh()
        } else {
            _island.update { it.copy(shape = Shape.Rest) }
        }
    }

    /** Long-press: hide what's showing (the notification itself stays in the shade). */
    fun dismiss() = synchronized(this) {
        val current = _island.value.current ?: return@synchronized
        if (current === transient) {
            transient = null
            dismissedMessage = current
        } else {
            live.remove(current.slot)
            hidden += current.slot
            hiddenLatest[current.slot] = current
        }
        refresh()
    }

    fun clearAll() = synchronized(this) {
        transient = null
        live.clear()
        hidden.clear()
        hiddenLatest.clear()
        dismissedMessage = null
        refresh()
    }

    private fun refresh() {
        val next = transient ?: topLive()
        _island.update { old ->
            val ui = old.copy(waiting = waitingBehind(next))
            when {
                next == null -> ui.copy(shape = Shape.Rest, current = null, replying = false)
                next === ui.current -> ui
                else -> ui.copy(shape = if (next.live) Shape.Compact else Shape.Rest, current = next, replying = false)
            }
        }
    }
}

package app.rainisland.island

import android.os.SystemClock

/**
 * Sample events for trying the island without waiting for a real message.
 * Their buttons work inside the island: they change or clear the sample.
 */
object DemoEvents {
    private var next = 1L
    private val songs = listOf("Midnight Rain" to 0.35f, "Glass Window" to 0.1f, "Slow Storm" to 0.6f)
    private var song = 0

    fun message(): IslandEvent = IslandEvent(
        id = next++, kind = EventKind.Message,
        label = "Ana", detail = "1 new",
        title = "Ana", text = "Are we still on for lunch tomorrow? I can do 12:30.",
        glyph = "A", accent = 0xFF25D366, live = false, key = "demo:message",
        primaryAction = "Reply",
        chat = listOf(
            ChatLine("Ana", "Hey! Did you see the photos?", mine = false),
            ChatLine("You", "Yes, they came out great", mine = true),
            ChatLine("Ana", "Are we still on for lunch tomorrow? I can do 12:30.", mine = false),
        ),
        // A sample has nowhere to send to: your reply just shows in the chat.
        onReply = { true },
    )

    fun music(): IslandEvent {
        val (title, progress) = songs[song % songs.size]
        return IslandEvent(
            id = next++, kind = EventKind.Music,
            label = "Playing", detail = "Sample",
            title = title, text = "Sample artist",
            glyph = "♪", accent = 0xFF1DB954, live = true, key = "demo:music",
            primaryAction = "Pause", secondaryAction = "Next",
            playback = Playback((progress * 180_000).toLong(), 180_000, 1f, SystemClock.elapsedRealtime(), playing = true),
            onPrimary = { IslandState.removeKind(EventKind.Music) },
            onSecondary = { song++; IslandState.show(music()) },
        )
    }

    fun timer(): IslandEvent = IslandEvent(
        id = next++, kind = EventKind.Timer,
        label = "Timer", detail = "",
        title = "Pasta", text = "Sample timer, 1 minute",
        glyph = "◷", accent = 0xFFFF9F0A, live = true, key = "demo:timer",
        primaryAction = "Cancel",
        endsAt = SystemClock.elapsedRealtime() + 60_000L,
        onPrimary = { IslandState.removeKind(EventKind.Timer) },
    )

    fun trip(): IslandEvent = IslandEvent(
        id = next++, kind = EventKind.Trip,
        label = "On the way", detail = "12 min",
        title = "On the way", text = "Sample delivery",
        glyph = "D", accent = 0xFFFF9D42, live = true, key = "demo:trip", progress = 0.6f,
    )

    fun match(): IslandEvent = IslandEvent(
        id = next++, kind = EventKind.Match,
        label = "1 – 0", detail = "32'",
        title = "Home 1 – 0 Away", text = "Sample match",
        glyph = "1", accent = 0xFF5FD38A, live = true, key = "demo:match",
        extra = Extra.Match("Home", "Away", 1, 0, "32'"),
    )

    fun earbuds(): IslandEvent = IslandEvent(
        id = next++, kind = EventKind.Device,
        label = "Earbuds", detail = "80%",
        title = "Earbuds", text = "Sample device",
        glyph = "E", accent = 0xFF74ADFF, live = false, key = "demo:device",
        extra = Extra.Device(single = 80),
    )

    fun call(): IslandEvent = IslandEvent(
        id = next++, kind = EventKind.Call,
        label = "Mom", detail = "calling",
        title = "Mom", text = "Sample call · mobile",
        glyph = "M", accent = 0xFF30D158, live = true, key = "demo:call",
        primaryAction = "Answer", secondaryAction = "Decline",
        onPrimary = { IslandState.removeKind(EventKind.Call) },
        onSecondary = { IslandState.removeKind(EventKind.Call) },
    )
}

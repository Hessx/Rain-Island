package app.rainisland.island

import android.os.SystemClock

/** Sample events for trying the island before real notifications are wired up in step 3. */
object DemoEvents {
    private var next = 1L

    fun message() = IslandEvent(
        id = next++, kind = EventKind.Message,
        label = "Ana", detail = "1 new",
        title = "Ana", text = "Are we still on for lunch tomorrow? I can do 12:30.",
        glyph = "A", accent = 0xFF25D366, live = false,
        primaryAction = "Reply", secondaryAction = "Mark read",
    )

    fun music() = IslandEvent(
        id = next++, kind = EventKind.Music,
        label = "Playing", detail = "2:14",
        title = "Midnight Rain", text = "Sample artist",
        glyph = "♪", accent = 0xFF1DB954, live = true,
        primaryAction = "Pause", secondaryAction = "Next",
        progress = 0.35f,
    )

    fun timer() = IslandEvent(
        id = next++, kind = EventKind.Timer,
        label = "Timer", detail = "5:00",
        title = "Pasta", text = "Timer",
        glyph = "◷", accent = 0xFFFF9F0A, live = true,
        primaryAction = "Cancel", secondaryAction = "Pause",
        endsAt = SystemClock.elapsedRealtime() + 5 * 60_000L,
    )

    fun call() = IslandEvent(
        id = next++, kind = EventKind.Call,
        label = "Mom", detail = "calling",
        title = "Mom", text = "Incoming call · mobile",
        glyph = "M", accent = 0xFF30D158, live = true,
        primaryAction = "Answer", secondaryAction = "Decline",
    )
}

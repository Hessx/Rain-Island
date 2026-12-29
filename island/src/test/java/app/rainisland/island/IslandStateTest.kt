package app.rainisland.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class IslandStateTest {
    private var id = 1L
    private fun live(kind: EventKind, key: String) =
        IslandEvent(id++, kind, key, "", key, "", "x", 0, live = true, key = key)
    private val shown get() = IslandState.island.value.current?.key
    private val waiting get() = IslandState.island.value.waiting.map { it.key }

    @Before fun reset() { IslandState.clearAll(); IslandState.setLocked(false) }

    private fun message(key: String, peeks: Boolean) =
        IslandEvent(id++, EventKind.Message, key, "", key, "", "x", 0, live = false, key = key, peeks = peeks)

    @Test fun `a message the phone pops up itself keeps the pill small`() {
        IslandState.show(message("wa", peeks = true))
        assertEquals("wa", shown)
        assertEquals(Shape.Rest, IslandState.island.value.shape)
    }

    @Test fun `the island catches a popped-up message once the pop-up leaves`() {
        val m = message("wa", peeks = true)
        IslandState.show(m)
        IslandState.catchFromPopUp(m.id)
        assertEquals(Shape.Compact, IslandState.island.value.shape)
        assertEquals(true, IslandState.island.value.catching)
        IslandState.caught()
        assertEquals(false, IslandState.island.value.catching)
    }

    @Test fun `no catch if the message was already cleared or replaced`() {
        val m = message("wa", peeks = true)
        IslandState.show(m)
        IslandState.show(message("tg", peeks = true))
        IslandState.catchFromPopUp(m.id)
        assertEquals(Shape.Rest, IslandState.island.value.shape)
        assertEquals(false, IslandState.island.value.catching)
    }

    @Test fun `a message without a phone pop-up opens the pill`() {
        IslandState.show(message("wa", peeks = false))
        assertEquals(Shape.Compact, IslandState.island.value.shape)
    }

    @Test fun `a popped-up message doesn't push music out of the pill`() {
        IslandState.show(live(EventKind.Music, "song"))
        IslandState.show(message("wa", peeks = true))
        assertEquals("song", shown)
    }

    @Test fun `a tap on the empty pill brings back a hidden song`() {
        IslandState.show(live(EventKind.Music, "media:player"))
        IslandState.dismiss()
        assertNull(shown)
        IslandState.toggleExpanded()
        assertEquals("media:player", shown)
        assertEquals(Shape.Expanded, IslandState.island.value.shape)
    }

    @Test fun `a tap on the empty pill brings back a dismissed message`() {
        IslandState.show(message("wa", peeks = false))
        IslandState.dismiss()
        IslandState.toggleExpanded()
        assertEquals("wa", shown)
    }

    @Test fun `nothing comes back once the notification is gone`() {
        IslandState.show(message("wa", peeks = false))
        IslandState.dismiss()
        IslandState.remove("wa")
        IslandState.toggleExpanded()
        assertNull(shown)
    }

    @Test fun `a running timer stays reachable when music starts`() {
        IslandState.show(live(EventKind.Timer, "timer"))
        IslandState.show(live(EventKind.Music, "media:player"))
        assertEquals("timer", shown)
        assertEquals(listOf("media:player"), waiting)
        IslandState.cycle(1)
        assertEquals("media:player", shown)
        IslandState.cycle(1)
        assertEquals("timer", shown)
    }

    @Test fun `a ride beats music, whichever came first`() {
        IslandState.show(live(EventKind.Trip, "ride"))
        IslandState.show(live(EventKind.Music, "song"))
        assertEquals("ride", shown)
        assertEquals(listOf("song"), waiting)
    }

    @Test fun `two deliveries stay separate`() {
        IslandState.show(live(EventKind.Trip, "uber"))
        IslandState.show(live(EventKind.Trip, "ifood"))
        IslandState.remove("uber")
        assertEquals("ifood", shown)
    }

    @Test fun `swiping picks another, and updates don't undo it`() {
        IslandState.show(live(EventKind.Trip, "ride"))
        IslandState.show(live(EventKind.Music, "song"))
        IslandState.cycle(1)
        IslandState.show(live(EventKind.Trip, "ride"))
        assertEquals("song", shown)
    }

    @Test fun `a hidden song stays hidden until music stops`() {
        IslandState.show(live(EventKind.Music, "media:player"))
        IslandState.dismiss()
        IslandState.show(live(EventKind.Music, "media:player"))
        assertNull(shown)
        IslandState.removeKind(EventKind.Music)
        IslandState.show(live(EventKind.Music, "media:player"))
        assertEquals("media:player", shown)
    }

    @Test fun `the lock screen hides who wrote and what`() {
        val m = live(EventKind.Message, "chat").copy(label = "Ana", title = "Ana", text = "secret").redacted()
        assertEquals("New message", m.title)
        assertEquals("", m.text)
    }

    @Test fun `song position moves only while playing`() {
        val p = Playback(10_000, 60_000, 1f, measuredAt = 1_000, playing = true)
        assertEquals(15_000, p.positionAt(6_000))
        assertEquals(60_000, p.positionAt(900_000))
        assertEquals(10_000, p.copy(playing = false).positionAt(6_000))
    }
}

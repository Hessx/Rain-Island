package app.rainisland.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherRulesTest {
    private val phone = AppEntry("Phone", "com.example.phone", ".Main")
    private val camera = AppEntry("Camera", "com.example.camera", ".Main")
    private val calendar = AppEntry("Calendar", "com.example.calendar", ".Main")
    private val messages = AppEntry("Messages", "com.example.messages", ".Main")
    private val photos = AppEntry("Photos", "com.example.photos", ".Main")
    private val settings = AppEntry("Settings", "com.example.settings", ".Main")
    private val self = AppEntry("Rain-island", "app.rainisland.launcher", ".HomeActivity")

    @Test
    fun blankSearchReturnsEveryApp() {
        val apps = listOf(phone, camera)
        assertEquals(apps, filterByLabel(apps, "   "))
    }

    @Test
    fun searchMatchesPartOfTheNameIgnoringCase() {
        val apps = listOf(phone, camera, calendar)
        assertEquals(listOf(camera, calendar), filterByLabel(apps, "ca"))
    }

    @Test
    fun drawerHidesThisLauncher() {
        val apps = listOf(phone, self, camera)
        assertEquals(listOf(phone, camera), appsForDrawer(apps, "", self.packageName))
    }

    @Test
    fun pinAddsUntilTheDockIsFullThenRefuses() {
        val first = togglePin(emptyList(), phone.key) as PinResult.Updated
        val full = listOf(phone, camera, calendar, messages, photos)
            .map { it.key }
        assertEquals(PinResult.Full, togglePin(full, settings.key))
        val removed = togglePin(full, camera.key) as PinResult.Updated
        assertEquals(
            listOf(phone.key, calendar.key, messages.key, photos.key),
            removed.keys,
        )
        assertEquals(listOf(phone.key), first.keys)
    }

    @Test
    fun removedAppsLeaveTheDock() {
        val keys = listOf(phone.key, camera.key)
        assertEquals(listOf(phone.key), pruneDock(keys, listOf(phone, messages)))
    }

    @Test
    fun dockKeepsPinOrder() {
        val apps = listOf(phone, camera, calendar)
        val keys = listOf(calendar.key, phone.key)
        assertEquals(listOf(calendar, phone), dockedApps(apps, keys))
        assertTrue(dockedApps(apps, listOf("missing/app")).isEmpty())
    }
}

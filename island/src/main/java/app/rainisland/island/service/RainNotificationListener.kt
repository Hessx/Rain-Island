package app.rainisland.island.service

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.rainisland.island.IslandState
import app.rainisland.island.SeenNotification

class RainNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        IslandState.setListenerConnected(true)
    }

    override fun onListenerDisconnected() {
        IslandState.setListenerConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val n = sbn.notification
        // Group summaries repeat their children; skip them.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        IslandState.noteSeen(SeenNotification(app = appLabel(sbn.packageName), title = title))
        // Step 3: turn this into an IslandEvent and push it to the island.
    }

    private fun appLabel(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        pkg
    }
}

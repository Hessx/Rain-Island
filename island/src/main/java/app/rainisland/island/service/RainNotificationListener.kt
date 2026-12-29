package app.rainisland.island.service

import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.rainisland.island.IslandState
import app.rainisland.island.SeenNotification

/**
 * Reads notifications and media sessions and hands them to the island.
 * Android calls this when something changes, so it does no work in between.
 */
class RainNotificationListener : NotificationListenerService() {

    private lateinit var mapper: NotificationMapper
    private var media: MediaWatcher? = null
    private var devices: DeviceWatcher? = null

    override fun onListenerConnected() {
        mapper = NotificationMapper(this)
        IslandState.setListenerConnected(true)
        media = MediaWatcher(this, ComponentName(this, RainNotificationListener::class.java), mapper).also {
            runCatching { it.start() }
        }
        devices?.stop()
        devices = DeviceWatcher(this).also { it.start() }
        // Pick up a ride, timer or call that began before the island did.
        // Old messages are left alone.
        val now = runCatching { activeNotifications }.getOrNull().orEmpty()
        now.forEach { sbn -> mapper.map(sbn, null)?.takeIf { it.live }?.let(IslandState::show) }
    }

    override fun onListenerDisconnected() {
        media?.stop()
        media = null
        devices?.stop()
        devices = null
        IslandState.setListenerConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap?) {
        if (!::mapper.isInitialized) return
        val ranking = rankingMap?.let { map -> Ranking().takeIf { map.getRanking(sbn.key, it) } }
        RideLog.record(this, sbn)
        val event = mapper.map(sbn, ranking)
        if (event == null || !event.live) {
            // "Delivered" often replaces "On the way" in the same notification.
            IslandState.endLive(sbn.key)
        }
        if (event == null) return
        IslandState.noteSeen(SeenNotification(app = mapper.appLabel(sbn.packageName), title = event.title))
        IslandState.show(event)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        IslandState.remove(sbn.key)
    }
}

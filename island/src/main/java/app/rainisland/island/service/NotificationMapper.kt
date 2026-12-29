package app.rainisland.island.service

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap
import app.rainisland.island.EventKind
import app.rainisland.island.IslandEvent
import java.util.concurrent.atomic.AtomicLong

/** Turns a posted notification into something the island can show, or null to skip it. */
internal class NotificationMapper(private val ctx: Context) {

    private val ids = AtomicLong(1_000_000)
    private val icons = HashMap<String, Bitmap?>()
    private val labels = HashMap<String, String>()

    fun map(sbn: StatusBarNotification, ranking: NotificationListenerService.Ranking?): IslandEvent? {
        val n = sbn.notification
        val x = n.extras
        if (sbn.packageName == ctx.packageName) return null
        // Group summaries repeat their children.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        // Music is read from media sessions instead, which also gives play/pause.
        if (x.containsKey(Notification.EXTRA_MEDIA_SESSION)) return null
        // Silent and minimized notifications don't interrupt, so neither does the island.
        if (ranking != null && ranking.importance < NotificationManager.IMPORTANCE_DEFAULT) return null

        val title = x.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (x.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: x.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return null

        val app = appLabel(sbn.packageName)
        val icon = appIcon(sbn.packageName)
        val accent = if (n.color != 0 && n.color != Notification.COLOR_DEFAULT) n.color.toLong() and 0xFFFFFFFFL else 0xFF4F5BD5
        val glyph = (title.ifEmpty { app }).take(1).uppercase()
        val open = { Senders.send(ctx, n.contentIntent); Unit }
        val actions = n.actions?.toList().orEmpty()

        // Calls: the app's own answer and decline buttons.
        if (n.category == Notification.CATEGORY_CALL) {
            val answer = actions.getOrNull(1) ?: actions.getOrNull(0)
            val decline = if (actions.size > 1) actions[0] else null
            return IslandEvent(
                id = ids.incrementAndGet(), kind = EventKind.Call,
                label = title.ifEmpty { app }, detail = if (sbn.isOngoing) "call" else "calling",
                title = title.ifEmpty { app }, text = text.ifEmpty { app },
                glyph = glyph, accent = accent, live = true, icon = icon, key = sbn.key,
                primaryAction = answer?.title?.toString(), secondaryAction = decline?.title?.toString(),
                onOpen = open,
                onPrimary = answer?.let { a -> { Senders.send(ctx, a.actionIntent); Unit } },
                onSecondary = decline?.let { a -> { Senders.send(ctx, a.actionIntent); Unit } },
            )
        }

        // Timers: a countdown chronometer, as the Clock app posts.
        if (n.`when` > 0 && x.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) &&
            x.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN)
        ) {
            val endsAt = SystemClock.elapsedRealtime() + (n.`when` - System.currentTimeMillis())
            val first = actions.getOrNull(0)
            val second = actions.getOrNull(1)
            return IslandEvent(
                id = ids.incrementAndGet(), kind = EventKind.Timer,
                label = title.ifEmpty { "Timer" }.take(14), detail = "",
                title = title.ifEmpty { "Timer" }, text = app,
                glyph = "◷", accent = 0xFFFF9F0A, live = true, icon = icon, key = sbn.key,
                endsAt = endsAt,
                primaryAction = first?.title?.toString(), secondaryAction = second?.title?.toString(),
                onOpen = open,
                onPrimary = first?.let { a -> { Senders.send(ctx, a.actionIntent); Unit } },
                onSecondary = second?.let { a -> { Senders.send(ctx, a.actionIntent); Unit } },
            )
        }

        // Other ongoing notifications (downloads, navigation, VPNs) aren't messages.
        if (sbn.isOngoing) return null

        // Messages and everything else: a reply field if the app offers one,
        // and the first other action (like "Mark as read") as the second button.
        val replyAction = actions.firstOrNull { a -> a.remoteInputs?.any { it.allowFreeFormInput } == true }
        val other = actions.firstOrNull { it !== replyAction }
        val count = x.getParcelableArray(Notification.EXTRA_MESSAGES)?.size ?: 0
        return IslandEvent(
            id = ids.incrementAndGet(), kind = EventKind.Message,
            label = title.ifEmpty { app }.take(18),
            detail = if (count > 1) "$count new" else app.take(12),
            title = title.ifEmpty { app }, text = text,
            glyph = glyph, accent = accent, live = false, icon = icon, key = sbn.key,
            primaryAction = if (replyAction != null) "Reply" else "Open",
            secondaryAction = other?.title?.toString(),
            onOpen = open,
            onPrimary = if (replyAction == null) open else null,
            onSecondary = other?.let { a -> { Senders.send(ctx, a.actionIntent); Unit } },
            onReply = replyAction?.let { a -> { t: String -> Senders.reply(ctx, a, t) } },
        )
    }

    fun appLabel(pkg: String): String = labels.getOrPut(pkg) {
        try {
            val pm = ctx.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            pkg
        }
    }

    fun appIcon(pkg: String): Bitmap? = icons.getOrPut(pkg) {
        try {
            ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96)
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }
}

package app.rainisland.island.service

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.graphics.drawable.toBitmap
import app.rainisland.island.ChatLine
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
        val title = x.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (x.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: x.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return null

        val app = appLabel(sbn.packageName)
        val icon = appIcon(sbn.packageName)
        val accent = if (n.color != 0 && n.color != Notification.COLOR_DEFAULT) n.color.toLong() and 0xFFFFFFFFL else 0xFF4F5BD5
        val glyph = (title.ifEmpty { app }).take(1).uppercase()
        val open = { Senders.open(ctx, n.contentIntent, sbn.packageName); Unit }
        val actions = n.actions?.toList().orEmpty()

        // Rides and deliveries. Checked before the "silent" and "ongoing" filters
        // below, because these apps often update one quiet, ongoing notification.
        TripParser.parse(
            sbn.packageName, title, text,
            progress = x.getInt(Notification.EXTRA_PROGRESS), max = x.getInt(Notification.EXTRA_PROGRESS_MAX),
            ongoing = sbn.isOngoing,
        )?.let { trip ->
            return IslandEvent(
                id = ids.incrementAndGet(), kind = EventKind.Trip,
                label = trip.status.take(18), detail = trip.eta.orEmpty(),
                title = trip.status, text = trip.text.ifEmpty { app },
                glyph = glyph, accent = accent, live = true, icon = icon, key = sbn.key,
                progress = trip.progress, onOpen = open,
            )
        }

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

        // Silent and minimized notifications don't interrupt, so neither does the
        // island. Clock timers are often silent, so this check comes after them.
        if (ranking != null && ranking.importance < NotificationManager.IMPORTANCE_DEFAULT) return null

        // Other ongoing notifications (downloads, navigation, VPNs) aren't messages.
        if (sbn.isOngoing) return null

        // Chats (WhatsApp, Telegram, Messages...) carry the conversation and
        // accept a typed reply. They open into a chat view with a reply field.
        val replyAction = actions.firstOrNull { a -> a.remoteInputs?.any { it.allowFreeFormInput } == true }
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        val chat = style?.let { chatLines(it, title) }.orEmpty()
        val lastIncoming = style?.let { st -> st.messages.lastOrNull { it.person != null && !isMe(it.person, st) } }
        val avatar = avatar(lastIncoming?.person) ?: largeIcon(n)
        val count = style?.messages?.size ?: 0
        val label = (style?.conversationTitle?.toString() ?: title).ifEmpty { app }
        val lastText = chat.lastOrNull()?.text ?: text

        // Everything else (YouTube, email, shopping...): no buttons. Tapping the
        // island opens the notification, as tapping it in the shade would.
        return IslandEvent(
            id = ids.incrementAndGet(), kind = EventKind.Message,
            label = label.take(18),
            detail = if (count > 1) "$count new" else app.take(12),
            title = label, text = lastText,
            glyph = glyph, accent = accent, live = false, icon = icon, avatar = avatar, key = sbn.key,
            chat = chat,
            primaryAction = if (replyAction != null) "Reply" else null,
            onOpen = open,
            onReply = replyAction?.let { a -> { t: String -> Senders.reply(ctx, a, t) } },
            // High importance means the phone shows its own pop-up for it.
            peeks = ranking != null && ranking.importance >= NotificationManager.IMPORTANCE_HIGH,
        )
    }

    private fun isMe(p: Person?, style: NotificationCompat.MessagingStyle): Boolean {
        if (p == null) return true
        val me = style.user
        return (p.key != null && p.key == me.key) || (p.name != null && p.name.toString() == me.name?.toString())
    }

    private fun chatLines(style: NotificationCompat.MessagingStyle, fallback: String): List<ChatLine> =
        style.messages.mapNotNull { m ->
            val t = m.text?.toString()?.trim().orEmpty()
            if (t.isEmpty()) return@mapNotNull null
            val mine = isMe(m.person, style)
            ChatLine(
                sender = if (mine) "You" else m.person?.name?.toString() ?: fallback,
                text = t,
                mine = mine,
                avatar = if (mine) null else avatar(m.person),
            )
        }

    /** The sender's photo, when the app attached one to the message. */
    private fun avatar(p: Person?): Bitmap? = try {
        p?.icon?.loadDrawable(ctx)?.toBitmap(96, 96)
    } catch (e: Exception) {
        null
    }

    /** The notification's large picture: a contact photo, or a channel's picture on YouTube. */
    private fun largeIcon(n: Notification): Bitmap? = try {
        n.getLargeIcon()?.loadDrawable(ctx)?.toBitmap(96, 96)
    } catch (e: Exception) {
        null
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

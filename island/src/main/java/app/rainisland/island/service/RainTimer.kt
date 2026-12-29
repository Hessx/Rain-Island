package app.rainisland.island.service

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import app.rainisland.island.EventKind
import app.rainisland.island.IslandEvent
import app.rainisland.island.IslandState
import app.rainisland.island.R

/**
 * Rain Island's own timer. It saves when the timer ends, not a number that
 * counts down, so it stays right if the app closes or the phone restarts.
 */
object RainTimer {
    private const val Key = "rain:timer"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("timer", Context.MODE_PRIVATE)

    fun start(ctx: Context, minutes: Int, label: String) {
        prefs(ctx).edit()
            .putLong("ends_at", System.currentTimeMillis() + minutes * 60_000L)
            .putString("label", label)
            .apply()
        IslandState.remove(Key) // A new timer shows even if you hid the last one.
        restore(ctx)
    }

    fun cancel(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java).cancel(alarm(ctx))
        prefs(ctx).edit().clear().apply()
        IslandState.remove(Key)
    }

    /** Shows the saved timer and sets its alarm. Safe to call again and again. */
    fun restore(ctx: Context) {
        val endsAt = prefs(ctx).getLong("ends_at", 0L)
        val left = endsAt - System.currentTimeMillis()
        if (endsAt == 0L) return
        if (left <= 0) return finish(ctx)
        val label = prefs(ctx).getString("label", null) ?: "Timer"
        ctx.getSystemService(AlarmManager::class.java)
            .setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, alarm(ctx))
        val app = ctx.applicationContext
        IslandState.show(
            IslandEvent(
                id = endsAt, kind = EventKind.Timer, label = label, detail = "", title = label, text = "Rain Island",
                glyph = "◷", accent = 0xFFFFC14D, live = true, key = Key,
                endsAt = SystemClock.elapsedRealtime() + left,
                primaryAction = "Cancel", onPrimary = { cancel(app) },
            ),
        )
    }

    /** Rings with a normal alarm-style notification, so it works even if the island is off. */
    internal fun finish(ctx: Context) {
        val label = prefs(ctx).getString("label", null) ?: return
        cancel(ctx)
        val manager = ctx.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("timer", "Timers", NotificationManager.IMPORTANCE_HIGH))
        manager.notify(
            1,
            NotificationCompat.Builder(ctx, "timer")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("$label is done")
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun alarm(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, TimerReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

/** Wakes up when the timer ends, and after a restart. */
class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = RainTimer.restore(context)
}

package app.rainisland.island.service

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.service.notification.StatusBarNotification
import java.io.File
import org.json.JSONObject

/**
 * Records what Uber, 99 and iFood really post, so TripParser can be corrected.
 * Off by default. The file stays in the app's private storage until you share or
 * clear it, and it can hold names, addresses and codes.
 */
object RideLog {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("island", Context.MODE_PRIVATE)
    private fun file(ctx: Context) = File(ctx.filesDir, "ride-log.jsonl")

    fun isOn(ctx: Context) = prefs(ctx).getBoolean("ride_log", false)
    fun setOn(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("ride_log", on).apply()
    fun clear(ctx: Context) { file(ctx).delete() }

    fun record(ctx: Context, sbn: StatusBarNotification) {
        if (sbn.packageName !in TripParser.Apps || !isOn(ctx)) return
        val n = sbn.notification
        val x = n.extras
        val line = JSONObject()
            .put("time", sbn.postTime)
            .put("package", sbn.packageName)
            .put("ongoing", sbn.isOngoing)
            .put("channel", n.channelId)
            .put("title", x.getCharSequence(Notification.EXTRA_TITLE)?.toString())
            .put("text", x.getCharSequence(Notification.EXTRA_TEXT)?.toString())
            .put("bigText", x.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString())
            .put("progress", x.getInt(Notification.EXTRA_PROGRESS))
            .put("progressMax", x.getInt(Notification.EXTRA_PROGRESS_MAX))
            .put("extras", x.keySet().sorted().joinToString())
        file(ctx).appendText("$line\n")
    }

    fun share(ctx: Context) {
        val text = file(ctx).takeIf { it.exists() }?.readText()?.takeLast(100_000) ?: return
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        ctx.startActivity(Intent.createChooser(send, "Share ride log"))
    }
}

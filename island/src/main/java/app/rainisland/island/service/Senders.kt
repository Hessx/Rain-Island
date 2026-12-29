package app.rainisland.island.service

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log

/** Sends the PendingIntents that notifications carry: open, action buttons, reply. */
internal object Senders {
    private const val TAG = "RainIsland"

    /**
     * Android 14 and later block apps from opening other apps from the background
     * unless the sender opts in. The island is a visible window the person just
     * tapped, so it opts in.
     */
    private fun options(): Bundle? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION")
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                .toBundle()
        } else null

    fun send(ctx: Context, intent: PendingIntent?, fillIn: Intent? = null): Boolean {
        if (intent == null) return false
        return try {
            intent.send(ctx, 0, fillIn, null, null, null, options())
            true
        } catch (e: PendingIntent.CanceledException) {
            Log.w(TAG, "The app cancelled that action", e)
            false
        }
    }

    /**
     * Opens what the island shows. Tries the app's own intent first; if the app
     * has cancelled it (for example Spotify after you close it), opens the app
     * itself instead, so a tap never does nothing.
     */
    fun open(ctx: Context, intent: PendingIntent?, pkg: String): Boolean {
        if (send(ctx, intent)) return true
        val launch = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return try {
            ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: RuntimeException) {
            Log.w(TAG, "Couldn't open $pkg", e)
            false
        }
    }

    /** Fills the reply text into the action's RemoteInput, like the notification shade does. */
    fun reply(ctx: Context, action: Notification.Action, text: String): Boolean {
        val inputs = action.remoteInputs?.filter { it.allowFreeFormInput } ?: return false
        if (inputs.isEmpty()) return false
        val results = Bundle().apply { inputs.forEach { putCharSequence(it.resultKey, text) } }
        val fillIn = Intent()
        RemoteInput.addResultsToIntent(inputs.toTypedArray(), fillIn, results)
        return send(ctx, action.actionIntent, fillIn)
    }
}

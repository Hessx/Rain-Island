package app.rainisland.island.service

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import app.rainisland.island.EventKind
import app.rainisland.island.IslandEvent
import app.rainisland.island.IslandState

/**
 * Follows the phone's media sessions (Spotify, YouTube Music, podcasts...) and
 * shows whatever is playing as a live event. Android only lets an app read
 * media sessions while it has notification access, so the listener owns this.
 */
internal class MediaWatcher(
    private val ctx: Context,
    private val listener: ComponentName,
    private val mapper: NotificationMapper,
) {
    private val manager = ctx.getSystemService(MediaSessionManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val callbacks = HashMap<MediaController, MediaController.Callback>()
    private var nextId = 2_000_000L

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        track(controllers.orEmpty())
    }

    fun start() {
        manager.addOnActiveSessionsChangedListener(sessionsChanged, listener, main)
        track(manager.getActiveSessions(listener))
    }

    fun stop() {
        manager.removeOnActiveSessionsChangedListener(sessionsChanged)
        callbacks.forEach { (c, cb) -> c.unregisterCallback(cb) }
        callbacks.clear()
        IslandState.removeKind(EventKind.Music)
    }

    private fun track(controllers: List<MediaController>) {
        callbacks.keys.filter { c -> controllers.none { it.sessionToken == c.sessionToken } }.forEach { gone ->
            callbacks.remove(gone)?.let { gone.unregisterCallback(it) }
        }
        controllers.filter { c -> callbacks.keys.none { it.sessionToken == c.sessionToken } }.forEach { c ->
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
                override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
                override fun onSessionDestroyed() = publish()
            }
            c.registerCallback(cb, main)
            callbacks[c] = cb
        }
        publish()
    }

    /** Shows the first session that is playing; hides music when nothing plays. */
    private fun publish() {
        val playing = callbacks.keys.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        if (playing == null) {
            IslandState.removeKind(EventKind.Music)
            return
        }
        val meta = playing.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty()
        val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val position = playing.playbackState?.position ?: 0L
        val app = mapper.appLabel(playing.packageName)
        val controls = playing.transportControls
        IslandState.show(
            IslandEvent(
                id = nextId++, kind = EventKind.Music,
                label = "Playing", detail = app.take(12),
                title = title.ifEmpty { app }, text = artist.ifEmpty { app },
                glyph = "♪", accent = 0xFF1DB954, live = true,
                icon = mapper.appIcon(playing.packageName),
                key = "media:${playing.packageName}",
                progress = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else null,
                primaryAction = "Pause", secondaryAction = "Next",
                onOpen = { playing.sessionActivity?.let { Senders.send(ctx, it) }; Unit },
                onPrimary = { controls.pause() },
                onSecondary = { controls.skipToNext() },
            ),
        )
    }
}

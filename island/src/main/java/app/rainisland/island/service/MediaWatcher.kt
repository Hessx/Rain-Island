package app.rainisland.island.service

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import app.rainisland.island.EventKind
import app.rainisland.island.IslandEvent
import app.rainisland.island.IslandState
import app.rainisland.island.Playback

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

    /** The app that played last. After a pause it stays for a moment, so you can press play again. */
    private var lastPlayed: MediaController? = null
    private val forgetPaused = Runnable {
        lastPlayed = null
        IslandState.removeKind(EventKind.Music)
    }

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
        main.removeCallbacks(forgetPaused)
        lastPlayed = null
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

    /** Shows the first session that is playing, or the one you just paused. */
    private fun publish() {
        val active = callbacks.keys.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        val paused = lastPlayed?.takeIf { last ->
            callbacks.keys.any { it.sessionToken == last.sessionToken } && last.playbackState?.state in KeepStates
        }
        val playing = active ?: paused
        main.removeCallbacks(forgetPaused)
        if (playing == null) {
            forgetPaused.run()
            return
        }
        if (lastPlayed != null && lastPlayed?.packageName != playing.packageName) IslandState.removeKind(EventKind.Music)
        lastPlayed = playing
        if (active == null) main.postDelayed(forgetPaused, PausedHoldMs)
        val state = playing.playbackState
        val meta = playing.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty()
        val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val app = mapper.appLabel(playing.packageName)
        val controls = playing.transportControls
        IslandState.show(
            IslandEvent(
                id = nextId++, kind = EventKind.Music,
                label = title.ifEmpty { app }.take(18), detail = if (active != null) "Playing" else "Paused",
                title = title.ifEmpty { app }, text = artist.ifEmpty { app },
                glyph = "♪", accent = 0xFF1DB954, live = true,
                icon = mapper.appIcon(playing.packageName),
                key = "media:${playing.packageName}",
                art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART),
                playback = Playback(
                    positionMs = state?.position?.coerceAtLeast(0L) ?: 0L,
                    durationMs = duration.coerceAtLeast(0L),
                    speed = state?.playbackSpeed ?: 1f,
                    measuredAt = state?.lastPositionUpdateTime?.takeIf { it > 0 } ?: SystemClock.elapsedRealtime(),
                    playing = active != null,
                ),
                primaryAction = if (active != null) "Pause" else "Play", secondaryAction = "Next",
                onOpen = { Senders.open(ctx, playing.sessionActivity, playing.packageName); Unit },
                onPrimary = { if (active != null) controls.pause() else controls.play() },
                onSecondary = { controls.skipToNext() },
                onPrevious = { controls.skipToPrevious() },
            ),
        )
    }

    private companion object {
        const val PausedHoldMs = 20_000L
        val KeepStates = setOf(PlaybackState.STATE_PAUSED, PlaybackState.STATE_BUFFERING)
    }
}

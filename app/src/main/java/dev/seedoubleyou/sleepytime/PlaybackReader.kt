package dev.seedoubleyou.sleepytime

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings

/** Reads what other apps are playing from their media sessions. */
class PlaybackReader(private val context: Context) {
    private val sessions = context.getSystemService(MediaSessionManager::class.java)
    private val listener = ComponentName(context, MediaAccessService::class.java)

    fun hasAccess(): Boolean =
        Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            .orEmpty().split(':')
            .any { ComponentName.unflattenFromString(it) == listener }

    /** The session that is playing, or else the most recently used one. Null when there is none. */
    fun read(): Playback? {
        val all = try {
            sessions.getActiveSessions(listener).mapNotNull { it.toPlayback() }
        } catch (_: SecurityException) {
            return null
        }
        return all.firstOrNull { it.state == Playback.State.PLAYING } ?: all.firstOrNull()
    }

    private fun MediaController.toPlayback(): Playback? {
        val current = playbackState ?: return null
        val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.takeIf { it > 0 }
        return Playback(
            app = packageName,
            title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
            duration = duration,
            position = current.positionNow().coerceIn(0, duration ?: Long.MAX_VALUE),
            state = when (current.state) {
                PlaybackState.STATE_PLAYING,
                PlaybackState.STATE_FAST_FORWARDING,
                PlaybackState.STATE_REWINDING -> Playback.State.PLAYING
                PlaybackState.STATE_PAUSED -> Playback.State.PAUSED
                PlaybackState.STATE_NONE,
                PlaybackState.STATE_STOPPED,
                PlaybackState.STATE_ERROR -> Playback.State.STOPPED
                else -> Playback.State.LOADING
            },
        )
    }

    /** Apps report a position only now and then, and expect readers to work out the rest. */
    private fun PlaybackState.positionNow(): Long {
        if (state != PlaybackState.STATE_PLAYING || lastPositionUpdateTime <= 0) return position
        val elapsed = SystemClock.elapsedRealtime() - lastPositionUpdateTime
        return position + (elapsed * playbackSpeed).toLong()
    }
}

package dev.seedoubleyou.sleepytime

/** One reading of what is playing. Times are in milliseconds. */
data class Playback(
    val app: String,
    val title: String?,
    /** Null when the app does not share it, as Netflix does. */
    val duration: Long?,
    val position: Long,
    val state: State,
) {
    enum class State { PLAYING, PAUSED, LOADING, STOPPED }
}

/**
 * Decides when the content that is playing has ended, from readings taken about once a second.
 *
 * Apps that share a duration are followed to the last second. For the others the end is inferred: playback
 * that stops, stalls or starts over without anyone touching the remote. A change that follows a button press
 * is the viewer picking something else, so the detector moves on to that content instead.
 */
class ContentEndDetector {
    private var tracked: Playback? = null
    private var sawMiddle = false
    private var interruption: Interruption? = null

    private data class Interruption(val kind: Kind, val since: Long, val byViewer: Boolean)
    private enum class Kind { GONE, PAUSED, OTHER_CONTENT }

    /**
     * Returns how long to wait before sleeping, or null while the content is still going.
     *
     * @param now current time, on the same clock as [lastKeyPress]
     * @param lastKeyPress when a remote button was last pressed
     */
    fun update(now: Long, playback: Playback?, lastKeyPress: Long): Long? {
        val viewerActive = now - lastKeyPress < VIEWER_WINDOW
        return when (playback?.state) {
            null, Playback.State.STOPPED -> onGone(now, viewerActive)
            Playback.State.PAUSED -> onPaused(now, viewerActive)
            Playback.State.LOADING -> null
            Playback.State.PLAYING -> onPlaying(now, playback, viewerActive)
        }
    }

    private fun onGone(now: Long, viewerActive: Boolean): Long? {
        val content = tracked ?: return null
        val gone = interrupt(Kind.GONE, now, viewerActive)
        if (gone.byViewer) {
            track(null)
            return null
        }
        // Stopping midway is more likely an ad break or a hiccup than the end, so give it longer to come back.
        val patience = if (content.stoppedMidway()) MIDWAY_PATIENCE else GONE_PATIENCE
        return NOTICE.takeIf { now - gone.since >= patience }
    }

    private fun onPaused(now: Long, viewerActive: Boolean): Long? {
        if (tracked == null) return null
        val pause = interrupt(Kind.PAUSED, now, viewerActive)
        return NOTICE.takeIf { !pause.byViewer && now - pause.since >= PAUSE_PATIENCE }
    }

    private fun onPlaying(now: Long, playback: Playback, viewerActive: Boolean): Long? {
        val previous = tracked
        if (previous == null || previous.isAd()) {
            track(playback)
            return null
        }
        return if (playback.isSameContentAs(previous)) {
            onSameContent(previous, playback, viewerActive)
        } else {
            onOtherContent(now, previous, playback, viewerActive)
        }
    }

    private fun onSameContent(previous: Playback, playback: Playback, viewerActive: Boolean): Long? {
        interruption = null
        val startedOver = playback.position < START && playback.position + REWIND < previous.position
        if (startedOver && !viewerActive && previous.mayHaveEnded()) return NOTICE

        tracked = playback.copy(
            title = playback.title ?: previous.title,
            duration = playback.duration ?: previous.duration,
        )
        val remaining = tracked?.remaining() ?: return null
        // A live stream sits at its "end" all the time, so only trust an end that was seen approaching.
        if (remaining > NEAR_END) sawMiddle = true
        return remaining.takeIf { sawMiddle && it <= NOTICE && !playback.isAd() }?.coerceAtLeast(0)
    }

    private fun onOtherContent(now: Long, previous: Playback, playback: Playback, viewerActive: Boolean): Long? {
        if (viewerActive || playback.app != previous.app) {
            track(playback)
            return null
        }
        if (previous.mayHaveEnded()) return NOTICE
        // Probably an ad in the middle of the content. If it keeps going, it is new content after all.
        val other = interrupt(Kind.OTHER_CONTENT, now, byViewer = false)
        if (now - other.since >= AD_PATIENCE) track(playback)
        return null
    }

    private fun interrupt(kind: Kind, now: Long, byViewer: Boolean): Interruption =
        interruption?.takeIf { it.kind == kind } ?: Interruption(kind, now, byViewer).also { interruption = it }

    private fun track(playback: Playback?) {
        tracked = playback
        interruption = null
        sawMiddle = (playback?.remaining() ?: 0) > NEAR_END
    }

    private fun Playback.remaining(): Long? = duration?.let { it - position }

    private fun Playback.isAd() = duration != null && duration < MIN_CONTENT

    private fun Playback.stoppedMidway() = (remaining() ?: 0) > NEAR_END

    private fun Playback.mayHaveEnded() = remaining()?.let { it <= NEAR_END } ?: (position >= MIN_WATCHED)

    private fun Playback.isSameContentAs(other: Playback): Boolean {
        if (app != other.app) return false
        if (title != null && other.title != null && title != other.title) return false
        if (duration == null || other.duration == null) return true
        // Live streams grow a little between readings.
        return kotlin.math.abs(duration - other.duration) <= other.duration / 10
    }

    companion object {
        /** How long the "going to sleep" notice stays up. */
        const val NOTICE = 10_000L

        private const val VIEWER_WINDOW = 8_000L
        private const val NEAR_END = 15_000L
        private const val START = 60_000L
        private const val REWIND = 30_000L
        private const val MIN_CONTENT = 60_000L
        private const val MIN_WATCHED = 180_000L
        private const val GONE_PATIENCE = 5_000L
        private const val MIDWAY_PATIENCE = 60_000L
        private const val PAUSE_PATIENCE = 60_000L
        private const val AD_PATIENCE = 180_000L
    }
}

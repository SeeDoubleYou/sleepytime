package dev.seedoubleyou.sleepytime

import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/** Holds the one timer that can be set, and tells its owner when to warn and when to sleep. */
class SleepTimer(
    private val readPlayback: () -> Playback?,
    private val lastKeyPress: () -> Long,
    private val show: (Timer?, noticeSeconds: Int?) -> Unit,
    private val onSleep: () -> Unit,
) {
    sealed interface Timer {
        data class At(val time: Long) : Timer
        data object EndOfContent : Timer
    }

    var timer: Timer? = null
        private set

    /** Set once the end of the content is known, so that a late change of mind by an app can't undo it. */
    private var sleepAt: Long? = null
    private var detector = ContentEndDetector()
    private val handler = Handler(Looper.getMainLooper())
    private val tick = Runnable { update() }

    fun sleepIn(minutes: Int) {
        val time = SystemClock.elapsedRealtime() + minutes * 60_000L
        start(Timer.At(time), time)
    }

    fun sleepAtEndOfContent() = start(Timer.EndOfContent, null)

    fun cancel() {
        handler.removeCallbacks(tick)
        timer = null
        sleepAt = null
        show(null, null)
    }

    private fun start(newTimer: Timer, time: Long?) {
        handler.removeCallbacks(tick)
        timer = newTimer
        sleepAt = time
        detector = ContentEndDetector()
        update()
    }

    private fun update() {
        val now = SystemClock.elapsedRealtime()
        if (sleepAt == null) {
            sleepAt = detector.update(now, readPlayback(), lastKeyPress())?.let { now + it }
        }
        val left = sleepAt?.let { it - now }
        if (left != null && left <= 0) {
            cancel()
            onSleep()
            return
        }
        show(timer, left?.takeIf { it <= ContentEndDetector.NOTICE }?.let { ((it + 999) / 1000).toInt() })
        handler.postDelayed(tick, minOf(left ?: TICK, TICK))
    }

    private companion object {
        const val TICK = 1_000L
    }
}

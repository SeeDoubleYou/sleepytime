package dev.seedoubleyou.sleepytime

import dev.seedoubleyou.sleepytime.Playback.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ContentEndDetectorTest {
    private val detector = ContentEndDetector()
    private var now = 1_000_000L
    private var lastKeyPress = 0L

    private fun youTube(position: Int, title: String = "Video", duration: Int = 600, state: State = State.PLAYING) =
        Playback("youtube", title, duration * 1000L, position * 1000L, state)

    private fun netflix(position: Int, state: State = State.PLAYING) =
        Playback("netflix", null, null, position * 1000L, state)

    private fun pressKey() {
        lastKeyPress = now
    }

    /** Feeds one reading per second and returns the first answer that is not null. */
    private fun watch(seconds: Int, reading: (Int) -> Playback?): Long? {
        repeat(seconds) { second ->
            now += 1000
            detector.update(now, reading(second), lastKeyPress)?.let { return it }
        }
        return null
    }

    @Test
    fun `gives notice in the last ten seconds when the length is known`() {
        assertNull(watch(90) { youTube(500 + it) })
        assertEquals(10_000L, watch(20) { youTube(590 + it) })
    }

    @Test
    fun `sleeps when the next video starts by itself`() {
        assertNull(watch(20) { youTube(569 + it) })
        assertNotNull(watch(1) { youTube(0, title = "Next video") })
    }

    @Test
    fun `follows the viewer to another video`() {
        watch(20) { youTube(100 + it) }
        pressKey()
        assertNull(watch(200) { youTube(it, title = "Other", duration = 300) })
        assertNotNull(watch(100) { youTube(200 + it, title = "Other", duration = 300) })
    }

    @Test
    fun `ignores ads before and in the middle of a video`() {
        assertNull(watch(20) { youTube(it, title = "Ad", duration = 20) })
        assertNull(watch(300) { youTube(it) })
        assertNull(watch(90) { youTube(it, title = "Long ad", duration = 90) })
        assertNull(watch(200) { youTube(300 + it) })
        assertNotNull(watch(100) { youTube(500 + it) })
    }

    @Test
    fun `waits while the viewer has paused`() {
        watch(20) { netflix(1000 + it) }
        pressKey()
        assertNull(watch(3600) { netflix(1020, State.PAUSED) })
        assertNull(watch(20) { netflix(1020 + it) })
    }

    @Test
    fun `sleeps when playback without a length pauses by itself`() {
        watch(20) { netflix(5000 + it) }
        assertNull(watch(55) { netflix(5020, State.PAUSED) })
        assertNotNull(watch(10) { netflix(5020, State.PAUSED) })
    }

    @Test
    fun `sleeps when playback without a length starts over`() {
        watch(20) { netflix(2400 + it) }
        assertNotNull(watch(1) { netflix(0) })
    }

    @Test
    fun `does not take rewinding for the end`() {
        watch(20) { netflix(2400 + it) }
        pressKey()
        assertNull(watch(30) { netflix(it) })
    }

    @Test
    fun `sleeps when the session goes away by itself`() {
        watch(20) { netflix(5000 + it) }
        assertNotNull(watch(10) { null })
    }

    @Test
    fun `waits for new content when the viewer leaves the app`() {
        watch(20) { netflix(5000 + it) }
        pressKey()
        assertNull(watch(600) { null })
        assertNull(watch(20) { youTube(it) })
    }

    @Test
    fun `never sleeps at the live edge of a stream`() {
        assertNull(watch(600) { youTube(3600 + it, title = "Live", duration = 3600 + it) })
    }
}

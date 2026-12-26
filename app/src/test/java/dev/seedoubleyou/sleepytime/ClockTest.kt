package dev.seedoubleyou.sleepytime

import org.junit.Assert.assertEquals
import org.junit.Test

class ClockTest {
    @Test
    fun `formats with and without hours`() {
        assertEquals("0:01", clock(1))
        assertEquals("15:00", clock(15 * 60_000L))
        assertEquals("1:04:05", clock(3_845_000L))
        assertEquals("0:00", clock(-5))
    }
}

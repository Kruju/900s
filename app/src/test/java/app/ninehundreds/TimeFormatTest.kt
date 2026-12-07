package app.ninehundreds

import app.ninehundreds.util.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {

    @Test
    fun countdownRoundsUp() {
        assertEquals("15:00", TimeFormat.countdown(900_000))
        assertEquals("15:00", TimeFormat.countdown(899_001))
        assertEquals("00:01", TimeFormat.countdown(1))
        assertEquals("00:00", TimeFormat.countdown(0))
        assertEquals("1:00:00", TimeFormat.countdown(3_600_000))
    }

    @Test
    fun elapsedRoundsDown() {
        assertEquals("03:18", TimeFormat.elapsed(198_999))
    }

    @Test
    fun durations() {
        assertEquals("45 s", TimeFormat.duration(45))
        assertEquals("30 min", TimeFormat.duration(1800))
        assertEquals("12 min 34 s", TimeFormat.duration(754))
        assertEquals("1 h", TimeFormat.duration(3600))
        assertEquals("1 h 30 min", TimeFormat.duration(5400))
    }
}

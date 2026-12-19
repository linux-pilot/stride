package app.stride.recording

import app.stride.recording.BodyMotionDetector.State
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class BodyMotionTest {
    /** Feeds [seconds] of samples at 20 Hz; vertical acceleration bounces by [amplitude] at [hz]. */
    private fun BodyMotionDetector.feed(fromMs: Long, seconds: Int, amplitude: Double, hz: Double = 2.8): Long {
        var t = fromMs
        repeat(seconds * 20) {
            val bounce = amplitude * sin(2 * PI * hz * t / 1000.0)
            onSample(t, 0.3f, (9.81 + bounce).toFloat(), 0.2f)
            t += 50
        }
        return t
    }

    @Test fun `running reads as moving`() {
        val d = BodyMotionDetector()
        d.feed(0, 3, amplitude = 8.0)
        assertEquals(State.MOVING, d.state)
    }

    @Test fun `standing still reads as still after the quiet period`() {
        val d = BodyMotionDetector()
        val t = d.feed(0, 3, amplitude = 8.0)
        d.feed(t, 1, amplitude = 0.05)
        assertEquals("one quiet second isn't enough", State.MOVING, d.state)
        d.feed(t + 1000, 3, amplitude = 0.05)
        assertEquals(State.STILL, d.state)
    }

    @Test fun `starting to run again flips back to moving quickly`() {
        val d = BodyMotionDetector()
        var t = d.feed(0, 5, amplitude = 0.05)
        assertEquals(State.STILL, d.state)
        t = d.feed(t, 1, amplitude = 8.0)
        assertEquals(State.MOVING, d.state)
    }

    @Test fun `phone lying on a table never reads as moving`() {
        val d = BodyMotionDetector()
        d.feed(0, 10, amplitude = 0.1)
        assertEquals(State.STILL, d.state)
    }

    @Test fun `reports only changes`() {
        val d = BodyMotionDetector()
        val changes = mutableListOf<State>()
        var t = 0L
        repeat(60) {
            d.onSample(t, 0f, (9.81 + 8 * sin(2 * PI * 2.8 * t / 1000.0)).toFloat(), 0f)?.let(changes::add)
            t += 50
        }
        assertEquals(listOf(State.MOVING), changes)
    }
}

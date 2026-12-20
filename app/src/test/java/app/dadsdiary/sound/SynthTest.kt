package app.dadsdiary.sound

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SynthTest {
    @Test
    fun everySoundIsShortAudibleAndSafe() {
        Sfx.entries.forEach { sfx ->
            val s = Synth.make(sfx)
            val seconds = s.size.toDouble() / Synth.RATE
            assertTrue("$sfx length $seconds", seconds in 0.1..2.5)
            val peak = s.maxOf { abs(it.toInt()) }
            assertTrue("$sfx is silent", peak > 3000)
            // Ends quietly, so there's no click when it stops.
            val tail = s.takeLast(Synth.RATE / 100).maxOf { abs(it.toInt()) }
            assertTrue("$sfx ends with a click: $tail", tail < peak / 3)
        }
    }

    @Test
    fun sameEveryTime() {
        assertTrue(Synth.make(Sfx.Boom).contentEquals(Synth.make(Sfx.Boom)))
    }
}

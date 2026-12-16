package app.dadsdiary.golf

import org.junit.Assert.assertEquals
import org.junit.Test

class NetTextTest {
    @Test
    fun saysHowManyShotsTheHandicapTakesOff() {
        assertEquals("Net 69: 19 shots off for handicap 18.4", netText(69, 19, 18.4))
        assertEquals("Net 71: 1 shot off for handicap 1.2", netText(71, 1, 1.2))
        assertEquals("Net 72: no shots off", netText(72, 0, null))
        assertEquals("Net 74: 2 shots added for handicap +2.1", netText(74, -2, -2.1))
    }
}

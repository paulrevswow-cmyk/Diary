package app.dadsdiary.golf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CelebrationTest {
    @Test
    fun cheersEachStepBelowPar() {
        assertEquals(Celebration.Birdie, Celebration.of(4, 3, 4))
        assertEquals(Celebration.Eagle, Celebration.of(3, 2, 4))
        assertEquals(Celebration.HoleInOne, Celebration.of(2, 1, 4))
        assertEquals(Celebration.Albatross, Celebration.of(3, 2, 5))
        assertEquals(Celebration.HoleInOne, Celebration.of(2, 1, 3))
    }

    @Test
    fun quietOtherwise() {
        assertNull(Celebration.of(null, 4, 4)) // first tap puts in par
        assertNull(Celebration.of(6, 5, 4)) // better, but still over par
        assertNull(Celebration.of(5, 4, 4)) // par is nice but not a fanfare
        assertNull(Celebration.of(2, 3, 4)) // going up
        assertNull(Celebration.of(1, null, 4)) // cleared
        assertNull(Celebration.of(4, 3, null)) // par unknown
        assertEquals(Celebration.HoleInOne, Celebration.of(2, 1, null)) // a 1 is always an ace
    }
}

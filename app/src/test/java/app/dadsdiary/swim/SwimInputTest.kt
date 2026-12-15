package app.dadsdiary.swim

import app.dadsdiary.swim.SwimInputResult.Empty
import app.dadsdiary.swim.SwimInputResult.Invalid
import app.dadsdiary.swim.SwimInputResult.Ok
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SwimInputTest {
    @Test
    fun metres() {
        assertEquals(Ok(1150, null, null), SwimInput.parse("1150", SwimUnit.Metres, "25"))
        assertEquals(Ok(1150, null, null), SwimInput.parse(" 1,150 ", SwimUnit.Metres, ""))
    }

    @Test
    fun lengthsTimesPool() {
        assertEquals(Ok(1150, 46, 25), SwimInput.parse("46", SwimUnit.Lengths, "25"))
        assertEquals(Ok(1518, 46, 33), SwimInput.parse("46", SwimUnit.Lengths, " 33 "))
    }

    @Test
    fun emptyMeansNoSwim() {
        assertEquals(Empty, SwimInput.parse("", SwimUnit.Metres, "25"))
        assertEquals(Empty, SwimInput.parse("  ", SwimUnit.Lengths, "x"))
    }

    @Test
    fun rejectsNonsense() {
        listOf("abc", "0", "-5", "12.5", "99999999999").forEach {
            assertTrue(it, SwimInput.parse(it, SwimUnit.Metres, "25") is Invalid)
        }
        assertTrue(SwimInput.parse("20001", SwimUnit.Metres, "25") is Invalid)
        assertTrue(SwimInput.parse("1001", SwimUnit.Lengths, "25") is Invalid)
        assertTrue(SwimInput.parse("40", SwimUnit.Lengths, "") is Invalid)
        assertTrue(SwimInput.parse("40", SwimUnit.Lengths, "5") is Invalid)
        assertTrue(SwimInput.parse("40", SwimUnit.Lengths, "101") is Invalid)
    }
}

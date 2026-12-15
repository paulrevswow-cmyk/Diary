package app.dadsdiary.golf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CourseDetailsTest {
    private fun parse(name: String = "Oak", holes: String = "", par: String = "", rating: String = "", slope: String = "", yards: String = "", notes: String = "") =
        CourseDetails.parse(name, holes, par, rating, slope, yards, notes)

    @Test
    fun acceptsAFullScorecard() {
        val d = parse(" Oak Park ", "18", "72", "71,34", "128", "6,412", "  Café is good ").getOrThrow()
        assertEquals(CourseDetails("Oak Park", 18, 72, 71.3, 128, 6412, "Café is good"), d)
    }

    @Test
    fun blanksAreFine() {
        val d = parse().getOrThrow()
        assertNull(d.par)
        assertNull(d.courseRating)
        assertNull(d.notes)
    }

    @Test
    fun explainsMistakes() {
        assertEquals("The course needs a name.", parse(name = " ").exceptionOrNull()?.message)
        assertEquals("Par should be a number like 72.", parse(par = "720").exceptionOrNull()?.message)
        assertEquals("Par should be a number like 72.", parse(par = "17").exceptionOrNull()?.message)
        assertEquals(18, parse(par = "18").getOrThrow().par)
        assertEquals("Slope should be between 55 and 155.", parse(slope = "200").exceptionOrNull()?.message)
        assertEquals("Course rating should be like 70.4.", parse(rating = "seventy").exceptionOrNull()?.message)
        assertEquals("Holes should be a number like 9 or 18.", parse(holes = "x").exceptionOrNull()?.message)
    }
}

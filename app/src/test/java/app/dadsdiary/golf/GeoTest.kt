package app.dadsdiary.golf

import org.junit.Assert.assertEquals
import org.junit.Test

class GeoTest {
    @Test
    fun milesBetweenKnownPlaces() {
        // London (Charing Cross) to Birmingham (New Street) is about 101 miles as the crow flies.
        val miles = Geo.miles(Place(51.5073, -0.1276), Place(52.4778, -1.8990))
        assertEquals(101.0, miles, 2.0)
        assertEquals(0.0, Geo.miles(Place(51.0, -1.0), Place(51.0, -1.0)), 1e-9)
    }

    @Test
    fun milesText() {
        assertEquals("0.4 miles", Geo.milesText(0.42))
        assertEquals("9.9 miles", Geo.milesText(9.94))
        assertEquals("23 miles", Geo.milesText(23.4))
    }
}

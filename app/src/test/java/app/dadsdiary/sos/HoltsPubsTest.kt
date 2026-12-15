package app.dadsdiary.sos

import app.dadsdiary.golf.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HoltsPubsTest {
    private val list = HoltsPubs.parse(File("src/main/assets/holts_pubs.json").readText())

    @Test
    fun theShippedListIsComplete() {
        assertEquals(126, list.pubs.size)
        assertEquals(list.pubs.size, list.pubs.map { it.url }.toSet().size)
        list.pubs.forEach { p ->
            // All in the north-west of England, with a postcode at the end of the address.
            assertTrue(p.name, p.lat in 52.9..54.2 && p.lon in -3.2..-1.8)
            assertTrue(p.name, p.address.endsWith(p.postcode))
            assertTrue(p.name, !p.phone.isNullOrBlank())
            assertTrue(p.name, !p.address.contains(", ,"))
        }
    }

    @Test
    fun nearestFirst() {
        // Manchester's Albert Square: the Ape & Apple (John Dalton St) is round the corner.
        val near = HoltsPubs.nearest(list.pubs, Place(53.4794, -2.2453), count = 3)
        assertEquals(3, near.size)
        assertEquals("Ape & Apple", near.first().pub.name)
        assertTrue(near.first().miles < 0.3)
        assertTrue(near.zipWithNext().all { (a, b) -> a.miles <= b.miles })
    }

    @Test
    fun farAwayStillFindsOne() {
        val near = HoltsPubs.nearest(list.pubs, Place(51.5073, -0.1276), count = 1).single()
        assertTrue(near.miles > 100)
    }
}

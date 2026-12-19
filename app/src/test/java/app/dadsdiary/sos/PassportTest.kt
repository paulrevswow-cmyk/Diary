package app.dadsdiary.sos

import app.dadsdiary.data.PubVisit
import app.dadsdiary.golf.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PassportTest {
    private fun pub(name: String, address: String, postcode: String, lat: Double = 53.48, lon: Double = -2.24, url: String? = null) =
        Pub(name, address, postcode, lat = lat, lon = lon, url = url)

    @Test
    fun townFromTheAddress() {
        assertEquals("St Helens", Passport.town(pub("Abbey", "Hard Lane, St Helens, Merseyside, WA10 6TL", "WA10 6TL")))
        assertEquals("Manchester", Passport.town(pub("Old Monkey", "90/92 Portland Street, Manchester, M1 4GX", "M1 4GX")))
        assertEquals("Urmston", Passport.town(pub("X", "Church Road, Urmston, Greater Manchester, M41 6HD", "M41 6HD")))
        assertNull(Passport.town(pub("X", "M1 1AA", "M1 1AA")))
    }

    @Test
    fun initialsAndKeys() {
        assertEquals("OM", Passport.initials("Old Monkey"))
        assertEquals("AA", Passport.initials("Ape & Apple"))
        assertEquals("AB", Passport.initials("Abbey"))
        assertEquals("RL", Passport.initials("The Royal Lancashire"))
        assertEquals("old-monkey", pub("Old Monkey", "a, b", "M1", url = "https://www.joseph-holt.com/pubs/old-monkey/").key)
        assertEquals("Old Monkey|M1", pub("Old Monkey", "a, b", "M1").key)
        assertTrue(Passport.tilt("old-monkey") in -7f..7f)
    }

    @Test
    fun entriesMatchStampsAndSortByDistance() {
        val near = pub("Near", "a, Town, M1", "M1", 53.48, -2.24, "https://x/pubs/near")
        val far = pub("Aardvark", "a, Town, M2", "M2", 53.60, -2.24, "https://x/pubs/far")
        val visits = listOf(PubVisit(pubKey = "far", name = "Aardvark", date = "2026-12-01"), PubVisit(pubKey = "gone", name = "Closed", date = "2026-01-01"))
        val byDistance = Passport.entries(listOf(far, near), visits, Place(53.48, -2.24))
        assertEquals(listOf("Near", "Aardvark"), byDistance.map { it.pub.name })
        assertEquals("2026-12-01", byDistance[1].visit?.date)
        assertEquals(listOf("Aardvark", "Near"), Passport.entries(listOf(near, far), visits, null).map { it.pub.name })
        assertEquals(listOf("Aardvark"), Passport.stamped(listOf(near, far), visits).map { it.first.name })
    }
}

package app.dadsdiary.golf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class OverpassTest {
    private val centre = Place(52.0, -1.0)

    // Made-up courses in the shape Overpass returns ("out center tags").
    private val answer = """
        {"version":0.6,"elements":[
          {"type":"way","id":11,"center":{"lat":52.05,"lon":-1.0},
           "tags":{"leisure":"golf_course","name":"Hilltop Golf Club","website":"www.hilltop.example",
                   "phone":"01234 567890","addr:town":"Hilltop","golf:par":"71","holes":"18"}},
          {"type":"node","id":12,"lat":52.051,"lon":-1.001,
           "tags":{"leisure":"golf_course","name":"Hilltop Golf Club","addr:city":"Elsewhere"}},
          {"type":"relation","id":13,"center":{"lat":52.2,"lon":-1.1},
           "tags":{"leisure":"golf_course","name":"Riverside & District GC","access":"private","contact:website":"https://river.example; https://other"}},
          {"type":"way","id":14,"center":{"lat":52.01,"lon":-1.0},"tags":{"leisure":"golf_course"}},
          {"type":"way","id":15,"center":{"lat":53.0,"lon":-1.0},"tags":{"leisure":"golf_course","name":"Far Away Links"}},
          {"type":"way","id":16,"center":{"lat":52.3,"lon":-1.0},"tags":{"leisure":"golf_course","name":"Odd Data GC","golf:par":"seventy","holes":"999"}}
        ]}
    """.trimIndent()

    @Test
    fun readsNamedCoursesWithinFiftyMilesNearestFirst() {
        val found = Overpass.parse(answer, centre, miles = 50.0)
        assertEquals(listOf("Hilltop Golf Club", "Riverside & District GC", "Odd Data GC"), found.map { it.name })

        val hill = found[0]
        assertEquals("way/11", hill.osmId)
        assertEquals("https://www.hilltop.example", hill.website)
        assertEquals("01234 567890", hill.phone)
        assertEquals("Hilltop", hill.town)
        assertEquals(71, hill.par)
        assertEquals(18, hill.holes)
        assertFalse(hill.privateClub)

        val river = found[1]
        assertTrue(river.privateClub)
        assertEquals("https://river.example", river.website)

        val odd = found[2]
        assertNull(odd.par)
        assertNull(odd.holes)
    }

    @Test
    fun leavesOutRangesPitchAndPuttAndClosedCourses() {
        fun way(id: Int, tags: String) = """{"type":"way","id":$id,"center":{"lat":52.01,"lon":-1.0},"tags":{"leisure":"golf_course",$tags}}"""
        val text = """{"elements":[""" + listOf(
            way(1, "\"name\":\"Halfpenny Hill Golf Club & Driving Range\""),
            way(2, "\"name\":\"Copse Grange Golf Course\",\"golf:course\":\"9_hole\""),
            way(3, "\"name\":\"Town Golf Range\""),
            way(4, "\"name\":\"Park Pitch & Putt\""),
            way(5, "\"name\":\"Some Golf\",\"golf:course\":\"pitch_and_putt\""),
            way(6, "\"name\":\"Old Course (closed)\""),
            way(7, "\"name\":\"Swing Indoor Golf\""),
            way(8, "\"name\":\"Practice\",\"golf\":\"driving_range\""),
            way(9, "\"name\":\"Meadow Golf Club\",\"description\":\"18 hole Par 71\""),
            way(10, "\"name\":\"Church Farm 9 Hole Golf Course\""),
        ).joinToString(",") + "]}"
        val found = Overpass.parse(text, centre)
        assertEquals(
            listOf("Church Farm 9 Hole Golf Course", "Copse Grange Golf Course", "Halfpenny Hill Golf Club & Driving Range", "Meadow Golf Club"),
            found.map { it.name }.sorted(),
        )
        assertEquals(9, found.first { it.name.startsWith("Church") }.holes)
        assertEquals(9, found.first { it.name.startsWith("Copse") }.holes)
        val meadow = found.first { it.name.startsWith("Meadow") }
        assertEquals(18, meadow.holes)
        assertEquals(71, meadow.par)
    }

    @Test
    fun emptyAndBadAnswers() {
        assertTrue(Overpass.parse("""{"elements":[]}""", centre).isEmpty())
        assertThrows(IOException::class.java) { Overpass.parse("<html>Not found</html>", centre) }
    }

    @Test
    fun queryAsksForCoursesInABoxAroundThePoint() {
        val q = Overpass.query(Place(51.5, -0.5), miles = 50.0)
        // 50 miles is 0.7246° of latitude, and 1.1612° of longitude at 51.5° north.
        assertTrue(q, q.contains("[bbox:50.7754,-1.6612,52.2246,0.6612]"))
        assertTrue(q.contains("""nwr["leisure"="golf_course"];"""))
        assertTrue(q.startsWith("[out:json]"))
        assertTrue(q.endsWith("out center tags;"))
    }

    @Test
    fun searchesTwentyMilesByDefault() {
        assertEquals(20.0, Geo.SEARCH_MILES, 0.0)
        // 20 miles is 0.2899° of latitude.
        assertTrue(Overpass.query(Place(51.5, -0.5)).contains("[bbox:51.2101,"))
    }

    @Test
    fun busyAnswersAreRecognised() {
        val html = "<?xml version=\"1.0\"?><html><body><p>Error: runtime error: open64 ... The server is probably too busy to handle your request.</p></body></html>"
        assertThrows(FinderBusyException::class.java) { Overpass.parse(html, centre) }
        val timedOut = """{"elements":[{"type":"node","id":1,"lat":52.0,"lon":-1.0,"tags":{"name":"Half A Golf Club"}}],"remark":"runtime error: Query timed out in \"query\" at line 1 after 61 seconds."}"""
        assertThrows(FinderBusyException::class.java) { Overpass.parse(timedOut, centre) }
        // Other remarks are harmless.
        assertEquals(1, Overpass.parse("""{"elements":[{"type":"node","id":1,"lat":52.0,"lon":-1.0,"tags":{"name":"A Golf Club"}}],"remark":"note"}""", centre).size)
    }

    @Test
    fun sameName() {
        assertTrue(Overpass.sameName("Riverside & District GC", "riverside and district g.c."))
        assertFalse(Overpass.sameName("Hilltop", "Hilltop Two"))
    }

    /** Checks a real Overpass answer saved locally (not committed): OVERPASS_SAMPLE=/path/to/answer.json */
    @Test
    fun realAnswerIfAvailable() {
        val path = System.getenv("OVERPASS_SAMPLE") ?: return
        val found = Overpass.parse(java.io.File(path).readText(), Place(52.4778, -1.8990))
        println("Real sample: ${found.size} courses; with par ${found.count { it.par != null }}, holes ${found.count { it.holes != null }}, website ${found.count { it.website != null }}")
        found.take(12).forEach { println("  ${"%.1f".format(Geo.miles(Place(52.4778, -1.8990), it.place))} mi  ${it.name}  par=${it.par} holes=${it.holes} town=${it.town}") }
        assertTrue(found.isNotEmpty())
        assertEquals(found.size, found.map { it.osmId }.toSet().size)
    }
}

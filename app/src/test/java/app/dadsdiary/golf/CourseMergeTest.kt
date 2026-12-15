package app.dadsdiary.golf

import app.dadsdiary.data.GolfCourse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseMergeTest {
    private val found = FoundCourse("way/1", "Oak Park", Place(51.0, -1.0), town = "Oakley", website = "https://oak.example", par = 70, holes = 18)

    @Test
    fun newCoursesAreAdded() {
        val r = CourseMerge.merge(emptyList(), listOf(found))
        assertEquals(1, r.inserts.size)
        assertEquals("Oak Park", r.inserts[0].name)
        assertEquals(70, r.inserts[0].par)
        assertTrue(r.updates.isEmpty())
    }

    @Test
    fun dadsDetailsAreNeverOverwritten() {
        val mine = GolfCourse(id = 5, osmId = "way/1", name = "Oak Park (Old Course)", lat = 51.0, lon = -1.0, par = 72, holes = 18, myRating = 9, notes = "Lovely")
        val r = CourseMerge.merge(listOf(mine), listOf(found.copy(website = "https://new.example")))
        val updated = r.updates.single()
        assertEquals("Oak Park (Old Course)", updated.name)
        assertEquals(72, updated.par)
        assertEquals(9, updated.myRating)
        assertEquals("Lovely", updated.notes)
        assertEquals("https://new.example", updated.website)
        assertTrue(r.inserts.isEmpty())
    }

    @Test
    fun unchangedCoursesAreLeftAlone() {
        val saved = CourseMerge.merge(emptyList(), listOf(found)).inserts.single().copy(id = 3)
        val r = CourseMerge.merge(listOf(saved), listOf(found))
        assertTrue(r.inserts.isEmpty() && r.updates.isEmpty())
    }

    @Test
    fun aHandAddedCourseIsLinkedNotDuplicated() {
        val handAdded = GolfCourse(id = 8, name = "oak park", par = 69)
        val r = CourseMerge.merge(listOf(handAdded), listOf(found))
        assertTrue(r.inserts.isEmpty())
        val linked = r.updates.single()
        assertEquals(8, linked.id)
        assertEquals("way/1", linked.osmId)
        assertEquals(51.0, linked.lat!!, 0.0)
        assertEquals(69, linked.par)
    }
}

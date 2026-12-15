package app.dadsdiary.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsdiary.golf.FoundCourse
import app.dadsdiary.golf.Place
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GolfStoreTest {
    private lateinit var db: AppDatabase
    private lateinit var store: GolfStore

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java).build()
        store = GolfStore(db)
    }

    @After
    fun tearDown() = db.close()

    private val found = FoundCourse("way/1", "Oak Park Golf Club", Place(51.0, -1.0), town = "Oakley", par = 70)

    @Test
    fun rescanKeepsDadsDetailsAndRounds() = runTest {
        assertEquals(1, store.saveFound(listOf(found)))
        val id = db.golfDao().allCourses().single().id
        store.updateCourse(id) { it.copy(par = 72, courseRating = 71.3, slope = 130, myRating = 8, notes = "Hilly") }
        store.saveRound(GolfRound(courseId = id, date = "2026-06-01", score = 90, handicap = 18.0))

        assertEquals(0, store.saveFound(listOf(found.copy(website = "https://oak.example", par = 69))))
        val c = db.golfDao().allCourses().single()
        assertEquals(72, c.par)
        assertEquals(8, c.myRating)
        assertEquals("Hilly", c.notes)
        assertEquals("https://oak.example", c.website)
        assertEquals(1, db.golfDao().allRounds().size)
    }

    @Test
    fun deletingACourseDeletesItsRounds() = runTest {
        val id = store.addCourse("  Back Nine  ")
        assertEquals("Back Nine", db.golfDao().course(id)?.name)
        store.saveRound(GolfRound(courseId = id, date = "2026-06-01", score = 45))
        store.deleteCourse(id)
        assertTrue(db.golfDao().allCourses().isEmpty())
        assertEquals(0, db.golfDao().roundCount().first())
    }
}

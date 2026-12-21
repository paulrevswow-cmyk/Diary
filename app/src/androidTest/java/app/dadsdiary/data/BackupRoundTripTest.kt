package app.dadsdiary.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class BackupRoundTripTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java).build()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun sayingsKeepTheirOrder() = runTest {
        val dao = db.sayingDao()
        assertEquals(0, dao.nextPosition())
        dao.insert(Saying(text = "First", position = dao.nextPosition(), createdAt = 0))
        dao.insert(Saying(text = "Second", position = dao.nextPosition(), createdAt = 0))
        val first = dao.observeAll().first().first()
        dao.updateText(first.id, "First, changed")
        assertEquals(listOf("First, changed", "Second"), dao.observeAll().first().map { it.text })
        dao.delete(first.id)
        assertEquals(listOf("Second"), dao.observeAll().first().map { it.text })
        assertEquals(2, dao.nextPosition())
    }

    @Test
    fun saveThenRestoreGivesTheSameData() = runTest {
        val original = BackupFile(
            format = BackupFile.FORMAT, version = BackupFile.VERSION,
            diary = listOf(BackupFile.DiaryItem("2017-08-19", "Golf / Pint"), BackupFile.DiaryItem("2025-06-12", "Swim\nTea")),
            swims = listOf(BackupFile.SwimItem("2017-08-02", 500), BackupFile.SwimItem("2017-09-04", 1150, 46, 25)),
            // One from the spreadsheet (no date) and one added in the app.
            sayings = listOf(BackupFile.SayingItem("A"), BackupFile.SayingItem("B", added = "2026-11-30")),
            // Refs follow the export's order (by name), so these come back unchanged.
            golf = BackupFile.GolfSection(
                handicap = 18.4,
                courses = listOf(
                    BackupFile.CourseItem(
                        "c1", "Elm Links", osmId = "way/7", lat = 52.1, lon = -1.2, town = "Elm", website = "https://elm.example",
                        phone = "01234 567890", holes = 18, par = 72, courseRating = 71.3, slope = 130, yards = 6400,
                        privateClub = true, myRating = 8, notes = "Hilly", hidden = false,
                    ),
                    BackupFile.CourseItem("c2", "Oak Nine", holes = 9, playedBefore = true, hidden = true, holePars = listOf(4, 3, null, 5, 4, 4, 3, 5, 4)),
                ),
                rounds = listOf(
                    BackupFile.RoundItem("c1", "2026-05-01", 95, 19.0, "Wet"),
                    BackupFile.RoundItem("c1", "2026-06-01", 88),
                    BackupFile.RoundItem("c2", "2026-06-02", 44, 18.4),
                    BackupFile.RoundItem("c2", "2026-06-03", 9, 18.4, holeScores = listOf(5, 4, null, null, null, null, null, null, null)),
                ),
            ),
            pubs = listOf(
                BackupFile.PubVisitItem("old-monkey", "Old Monkey", "2026-11-01"),
                BackupFile.PubVisitItem("ape-apple", "Ape & Apple", "2026-12-05", rating = 4, note = "Good Bitter"),
            ),
            weather = listOf(
                BackupFile.WeatherItem("2017-08-19", 61, 18.5, 11.25, 2.4),
                BackupFile.WeatherItem("2025-06-12", 0, 24.0, 12.0),
            ),
        )
        db.replaceAllWith(original)
        val exported = db.exportBackup(Instant.parse("2026-12-15T10:00:00Z"), handicap = 18.4)
        assertEquals(original.copy(exportedAt = "2026-12-15T10:00:00Z"), exported)
        // Only the dated one counts as added since 25 November, for the medals.
        val since = java.time.LocalDate.of(2026, 11, 25).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals(1, db.sayingDao().countAddedSince(since).first())

        // Through the file format and back into an emptied database.
        db.replaceAllWith(BackupFile(BackupFile.FORMAT, 1))
        db.replaceAllWith(BackupFile.parse(BackupFile.encode(exported)))
        assertEquals(exported, db.exportBackup(Instant.parse("2026-12-15T10:00:00Z"), handicap = 18.4))
    }
}

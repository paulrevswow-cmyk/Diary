package app.dadsdiary.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Dad's phone has a version 1 database: upgrading must keep every report, swim and saying. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val name = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun version1To4KeepsEverything() = runTest {
        helper.createDatabase(name, 1).apply {
            execSQL("INSERT INTO diary_entry (date, text, created_at, updated_at) VALUES ('2020-01-02', 'Swim / golf with Ste', 1, 1)")
            execSQL("INSERT INTO swim (date, metres, lengths, pool_metres) VALUES ('2020-01-02', 1150, 46, 25)")
            execSQL("INSERT INTO saying (text, position, created_at) VALUES ('Close the door', 0, 1)")
            close()
        }
        helper.runMigrationsAndValidate(name, 4, true, *MIGRATIONS).close()

        val db = Room.databaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java, name)
            .addMigrations(*MIGRATIONS).build()
        try {
            assertEquals("Swim / golf with Ste", db.diaryDao().getByDate("2020-01-02")?.text)
            assertEquals(listOf("2020-01-02"), db.diaryDao().search("golf*", "[", "]").first().map { it.date })
            assertEquals(1150, db.swimDao().all().single().metres)
            assertEquals("Close the door", db.sayingDao().all().single().text)
            assertEquals(0, db.golfDao().roundCount().first())
            val id = db.golfDao().insertCourse(GolfCourse(name = "Test Links", par = 72))
            assertEquals("Test Links", db.golfDao().course(id)?.name)
        } finally {
            db.close()
        }
    }

    @Test
    fun version2To4KeepsGolf() = runTest {
        val n = "migration-test-2.db"
        helper.createDatabase(n, 2).apply {
            execSQL("INSERT INTO golf_course (id, name, par, private_club, played_before, hidden, my_rating) VALUES (1, 'Oak Park', 72, 0, 0, 0, 8)")
            execSQL("INSERT INTO golf_round (course_id, date, score, handicap) VALUES (1, '2026-06-01', 90, 18.4)")
            close()
        }
        helper.runMigrationsAndValidate(n, 4, true, *MIGRATIONS).close()
        val db = Room.databaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java, n)
            .addMigrations(*MIGRATIONS).build()
        try {
            val c = db.golfDao().allCourses().single()
            assertEquals(8, c.myRating)
            assertEquals(null, c.holePars)
            val r = db.golfDao().allRounds().single()
            assertEquals(90, r.score)
            assertEquals(null, r.holeScores)
        } finally {
            db.close()
        }
    }

    @Test
    fun version3To4KeepsEverythingAndAddsThePassport() = runTest {
        val n = "migration-test-3.db"
        helper.createDatabase(n, 3).apply {
            execSQL("INSERT INTO diary_entry (date, text, created_at, updated_at) VALUES ('2026-12-01', 'Pint at the Old Monkey', 1, 1)")
            execSQL("INSERT INTO golf_course (id, name, par, private_club, played_before, hidden, hole_pars) VALUES (1, 'Oak Park', 72, 0, 0, 0, '4,4,3')")
            close()
        }
        helper.runMigrationsAndValidate(n, 4, true, *MIGRATIONS).close()
        val db = Room.databaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java, n)
            .addMigrations(*MIGRATIONS).build()
        try {
            assertEquals("Pint at the Old Monkey", db.diaryDao().getByDate("2026-12-01")?.text)
            assertEquals("4,4,3", db.golfDao().allCourses().single().holePars)
            assertEquals(0, db.pubVisitDao().all().size)
            db.pubVisitDao().insert(PubVisit(pubKey = "old-monkey", name = "Old Monkey", date = "2026-12-01"))
            db.pubVisitDao().insert(PubVisit(pubKey = "old-monkey", name = "Old Monkey", date = "2026-12-09"))
            assertEquals("2026-12-01", db.pubVisitDao().all().single().date) // the first visit stays
        } finally {
            db.close()
        }
    }

    @Test
    fun version4To5KeepsEverythingAndAddsPhotos() = runTest {
        val n = "migration-test-4.db"
        helper.createDatabase(n, 4).apply {
            execSQL("INSERT INTO diary_entry (date, text, created_at, updated_at) VALUES ('2026-12-01', 'Pint at the Old Monkey', 1, 1)")
            execSQL("INSERT INTO pub_visit (pub_key, name, date) VALUES ('old-monkey', 'Old Monkey', '2026-12-01')")
            close()
        }
        helper.runMigrationsAndValidate(n, 5, true, *MIGRATIONS).close()
        val db = Room.databaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java, n)
            .addMigrations(*MIGRATIONS).build()
        try {
            assertEquals("Pint at the Old Monkey", db.diaryDao().getByDate("2026-12-01")?.text)
            assertEquals("old-monkey", db.pubVisitDao().all().single().pubKey)
            db.photoDao().insert(Photo(date = "2026-12-01", file = "a.jpg", addedAt = 2))
            db.photoDao().insert(Photo(date = "2026-12-01", file = "b.jpg", addedAt = 1))
            assertEquals(listOf("b.jpg", "a.jpg"), db.photoDao().observeOn("2026-12-01").first().map { it.file })
        } finally {
            db.close()
        }
    }

    @Test
    fun version5To6KeepsStampsAndAddsVerdicts() = runTest {
        val n = "migration-test-5.db"
        helper.createDatabase(n, 5).apply {
            execSQL("INSERT INTO pub_visit (pub_key, name, date) VALUES ('old-monkey', 'Old Monkey', '2026-12-01')")
            execSQL("INSERT INTO photo (date, file, added_at) VALUES ('2026-12-01', 'a.jpg', 1)")
            close()
        }
        helper.runMigrationsAndValidate(n, 6, true, *MIGRATIONS).close()
        val db = Room.databaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java, n)
            .addMigrations(*MIGRATIONS).build()
        try {
            assertEquals(null, db.pubVisitDao().all().single().rating)
            db.pubVisitDao().setVerdict("old-monkey", 5, "Best in town")
            assertEquals(5, db.pubVisitDao().all().single().rating)
            assertEquals("Best in town", db.pubVisitDao().all().single().note)
            assertEquals("a.jpg", db.photoDao().all().single().file)
        } finally {
            db.close()
        }
    }

    @Test
    fun version6To7KeepsEverythingAndAddsWeather() = runTest {
        val n = "migration-test-6.db"
        helper.createDatabase(n, 6).apply {
            execSQL("INSERT INTO diary_entry (date, text, created_at, updated_at) VALUES ('2026-12-01', 'Golf in the rain', 0, 0)")
            execSQL("INSERT INTO pub_visit (pub_key, name, date, rating, note) VALUES ('old-monkey', 'Old Monkey', '2026-12-01', 4, 'Good')")
            close()
        }
        helper.runMigrationsAndValidate(n, 7, true, *MIGRATIONS).close()
        val db = Room.databaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java, n)
            .addMigrations(*MIGRATIONS).build()
        try {
            assertEquals(4, db.pubVisitDao().all().single().rating)
            assertEquals(listOf("2026-12-01"), db.weatherDao().reportDatesWithout())
            db.weatherDao().upsertAll(listOf(DayWeather("2026-12-01", 63, 8.0, 5.0, 4.1, 1)))
            assertEquals(63, db.weatherDao().get("2026-12-01")?.code)
            assertEquals(emptyList<String>(), db.weatherDao().reportDatesWithout())
            // Fetching again replaces the day's forecast.
            db.weatherDao().upsertAll(listOf(DayWeather("2026-12-01", 61, 9.0, 4.0, 1.0, 2)))
            assertEquals(61, db.weatherDao().all().single().code)
        } finally {
            db.close()
        }
    }
}

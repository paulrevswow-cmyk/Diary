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
    fun version1To2KeepsEverything() = runTest {
        helper.createDatabase(name, 1).apply {
            execSQL("INSERT INTO diary_entry (date, text, created_at, updated_at) VALUES ('2020-01-02', 'Swim / golf with Ste', 1, 1)")
            execSQL("INSERT INTO swim (date, metres, lengths, pool_metres) VALUES ('2020-01-02', 1150, 46, 25)")
            execSQL("INSERT INTO saying (text, position, created_at) VALUES ('Close the door', 0, 1)")
            close()
        }
        helper.runMigrationsAndValidate(name, 2, true, *MIGRATIONS).close()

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
}

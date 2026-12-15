package app.dadsdiary.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Runs on a real (emulated) Android device in CI: checks the SQL, triggers and constraints. */
@RunWith(AndroidJUnit4::class)
class RoomDiaryStoreTest {
    private lateinit var db: AppDatabase
    private var now = 1_000L
    private lateinit var store: RoomDiaryStore
    private val day = LocalDate.of(2026, 12, 15)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            AppDatabase::class.java,
        ).build()
        store = RoomDiaryStore(db) { now }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun insertThenUpdateKeepsOneRowPerDay() = runTest {
        store.save(day, "First draft")
        now = 2_000L
        store.save(day, "Second draft")
        val rows = db.diaryDao().all()
        assertEquals(1, rows.size)
        assertEquals("Second draft", rows[0].text)
        assertEquals(1_000L, rows[0].createdAt)
        assertEquals(2_000L, rows[0].updatedAt)
        assertEquals("Second draft", store.load(day))
    }

    @Test
    fun blankTextDeletesTheDay() = runTest {
        store.save(day, "Something")
        store.save(day, "   ")
        assertNull(db.diaryDao().getByDate(day.toString()))
        assertEquals("", store.load(day))
        assertEquals(0, db.diaryDao().count().first())
    }

    @Test
    fun blankTextForEmptyDayDoesNothing() = runTest {
        store.save(day, "")
        assertEquals(0, db.diaryDao().count().first())
    }

    @Test
    fun searchIndexFollowsEdits() = runTest {
        store.save(day, "Swam forty lengths")
        assertEquals(1, ftsCount("forty"))
        store.save(day, "Played golf instead")
        assertEquals(0, ftsCount("forty"))
        assertEquals(1, ftsCount("golf"))
        store.save(day, "")
        assertEquals(0, ftsCount("golf"))
    }

    @Test
    fun importReplacesEverything() = runTest {
        store.save(day, "Will be replaced")
        val file = BackupFile(
            format = BackupFile.FORMAT, version = 1,
            diary = listOf(BackupFile.DiaryItem("2020-01-01", "New year swim")),
            swims = listOf(BackupFile.SwimItem("2020-01-01", 1150, 46, 25)),
            sayings = listOf(BackupFile.SayingItem("Close the door")),
        )
        db.replaceAllWith(file)
        assertEquals("", store.load(day))
        assertEquals("New year swim", store.load(LocalDate.of(2020, 1, 1)))
        assertEquals(1150L, db.swimDao().totalMetres().first())
        assertEquals(1, ftsCount("swim"))
    }

    private fun ftsCount(word: String): Int =
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM diary_fts WHERE diary_fts MATCH ?", arrayOf(word))
            .use { it.moveToFirst(); it.getInt(0) }
}

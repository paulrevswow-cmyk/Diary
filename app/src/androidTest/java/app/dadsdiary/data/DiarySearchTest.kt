package app.dadsdiary.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsdiary.diary.SearchQuery
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Full-text search against real SQLite on a device. */
@RunWith(AndroidJUnit4::class)
class DiarySearchTest {
    private lateinit var db: AppDatabase
    private val dao get() = db.diaryDao()

    @Before
    fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            AppDatabase::class.java,
        ).build()
        db.replaceAllWith(
            BackupFile(
                format = BackupFile.FORMAT, version = 1,
                diary = listOf(
                    BackupFile.DiaryItem("2017-08-19", "Worst game of golf ever with Dave at Baildon"),
                    BackupFile.DiaryItem("2019-12-15", "Swimming 40 lengths / Tesco"),
                    BackupFile.DiaryItem("2022-04-21", "New hip fitted / Golf is off for a while"),
                    BackupFile.DiaryItem("2025-06-12", "Pint in the Wellington with Ross"),
                ),
            ),
        )
    }

    @After
    fun tearDown() = db.close()

    private suspend fun search(typed: String) =
        dao.search(SearchQuery.toFtsMatch(typed)!!, SearchQuery.START, SearchQuery.END).first()

    @Test
    fun findsWordsNewestFirstIgnoringCase() = runTest {
        assertEquals(listOf("2022-04-21", "2017-08-19"), search("GOLF").map { it.date })
    }

    @Test
    fun lastWordCanBePartial() = runTest {
        assertEquals(listOf("2017-08-19"), search("golf bail").map { it.date })
        assertEquals(listOf("2019-12-15"), search("swim").map { it.date })
    }

    @Test
    fun allWordsMustMatch() = runTest {
        assertTrue(search("golf tesco").isEmpty())
    }

    @Test
    fun snippetMarksTheMatches() = runTest {
        val h = SearchQuery.parseSnippet(search("wellington").single().snippet)
        assertEquals("Wellington", h.text.substring(h.highlights.single()))
    }

    @Test
    fun searchSeesNewAndEditedEntries() = runTest {
        val store = RoomDiaryStore(db)
        store.save(java.time.LocalDate.of(2026, 12, 15), "Golf again at last")
        assertEquals("2026-12-15", search("golf").first().date)
    }

    @Test
    fun onThisDayFindsEarlierYearsOnly() = runTest {
        assertEquals(listOf("2019-12-15"), dao.onThisDay("12-15", "2026-12-15").first().map { it.date })
        assertTrue(dao.onThisDay("12-15", "2019-12-15").first().isEmpty())
    }

    @Test
    fun previewsNewestFirst() = runTest {
        val p = dao.previews().first()
        assertEquals("2025-06-12", p.first().date)
        assertEquals(4, p.size)
    }
}

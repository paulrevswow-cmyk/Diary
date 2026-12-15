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
            format = BackupFile.FORMAT, version = 1,
            diary = listOf(BackupFile.DiaryItem("2017-08-19", "Golf / Pint"), BackupFile.DiaryItem("2025-06-12", "Swim\nTea")),
            swims = listOf(BackupFile.SwimItem("2017-08-02", 500), BackupFile.SwimItem("2017-09-04", 1150, 46, 25)),
            sayings = listOf(BackupFile.SayingItem("A"), BackupFile.SayingItem("B")),
        )
        db.replaceAllWith(original)
        val exported = db.exportBackup(Instant.parse("2026-12-15T10:00:00Z"))
        assertEquals(original.copy(exportedAt = "2026-12-15T10:00:00Z"), exported)

        // Through the file format and back into an emptied database.
        db.replaceAllWith(BackupFile(BackupFile.FORMAT, 1))
        db.replaceAllWith(BackupFile.parse(BackupFile.encode(exported)))
        assertEquals(exported, db.exportBackup(Instant.parse("2026-12-15T10:00:00Z")))
    }
}

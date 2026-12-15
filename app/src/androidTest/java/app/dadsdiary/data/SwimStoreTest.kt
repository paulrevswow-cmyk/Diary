package app.dadsdiary.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsdiary.swim.DaySwim
import app.dadsdiary.swim.toDaySwims
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class SwimStoreTest {
    private lateinit var db: AppDatabase
    private lateinit var store: SwimStore
    private val day = LocalDate.of(2026, 12, 15)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            AppDatabase::class.java,
        ).build()
        store = SwimStore(db)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun swimsOn(d: LocalDate) = db.swimDao().observeOn(d.toString()).first().toDaySwims()

    @Test
    fun setReplacesAndRemoves() = runTest {
        store.setDaySwim(day, DaySwim(day, 1150, 46, 25))
        assertEquals(listOf(DaySwim(day, 1150, 46, 25)), swimsOn(day))
        store.setDaySwim(day, DaySwim(day, 800))
        assertEquals(listOf(DaySwim(day, 800)), swimsOn(day))
        assertEquals(1, db.swimDao().count().first())
        store.setDaySwim(day, null)
        assertTrue(swimsOn(day).isEmpty())
    }

    @Test
    fun otherDaysUntouched() = runTest {
        val other = day.minusDays(1)
        store.setDaySwim(other, DaySwim(other, 500))
        store.setDaySwim(day, DaySwim(day, 1000))
        store.setDaySwim(day, null)
        assertEquals(listOf(DaySwim(other, 500)), swimsOn(other))
        assertEquals(500L, db.swimDao().totalMetres().first())
    }

    @Test
    fun observeAllNewestFirst() = runTest {
        store.setDaySwim(day.minusDays(2), DaySwim(day.minusDays(2), 1))
        store.setDaySwim(day, DaySwim(day, 2))
        assertEquals(listOf(day, day.minusDays(2)), db.swimDao().observeAll().first().toDaySwims().map { it.date })
    }
}

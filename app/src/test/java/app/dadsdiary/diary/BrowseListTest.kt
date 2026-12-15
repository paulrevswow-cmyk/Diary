package app.dadsdiary.diary

import app.dadsdiary.data.EntryPreview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class BrowseListTest {
    private fun e(date: String) = EntryPreview(date, "text $date")

    @Test
    fun groupsByMonthNewestFirstWithYearStarts() {
        val list = buildBrowseList(
            listOf(e("2025-06-12"), e("2025-06-10"), e("2025-05-01"), e("2024-12-31"), e("2017-08-19")),
            onThisDay = emptyList(),
        )
        val shape = list.rows.map {
            when (it) {
                is BrowseRow.MonthHeader -> "${it.month}(${it.count})"
                is BrowseRow.Entry -> it.entry.date
                is BrowseRow.OnThisDay -> "otd"
            }
        }
        assertEquals(
            listOf(
                "2025-06(2)", "2025-06-12", "2025-06-10",
                "2025-05(1)", "2025-05-01",
                "2024-12(1)", "2024-12-31",
                "2017-08(1)", "2017-08-19",
            ),
            shape,
        )
        assertEquals(listOf(2025 to 0, 2024 to 5, 2017 to 7), list.yearStarts)
        assertEquals(YearMonth.of(2024, 12), (list.rows[5] as BrowseRow.MonthHeader).month)
    }

    @Test
    fun onThisDayCardComesFirstAndShiftsIndexes() {
        val list = buildBrowseList(listOf(e("2025-06-12"), e("2024-01-01")), onThisDay = listOf(e("2020-12-15")))
        assertTrue(list.rows[0] is BrowseRow.OnThisDay)
        assertEquals(listOf(2025 to 1, 2024 to 3), list.yearStarts)
    }

    @Test
    fun keysAreUnique() {
        val list = buildBrowseList(listOf(e("2025-06-12"), e("2025-06-11")), onThisDay = listOf(e("2020-06-12")))
        assertEquals(list.rows.size, list.rows.map { it.key }.toSet().size)
    }

    @Test
    fun empty() {
        val list = buildBrowseList(emptyList(), emptyList())
        assertTrue(list.rows.isEmpty())
        assertTrue(list.yearStarts.isEmpty())
    }
}

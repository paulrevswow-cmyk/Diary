package app.dadsdiary.diary

import app.dadsdiary.data.EntryPreview
import java.time.LocalDate
import java.time.YearMonth

/** One row of the browse list. */
sealed interface BrowseRow {
    val key: String

    data class OnThisDay(val entries: List<EntryPreview>) : BrowseRow {
        override val key get() = "on-this-day"
    }

    data class MonthHeader(val month: YearMonth, val count: Int) : BrowseRow {
        override val key get() = "m-$month"
    }

    data class Entry(val entry: EntryPreview) : BrowseRow {
        val date: LocalDate get() = LocalDate.parse(entry.date)
        override val key get() = "e-${entry.date}"
    }
}

data class BrowseList(
    val rows: List<BrowseRow>,
    /** Years newest first, with the row index each one starts at (for the year buttons). */
    val yearStarts: List<Pair<Int, Int>>,
)

/** Builds the browse list: optional "On this day" card, then entries newest first under month headings. */
fun buildBrowseList(entries: List<EntryPreview>, onThisDay: List<EntryPreview>): BrowseList {
    val rows = mutableListOf<BrowseRow>()
    val yearStarts = mutableListOf<Pair<Int, Int>>()
    if (onThisDay.isNotEmpty()) rows += BrowseRow.OnThisDay(onThisDay)
    val byMonth = entries.groupBy { YearMonth.parse(it.date.substring(0, 7)) } // keeps newest-first order
    for ((month, inMonth) in byMonth) {
        if (yearStarts.lastOrNull()?.first != month.year) yearStarts += month.year to rows.size
        rows += BrowseRow.MonthHeader(month, inMonth.size)
        inMonth.forEach { rows += BrowseRow.Entry(it) }
    }
    return BrowseList(rows, yearStarts)
}

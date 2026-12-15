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
    /** Years in list order, with the row index each one starts at (for the year buttons). */
    val yearStarts: List<Pair<Int, Int>>,
    /** Months in list order, with the row index of each month's heading (for the month buttons). */
    val monthStarts: List<Pair<YearMonth, Int>> = emptyList(),
) {
    /** The months of [year] that have files, in list order. */
    fun monthsOf(year: Int?): List<Pair<YearMonth, Int>> = monthStarts.filter { it.first.year == year }
}

/** How the Files list is ordered. */
enum class FilesOrder(val label: String) { NewestFirst("Newest first"), OldestFirst("Oldest first") }

/**
 * Builds the browse list: optional "On this day" card, then entries under month headings.
 * [entries] come newest first; [order] can turn the whole list round.
 */
fun buildBrowseList(
    entries: List<EntryPreview>,
    onThisDay: List<EntryPreview>,
    order: FilesOrder = FilesOrder.NewestFirst,
): BrowseList {
    val rows = mutableListOf<BrowseRow>()
    val yearStarts = mutableListOf<Pair<Int, Int>>()
    val monthStarts = mutableListOf<Pair<YearMonth, Int>>()
    if (onThisDay.isNotEmpty()) rows += BrowseRow.OnThisDay(onThisDay)
    val ordered = if (order == FilesOrder.OldestFirst) entries.reversed() else entries
    val byMonth = ordered.groupBy { YearMonth.parse(it.date.substring(0, 7)) } // keeps the list's order
    for ((month, inMonth) in byMonth) {
        if (yearStarts.lastOrNull()?.first != month.year) yearStarts += month.year to rows.size
        monthStarts += month to rows.size
        rows += BrowseRow.MonthHeader(month, inMonth.size)
        inMonth.forEach { rows += BrowseRow.Entry(it) }
    }
    return BrowseList(rows, yearStarts, monthStarts)
}

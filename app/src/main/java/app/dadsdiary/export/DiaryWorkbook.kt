package app.dadsdiary.export

import app.dadsdiary.data.BackupFile
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Lays the app's data out like Dad's original spreadsheet: Diary, Exercise and Ste P Sayings sheets. */
object DiaryWorkbook {
    fun sheets(data: BackupFile): List<Sheet> {
        fun day(date: LocalDate) = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK)

        val diary = Sheet(
            name = "Diary",
            rows = listOf(listOf(Cell.Text("Date"), Cell.Text("Day"), Cell.Text("My Diary Entry"))) +
                data.diary.sortedBy { it.date }.map {
                    val d = LocalDate.parse(it.date)
                    listOf(Cell.Date(d), Cell.Text(day(d)), Cell.Text(it.text))
                },
            widths = listOf(12.0, 11.0, 100.0),
            wrapColumns = setOf(2),
        )
        val swims = data.swims.sortedBy { it.date }
        val exercise = Sheet(
            name = "Exercise",
            rows = listOf(listOf(Cell.Text("Date"), Cell.Text("Day"), Cell.Text("Distance mtrs"), Cell.Text("Lengths"), Cell.Text("Pool mtrs"))) +
                swims.map {
                    val d = LocalDate.parse(it.date)
                    listOf(
                        Cell.Date(d), Cell.Text(day(d)), Cell.Number(it.metres.toLong()),
                        it.lengths?.let { l -> Cell.Number(l.toLong()) } ?: Cell.Blank,
                        it.poolMetres?.let { p -> Cell.Number(p.toLong()) } ?: Cell.Blank,
                    )
                } +
                // Yearly totals, worked out here so they're always right.
                listOf(emptyList<Cell>()) +
                swims.groupBy { it.date.take(4) }.toSortedMap().map { (year, list) ->
                    listOf(Cell.Blank, Cell.Text("$year total"), Cell.Number(list.sumOf { it.metres.toLong() }))
                } +
                listOf(listOf(Cell.Blank, Cell.Text("TOTAL"), Cell.Number(swims.sumOf { it.metres.toLong() }))),
            widths = listOf(12.0, 11.0, 14.0, 9.0, 10.0),
        )
        val sayings = Sheet(
            name = "Ste P Sayings",
            rows = listOf(listOf(Cell.Text("Ste P sayings"))) + data.sayings.map { listOf(Cell.Text(it.text)) },
            widths = listOf(100.0),
            wrapColumns = setOf(0),
        )
        return listOf(diary, exercise, sayings)
    }
}

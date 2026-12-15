package app.dadsdiary.swim

import app.dadsdiary.data.Swim
import java.time.LocalDate

/** The swimming done on one day. The app keeps one swim per day. */
data class DaySwim(
    val date: LocalDate,
    val metres: Int,
    /** Set when entered as lengths. */
    val lengths: Int? = null,
    val poolMetres: Int? = null,
)

/** Groups database rows into one [DaySwim] per date, keeping the rows' order of dates. */
fun List<Swim>.toDaySwims(): List<DaySwim> =
    groupBy { it.date }.map { (date, rows) ->
        val single = rows.singleOrNull()
        DaySwim(
            date = LocalDate.parse(date),
            metres = rows.sumOf { it.metres },
            lengths = single?.lengths,
            poolMetres = single?.poolMetres,
        )
    }

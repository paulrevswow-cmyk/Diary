package app.dadsdiary.data

import androidx.room.withTransaction
import app.dadsdiary.swim.DaySwim
import java.time.LocalDate

class SwimStore(private val db: AppDatabase) {
    private val dao = db.swimDao()

    /** Sets the swim for [date], replacing any already there. Null removes it. */
    suspend fun setDaySwim(date: LocalDate, swim: DaySwim?) {
        db.withTransaction {
            dao.deleteByDate(date.toString())
            if (swim != null) {
                dao.insert(Swim(date = date.toString(), metres = swim.metres, lengths = swim.lengths, poolMetres = swim.poolMetres))
            }
        }
    }
}

package app.dadsdiary.data

import androidx.room.withTransaction
import app.dadsdiary.golf.CourseMerge
import app.dadsdiary.golf.FoundCourse

class GolfStore(private val db: AppDatabase) {
    private val dao = db.golfDao()

    /** Saves a map search; returns how many courses were new. */
    suspend fun saveFound(found: List<FoundCourse>): Int = db.withTransaction {
        val r = CourseMerge.merge(dao.allCourses(), found)
        if (r.inserts.isNotEmpty()) dao.insertCourses(r.inserts)
        if (r.updates.isNotEmpty()) dao.updateCourses(r.updates)
        r.inserts.size
    }

    suspend fun addCourse(name: String): Long = dao.insertCourse(GolfCourse(name = name.trim()))

    /** Applies [change] to the latest saved copy, so two quick edits can't undo each other. */
    suspend fun updateCourse(id: Long, change: (GolfCourse) -> GolfCourse) {
        db.withTransaction { dao.course(id)?.let { dao.updateCourse(change(it)) } }
    }

    suspend fun deleteCourse(id: Long) {
        db.withTransaction {
            dao.deleteRoundsFor(id)
            dao.deleteCourse(id)
        }
    }

    /** Adds the round when its id is 0, otherwise replaces it. */
    suspend fun saveRound(round: GolfRound) {
        if (round.id == 0L) dao.insertRound(round) else dao.updateRound(round)
    }

    suspend fun insertRound(round: GolfRound): Long = dao.insertRound(round)

    suspend fun deleteRound(id: Long) = dao.deleteRound(id)
}

package app.dadsdiary.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DiaryDao {
    @Insert
    suspend fun insertAll(entries: List<DiaryEntry>)

    @Insert
    suspend fun insert(entry: DiaryEntry): Long

    @Query("SELECT * FROM diary_entry WHERE date = :date")
    suspend fun getByDate(date: String): DiaryEntry?

    @Query("UPDATE diary_entry SET text = :text, updated_at = :updatedAt WHERE date = :date")
    suspend fun updateText(date: String, text: String, updatedAt: Long): Int

    @Query("DELETE FROM diary_entry WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("DELETE FROM diary_entry")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM diary_entry")
    fun count(): Flow<Int>

    @Query("SELECT * FROM diary_entry ORDER BY date")
    suspend fun all(): List<DiaryEntry>

    /** Just the dates with a report, oldest first (for the medals). */
    @Query("SELECT date FROM diary_entry ORDER BY date")
    fun observeDates(): Flow<List<String>>

    /** Every entry, newest first, with just the start of its text for the list. */
    @Query("SELECT date, substr(text, 1, 200) AS preview FROM diary_entry ORDER BY date DESC")
    fun previews(): Flow<List<EntryPreview>>

    /** Entries written on [monthDay] ("MM-DD") in years before [before]. */
    @Query(
        "SELECT date, substr(text, 1, 200) AS preview FROM diary_entry " +
            "WHERE substr(date, 6) = :monthDay AND date < :before ORDER BY date DESC",
    )
    fun onThisDay(monthDay: String, before: String): Flow<List<EntryPreview>>

    /**
     * Full-text search, newest first. [match] is an FTS expression (see SearchQuery);
     * matching words in the snippet are wrapped in [start]/[end] markers.
     */
    @Query(
        "SELECT e.date AS date, snippet(diary_fts, :start, :end, '…', -1, 30) AS snippet " +
            "FROM diary_fts JOIN diary_entry e ON e.id = diary_fts.rowid " +
            "WHERE diary_fts MATCH :match ORDER BY e.date DESC",
    )
    fun search(match: String, start: String, end: String): Flow<List<SearchHit>>
}

data class EntryPreview(val date: String, val preview: String)

data class SearchHit(val date: String, val snippet: String)

@Dao
interface SwimDao {
    @Insert
    suspend fun insertAll(swims: List<Swim>)

    @Query("DELETE FROM swim")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM swim")
    fun count(): Flow<Int>

    @Query("SELECT COALESCE(SUM(metres), 0) FROM swim")
    fun totalMetres(): Flow<Long>

    @Query("SELECT * FROM swim ORDER BY date, id")
    suspend fun all(): List<Swim>

    @Query("SELECT * FROM swim ORDER BY date DESC, id")
    fun observeAll(): Flow<List<Swim>>

    @Query("SELECT * FROM swim WHERE date = :date ORDER BY id")
    fun observeOn(date: String): Flow<List<Swim>>

    @Insert
    suspend fun insert(swim: Swim): Long

    @Query("DELETE FROM swim WHERE date = :date")
    suspend fun deleteByDate(date: String)
}

@Dao
interface SayingDao {
    @Insert
    suspend fun insertAll(sayings: List<Saying>)

    @Query("DELETE FROM saying")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM saying")
    fun count(): Flow<Int>

    @Query("SELECT * FROM saying ORDER BY position, id")
    suspend fun all(): List<Saying>

    /** Sayings added on or after [since] (milliseconds); 0 means "added before the app knew". */
    @Query("SELECT COUNT(*) FROM saying WHERE created_at >= :since")
    fun countAddedSince(since: Long): Flow<Int>

    @Query("SELECT * FROM saying ORDER BY position, id")
    fun observeAll(): Flow<List<Saying>>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM saying")
    suspend fun nextPosition(): Int

    @Insert
    suspend fun insert(saying: Saying): Long

    @Query("UPDATE saying SET text = :text WHERE id = :id")
    suspend fun updateText(id: Long, text: String)

    @Query("DELETE FROM saying WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface GolfDao {
    @Query("SELECT * FROM golf_course")
    fun observeCourses(): Flow<List<GolfCourse>>

    @Query("SELECT * FROM golf_round ORDER BY date DESC, id DESC")
    fun observeRounds(): Flow<List<GolfRound>>

    @Query("SELECT COUNT(*) FROM golf_round")
    fun roundCount(): Flow<Int>

    @Query("SELECT * FROM golf_course ORDER BY name COLLATE NOCASE, id")
    suspend fun allCourses(): List<GolfCourse>

    @Query("SELECT * FROM golf_round ORDER BY date, id")
    suspend fun allRounds(): List<GolfRound>

    @Query("SELECT * FROM golf_course WHERE id = :id")
    suspend fun course(id: Long): GolfCourse?

    @Insert
    suspend fun insertCourse(course: GolfCourse): Long

    @Insert
    suspend fun insertCourses(courses: List<GolfCourse>): List<Long>

    @Update
    suspend fun updateCourse(course: GolfCourse)

    @Update
    suspend fun updateCourses(courses: List<GolfCourse>)

    @Query("DELETE FROM golf_course WHERE id = :id")
    suspend fun deleteCourse(id: Long)

    @Insert
    suspend fun insertRound(round: GolfRound): Long

    @Insert
    suspend fun insertRounds(rounds: List<GolfRound>)

    @Update
    suspend fun updateRound(round: GolfRound)

    @Query("DELETE FROM golf_round WHERE id = :id")
    suspend fun deleteRound(id: Long)

    @Query("DELETE FROM golf_round WHERE course_id = :courseId")
    suspend fun deleteRoundsFor(courseId: Long)

    @Query("DELETE FROM golf_course")
    suspend fun deleteAllCourses()

    @Query("DELETE FROM golf_round")
    suspend fun deleteAllRounds()
}

@Dao
interface PubVisitDao {
    @Query("SELECT * FROM pub_visit ORDER BY date, id")
    fun observeAll(): Flow<List<PubVisit>>

    @Query("SELECT * FROM pub_visit ORDER BY date, id")
    suspend fun all(): List<PubVisit>

    /** A second stamp for the same pub is ignored: the first visit's date stays. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(visit: PubVisit): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(visits: List<PubVisit>)

    @Query("DELETE FROM pub_visit WHERE pub_key = :key")
    suspend fun delete(key: String)

    @Query("UPDATE pub_visit SET rating = :rating, note = :note WHERE pub_key = :key")
    suspend fun setVerdict(key: String, rating: Int?, note: String?)

    @Query("DELETE FROM pub_visit")
    suspend fun deleteAll()
}

@Dao
interface PhotoDao {
    @Query("SELECT * FROM photo WHERE date = :date ORDER BY added_at, id")
    fun observeOn(date: String): Flow<List<Photo>>

    @Query("SELECT * FROM photo ORDER BY date, added_at, id")
    suspend fun all(): List<Photo>

    @Query("SELECT DISTINCT date FROM photo")
    fun observeDates(): Flow<List<String>>

    @Insert
    suspend fun insert(photo: Photo): Long

    @Query("DELETE FROM photo WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface WeatherDao {
    @Query("SELECT * FROM weather WHERE date = :date")
    fun observeOn(date: String): Flow<DayWeather?>

    @Query("SELECT * FROM weather WHERE date = :date")
    suspend fun get(date: String): DayWeather?

    @Query("SELECT * FROM weather ORDER BY date")
    fun observeAll(): Flow<List<DayWeather>>

    @Query("SELECT * FROM weather ORDER BY date")
    suspend fun all(): List<DayWeather>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(days: List<DayWeather>)

    /** Days with a report but no weather yet, oldest first. */
    @Query("SELECT date FROM diary_entry WHERE date NOT IN (SELECT date FROM weather) ORDER BY date")
    suspend fun reportDatesWithout(): List<String>

    @Query("DELETE FROM weather")
    suspend fun deleteAll()
}

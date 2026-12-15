package app.dadsdiary.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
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
}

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
}

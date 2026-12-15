package app.dadsdiary.data

import androidx.room.withTransaction
import java.time.LocalDate

/** Reads and writes the single diary entry for a day. */
interface DiaryStore {
    /** The day's text, or "" if nothing is written. */
    suspend fun load(date: LocalDate): String

    /** Saves the day's text. Blank text removes the entry, so empty days don't clutter search. */
    suspend fun save(date: LocalDate, text: String)
}

class RoomDiaryStore(
    private val db: AppDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
) : DiaryStore {
    private val dao = db.diaryDao()

    override suspend fun load(date: LocalDate): String = dao.getByDate(date.toString())?.text ?: ""

    override suspend fun save(date: LocalDate, text: String) {
        val key = date.toString()
        val now = clock()
        db.withTransaction {
            if (text.isBlank()) {
                dao.deleteByDate(key)
            } else if (dao.updateText(key, text, now) == 0) {
                dao.insert(DiaryEntry(date = key, text = text, createdAt = now, updatedAt = now))
            }
        }
    }
}

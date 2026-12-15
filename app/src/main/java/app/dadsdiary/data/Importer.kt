package app.dadsdiary.data

import androidx.room.withTransaction

data class ImportSummary(val diaryEntries: Int, val swims: Int, val sayings: Int)

/** Replaces everything in the database with the contents of [file], all-or-nothing. */
suspend fun AppDatabase.replaceAllWith(file: BackupFile, now: Long = System.currentTimeMillis()): ImportSummary {
    withTransaction {
        diaryDao().deleteAll()
        swimDao().deleteAll()
        sayingDao().deleteAll()
        diaryDao().insertAll(file.diary.map { DiaryEntry(date = it.date, text = it.text, createdAt = now, updatedAt = now) })
        swimDao().insertAll(file.swims.map { Swim(date = it.date, metres = it.metres, lengths = it.lengths, poolMetres = it.poolMetres, note = it.note) })
        sayingDao().insertAll(file.sayings.mapIndexed { i, s -> Saying(text = s.text, position = i, createdAt = now) })
    }
    return ImportSummary(file.diary.size, file.swims.size, file.sayings.size)
}

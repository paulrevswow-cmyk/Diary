package app.dadsdiary.data

import java.time.Instant
import java.time.temporal.ChronoUnit

/** Everything in the app as a [BackupFile]: what "Save a backup file" writes and the Excel export reads. */
suspend fun AppDatabase.exportBackup(now: Instant = Instant.now()): BackupFile = BackupFile(
    format = BackupFile.FORMAT,
    version = BackupFile.VERSION,
    exportedAt = now.truncatedTo(ChronoUnit.SECONDS).toString(),
    diary = diaryDao().all().map { BackupFile.DiaryItem(it.date, it.text) },
    swims = swimDao().all().map { BackupFile.SwimItem(it.date, it.metres, it.lengths, it.poolMetres, it.note) },
    sayings = sayingDao().all().map { BackupFile.SayingItem(it.text) },
)

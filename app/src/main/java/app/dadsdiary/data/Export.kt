package app.dadsdiary.data

import app.dadsdiary.golf.Holes
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Everything in the app as a [BackupFile]: what "Save a backup file" writes and the Excel export reads. */
suspend fun AppDatabase.exportBackup(now: Instant = Instant.now(), handicap: Double? = null): BackupFile = BackupFile(
    format = BackupFile.FORMAT,
    version = BackupFile.VERSION,
    exportedAt = now.truncatedTo(ChronoUnit.SECONDS).toString(),
    diary = diaryDao().all().map { BackupFile.DiaryItem(it.date, it.text) },
    swims = swimDao().all().map { BackupFile.SwimItem(it.date, it.metres, it.lengths, it.poolMetres, it.note) },
    sayings = sayingDao().all().map { s ->
        BackupFile.SayingItem(s.text, added = s.createdAt.takeIf { it > 0 }?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toString() })
    },
    golf = golfSection(handicap),
    pubs = pubVisitDao().all().map { BackupFile.PubVisitItem(it.pubKey, it.name, it.date, it.rating, it.note) },
    weather = weatherDao().all().map { BackupFile.WeatherItem(it.date, it.code, it.highC, it.lowC, it.rainMm) },
)

private suspend fun AppDatabase.golfSection(handicap: Double?): BackupFile.GolfSection {
    val courses = golfDao().allCourses()
    // Refs follow the list order, not database ids, so a restored backup exports identically.
    val ref = courses.mapIndexed { i, c -> c.id to "c${i + 1}" }.toMap()
    return BackupFile.GolfSection(
        handicap = handicap,
        courses = courses.map {
            BackupFile.CourseItem(
                ref = ref.getValue(it.id), name = it.name, osmId = it.osmId, lat = it.lat, lon = it.lon,
                town = it.town, website = it.website, phone = it.phone, holes = it.holes, par = it.par,
                courseRating = it.courseRating, slope = it.slope, yards = it.yards, privateClub = it.privateClub,
                myRating = it.myRating, playedBefore = it.playedBefore, notes = it.notes, hidden = it.hidden,
                holePars = it.holePars?.let(Holes::decode),
            )
        },
        rounds = golfDao().allRounds().mapNotNull { r ->
            ref[r.courseId]?.let { BackupFile.RoundItem(it, r.date, r.score, r.handicap, r.notes, r.holeScores?.let(Holes::decode)) }
        },
    )
}

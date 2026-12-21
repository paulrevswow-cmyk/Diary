package app.dadsdiary.data

import androidx.room.withTransaction
import app.dadsdiary.golf.Holes
import java.time.LocalDate
import java.time.ZoneId

data class ImportSummary(val diaryEntries: Int, val swims: Int, val sayings: Int, val golfRounds: Int = 0)

/** Replaces everything in the database with the contents of [file], all-or-nothing. */
suspend fun AppDatabase.replaceAllWith(file: BackupFile, now: Long = System.currentTimeMillis()): ImportSummary {
    withTransaction {
        diaryDao().deleteAll()
        swimDao().deleteAll()
        sayingDao().deleteAll()
        golfDao().deleteAllRounds()
        golfDao().deleteAllCourses()
        weatherDao().deleteAll()
        weatherDao().upsertAll(
            file.weather.orEmpty().map { DayWeather(date = it.date, code = it.code, highC = it.highC, lowC = it.lowC, rainMm = it.rainMm, fetchedAt = now) },
        )
        pubVisitDao().deleteAll()
        pubVisitDao().insertAll(file.pubs.orEmpty().map { PubVisit(pubKey = it.key, name = it.name, date = it.date, rating = it.rating, note = it.note) })
        diaryDao().insertAll(file.diary.map { DiaryEntry(date = it.date, text = it.text, createdAt = now, updatedAt = now) })
        swimDao().insertAll(file.swims.map { Swim(date = it.date, metres = it.metres, lengths = it.lengths, poolMetres = it.poolMetres, note = it.note) })
        // A saying keeps the day it was added; 0 marks one from before (the spreadsheet's), so it
        // doesn't count as new towards the medals.
        sayingDao().insertAll(
            file.sayings.mapIndexed { i, s ->
                Saying(text = s.text, position = i, createdAt = s.added?.let { LocalDate.parse(it).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() } ?: 0L)
            },
        )
        file.golf?.let { g ->
            val ids = golfDao().insertCourses(
                g.courses.map {
                    GolfCourse(
                        osmId = it.osmId, name = it.name, lat = it.lat, lon = it.lon, town = it.town,
                        website = it.website, phone = it.phone, holes = it.holes, par = it.par,
                        courseRating = it.courseRating, slope = it.slope, yards = it.yards, privateClub = it.privateClub,
                        myRating = it.myRating, playedBefore = it.playedBefore, notes = it.notes, hidden = it.hidden,
                        holePars = it.holePars?.let(Holes::encode),
                    )
                },
            )
            val idFor = g.courses.map { it.ref }.zip(ids).toMap()
            golfDao().insertRounds(
                g.rounds.map {
                    GolfRound(
                        courseId = idFor.getValue(it.course), date = it.date, score = it.score, handicap = it.handicap,
                        notes = it.notes, holeScores = it.holeScores?.let(Holes::encode),
                    )
                },
            )
        }
    }
    return ImportSummary(file.diary.size, file.swims.size, file.sayings.size, file.golf?.rounds?.size ?: 0)
}

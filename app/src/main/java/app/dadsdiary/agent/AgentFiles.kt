package app.dadsdiary.agent

import android.content.Context
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.DayWeather
import app.dadsdiary.data.DiaryEntry
import app.dadsdiary.data.GolfCourse
import app.dadsdiary.data.GolfRound
import app.dadsdiary.data.Photo
import app.dadsdiary.data.PubVisit
import app.dadsdiary.medals.MedalFacts
import app.dadsdiary.medals.Medals
import app.dadsdiary.sos.HoltsPubs
import app.dadsdiary.swim.DaySwim
import app.dadsdiary.swim.SwimPrefs
import app.dadsdiary.swim.toDaySwims
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/**
 * Everything in the files at one moment: what the ID card, the year's debrief and Q's quiz are
 * made from. Loaded fresh each time one of them is opened.
 */
data class AgentFiles(
    val entries: List<DiaryEntry> = emptyList(),
    val swims: List<DaySwim> = emptyList(),
    val rounds: List<GolfRound> = emptyList(),
    val courses: List<GolfCourse> = emptyList(),
    val pubVisits: List<PubVisit> = emptyList(),
    val photos: List<Photo> = emptyList(),
    /** Medal id to the day it was earned (null if the day isn't known). */
    val medals: Map<String, LocalDate?> = emptyMap(),
    val weather: List<DayWeather> = emptyList(),
) {
    /** The days with a report, oldest first. */
    val reportDates: List<LocalDate> by lazy {
        entries.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }.sorted()
    }

    companion object {
        suspend fun load(context: Context): AgentFiles = withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val db = AppDatabase.get(app)
            val entries = db.diaryDao().all()
            val swims = db.swimDao().all().toDaySwims()
            val rounds = db.golfDao().allRounds()
            val courses = db.golfDao().allCourses()
            val visits = db.pubVisitDao().all()
            val photos = db.photoDao().all().filter { java.io.File(app.filesDir, "photos/" + it.file).exists() }
            val since = Medals.START.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val files = AgentFiles(entries, swims, rounds, courses, visits, photos, weather = db.weatherDao().all())
            files.copy(
                medals = Medals.earned(
                    MedalFacts(
                        swims = swims,
                        reportDates = files.reportDates,
                        rounds = rounds,
                        courses = courses,
                        pubVisits = visits,
                        pubsInList = HoltsPubs.load(app).pubs.size,
                        sayings = db.sayingDao().all().count { it.createdAt >= since },
                        weeklyGoal = SwimPrefs(app).goals.week,
                        since = Medals.START,
                    ),
                ),
            )
        }
    }
}

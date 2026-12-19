package app.dadsdiary.medals

import android.content.Context
import android.content.SharedPreferences
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.PubVisit
import app.dadsdiary.sos.HoltsPubs
import app.dadsdiary.swim.SwimPrefs
import app.dadsdiary.swim.toDaySwims
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import java.time.LocalDate
import java.time.ZoneId

/** The medals earned, worked out afresh whenever anything they depend on changes. */
fun earnedMedals(context: Context): Flow<Map<String, LocalDate?>> {
    val app = context.applicationContext
    val db = AppDatabase.get(app)
    val swimPrefs = SwimPrefs(app)
    // The weekly swim goal lives in preferences: watch it so a new goal counts straight away.
    val weeklyGoal = callbackFlow {
        val prefs = app.getSharedPreferences("swim", Context.MODE_PRIVATE)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(swimPrefs.goals.week) }
        trySend(swimPrefs.goals.week)
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()
    val golf = combine(db.golfDao().observeRounds(), db.golfDao().observeCourses()) { r, c -> r to c }
    val rest = combine(db.diaryDao().observeDates(), db.sayingDao().countAddedSince(Medals.START.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()), db.pubVisitDao().observeAll(), weeklyGoal, ::Rest)
    return combine(db.swimDao().observeAll(), golf, rest) { swims, (rounds, courses), r ->
        Medals.earned(
            MedalFacts(
                swims = swims.toDaySwims(),
                reportDates = r.reportDates.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() },
                rounds = rounds,
                courses = courses,
                pubVisits = r.pubVisits,
                pubsInList = HoltsPubs.load(app).pubs.size,
                sayings = r.sayings,
                weeklyGoal = r.weeklyGoal,
                since = Medals.START,
            ),
        )
    }.conflate().flowOn(Dispatchers.Default).distinctUntilChanged()
}

private class Rest(val reportDates: List<String>, val sayings: Int, val pubVisits: List<PubVisit>, val weeklyGoal: Int?)

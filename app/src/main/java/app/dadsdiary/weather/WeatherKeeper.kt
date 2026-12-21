package app.dadsdiary.weather

import android.content.Context
import androidx.core.content.edit
import app.dadsdiary.AppScope
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.DayWeather
import app.dadsdiary.golf.GolfPrefs
import app.dadsdiary.golf.LocateResult
import app.dadsdiary.golf.LocationFinder
import app.dadsdiary.golf.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/** How filling in the weather for older reports is going. */
sealed interface Backfill {
    data object Idle : Backfill
    data class Working(val done: Int, val total: Int) : Backfill
    data class Done(val added: Int) : Backfill
    data class Failed(val message: String) : Backfill
}

/**
 * Fetches and files the day's weather for reports. Uses where the phone is (only if location is
 * already allowed for Golf or SOS; it never asks by itself), or failing that where it last was.
 */
class WeatherKeeper private constructor(context: Context) {
    // Only what's needed is kept, not the context itself: this lives as long as the app.
    private val dao = AppDatabase.get(context.applicationContext).weatherDao()
    private val prefs = context.applicationContext.getSharedPreferences("weather", Context.MODE_PRIVATE)
    private val finder = LocationFinder(context.applicationContext)
    private val golfPrefs = GolfPrefs.get(context.applicationContext)
    private val lock = Mutex()
    // Last failed try for each date, so a phone with no signal isn't asking every few seconds.
    private val failedAt = ConcurrentHashMap<LocalDate, Long>()

    private val _enabled = MutableStateFlow(prefs.getBoolean("on", true))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun setEnabled(on: Boolean) {
        prefs.edit { putBoolean("on", on) }
        _enabled.value = on
    }

    private val _backfill = MutableStateFlow<Backfill>(Backfill.Idle)
    val backfill: StateFlow<Backfill> = _backfill.asStateFlow()

    /** Where to get the weather for: the phone now, or where it last was. */
    suspend fun place(): Place? {
        if (finder.hasPermission()) {
            (finder.find(fresh = false) as? LocateResult.Found)?.let { found ->
                prefs.edit { putString("place", "${found.place.lat},${found.place.lon}") }
                return found.place
            }
        }
        prefs.getString("place", null)?.split(',')?.let { p ->
            val lat = p.getOrNull(0)?.toDoubleOrNull()
            val lon = p.getOrNull(1)?.toDoubleOrNull()
            if (lat != null && lon != null) return Place(lat, lon)
        }
        return golfPrefs.lastPlace
    }

    /** Fetches [date]'s weather if it's missing or still a forecast. Quietly does nothing offline. */
    fun refresh(date: LocalDate, now: Long = System.currentTimeMillis()) {
        if (!_enabled.value) return
        val today = LocalDate.now()
        if (date.isAfter(today) || date.isBefore(today.minusDays(Weather.RECENT_DAYS))) return
        failedAt[date]?.let { if (now - it < 15 * 60_000L) return }
        AppScope.launch {
            lock.withLock {
                if (!Weather.stale(dao.get(date.toString()), date, now)) return@withLock
                val place = place() ?: return@withLock
                try {
                    val archive = date.isBefore(today.minusDays(Weather.ARCHIVE_LAG_DAYS))
                    val days = withContext(Dispatchers.IO) { OpenMeteo.fetch(place, date, date, archive) }
                    dao.upsertAll(days.filter { it.date == date.toString() })
                    failedAt.remove(date)
                } catch (e: IOException) {
                    // After "too many requests today", wait a few hours rather than 15 minutes.
                    failedAt[date] = if (e is WeatherLimitException) now + 3 * 3_600_000L else now
                }
            }
        }
    }

    /** Fills in the weather for every report that has none, a year at a time. */
    fun startBackfill() {
        if (_backfill.value is Backfill.Working) return
        _backfill.value = Backfill.Working(0, 0)
        AppScope.launch {
            val today = LocalDate.now()
            val missing = dao.reportDatesWithout().mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.filter { !it.isAfter(today) }
            if (missing.isEmpty()) {
                _backfill.value = Backfill.Done(0)
                return@launch
            }
            val place = place()
            if (place == null) {
                _backfill.value = Backfill.Failed(
                    "Q needs to know roughly where you are. Open the SOS tab and allow location, then try again.",
                )
                return@launch
            }
            val requests = WeatherPlan.requests(missing, today)
            val wanted = missing.map { it.toString() }.toSet()
            var added = 0
            for ((i, r) in requests.withIndex()) {
                _backfill.value = Backfill.Working(i, requests.size)
                try {
                    val days = withContext(Dispatchers.IO) { OpenMeteo.fetch(place, r.start, r.end, r.archive) }
                    val keep = days.filter { it.date in wanted }
                    lock.withLock { dao.upsertAll(keep) }
                    added += keep.size
                } catch (e: IOException) {
                    val done = if (added > 0) " ($added reports already done.)" else ""
                    _backfill.value = Backfill.Failed(
                        if (e is WeatherLimitException) {
                            "The weather service has had too many requests today. Try again tomorrow.$done"
                        } else {
                            "The weather service couldn't be reached. Check the internet and try again.$done"
                        },
                    )
                    return@launch
                }
                delay(300) // be polite to a free service
            }
            _backfill.value = Backfill.Done(added)
        }
    }

    fun clearBackfillMessage() {
        if (_backfill.value !is Backfill.Working) _backfill.value = Backfill.Idle
    }

    companion object {
        @Volatile private var instance: WeatherKeeper? = null

        fun get(context: Context): WeatherKeeper =
            instance ?: synchronized(this) { instance ?: WeatherKeeper(context.applicationContext).also { instance = it } }
    }
}

/** One request to the weather service: a run of days, from the archive or the forecast service. */
data class WeatherRequest(val start: LocalDate, val end: LocalDate, val archive: Boolean)

object WeatherPlan {
    /**
     * Groups [dates] into as few requests as sensible: the last week from the forecast service
     * (the archive lags a few days), everything older from the archive, one request per year.
     */
    fun requests(dates: List<LocalDate>, today: LocalDate): List<WeatherRequest> {
        val cut = today.minusDays(Weather.ARCHIVE_LAG_DAYS)
        val (old, recent) = dates.distinct().sorted().partition { it.isBefore(cut) }
        val out = old.groupBy { it.year }.toSortedMap().map { (_, days) -> WeatherRequest(days.first(), days.last(), archive = true) }.toMutableList()
        if (recent.isNotEmpty()) out += WeatherRequest(recent.first(), recent.last(), archive = false)
        return out
    }
}

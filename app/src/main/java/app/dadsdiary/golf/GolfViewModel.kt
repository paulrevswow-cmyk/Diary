package app.dadsdiary.golf

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.dadsdiary.AppScope
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.GolfCourse
import app.dadsdiary.data.GolfRound
import app.dadsdiary.data.GolfStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

/** Where distances are measured from, and whether it's fresh. */
data class Here(val place: Place, val at: Long, val live: Boolean)

sealed interface Status {
    data object Idle : Status
    data object Locating : Status
    data object Scanning : Status
    data object NeedPermission : Status
    data object LocationOff : Status
    data class Problem(val message: String) : Status
    data class Scanned(val total: Int, val new: Int) : Status
}

class GolfViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val store = GolfStore(db)
    private val finder = LocationFinder(app)
    val prefs = GolfPrefs.get(app)

    val handicap: StateFlow<Double?> = prefs.handicap

    private val _here = MutableStateFlow(prefs.lastPlace?.let { Here(it, prefs.lastPlaceAt, live = false) })
    val here: StateFlow<Here?> = _here.asStateFlow()

    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status.asStateFlow()

    /** Null until loaded. */
    val courses: StateFlow<List<CourseSummary>?> = combine(
        db.golfDao().observeCourses(), db.golfDao().observeRounds(), _here,
    ) { c, r, h -> GolfStats.summarise(c, r, h?.place) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun today(): LocalDate = LocalDate.now()

    fun hasPermission() = finder.hasPermission()

    /** Called when the Golf tab opens and after the permission question is answered. */
    fun locate(scanAnyway: Boolean = false) {
        if (_status.value == Status.Locating || _status.value == Status.Scanning) return
        viewModelScope.launch {
            _status.value = Status.Locating
            when (val r = finder.find()) {
                is LocateResult.Found -> {
                    // "Live" if the fix is from the last 15 minutes; an older one gets its date shown.
                    val live = System.currentTimeMillis() - r.at < 15 * 60_000L
                    _here.value = Here(r.place, r.at, live)
                    prefs.lastPlace = r.place
                    prefs.lastPlaceAt = r.at
                    if (scanAnyway || needsScan(r.place, System.currentTimeMillis())) scan(r.place) else _status.value = Status.Idle
                }
                LocateResult.NoPermission -> _status.value = Status.NeedPermission
                LocateResult.Off -> _status.value = Status.LocationOff
                LocateResult.NotFound -> _status.value =
                    Status.Problem("Couldn't work out where you are. Step outside or check Location is on, then tap Scan again.")
            }
        }
    }

    /** Search again when there's never been a search, it's a month old, or the phone has moved 10+ miles. */
    private fun needsScan(place: Place, now: Long): Boolean {
        val last = prefs.lastScanPlace ?: return true
        return now - prefs.lastScanAt > RESCAN_MS || Geo.miles(last, place) > RESCAN_MILES
    }

    private suspend fun scan(place: Place) {
        _status.value = Status.Scanning
        _status.value = try {
            val found = withContext(Dispatchers.IO) { Overpass.fetch(place) }
            val new = store.saveFound(found)
            prefs.lastScanPlace = place
            prefs.lastScanAt = System.currentTimeMillis()
            Status.Scanned(found.size, new)
        } catch (e: FinderBusyException) {
            Status.Problem("The course finder is busy right now (it's a free service). Please try again in a few minutes.")
        } catch (e: IOException) {
            Status.Problem("Couldn't reach the course finder. Check Wi-Fi or mobile data is on, then tap Try again.")
        }
    }

    fun dismissStatus() {
        if (_status.value is Status.Scanned || _status.value is Status.Problem) _status.value = Status.Idle
    }

    fun permissionDenied() {
        _status.value = Status.NeedPermission
    }

    fun setHandicap(index: Double?) = prefs.setHandicap(index)

    private fun edit(id: Long, change: (GolfCourse) -> GolfCourse) {
        AppScope.launch { store.updateCourse(id, change) }
    }

    fun setMyRating(id: Long, rating: Int?) = edit(id) { it.copy(myRating = rating) }
    fun setPlayedBefore(id: Long, played: Boolean) = edit(id) { it.copy(playedBefore = played) }
    fun setHidden(id: Long, hidden: Boolean) = edit(id) { it.copy(hidden = hidden) }
    fun saveDetails(id: Long, d: CourseDetails) = edit(id) {
        it.copy(
            name = d.name, holes = d.holes, par = d.par, courseRating = d.courseRating,
            slope = d.slope, yards = d.yards, notes = d.notes,
        )
    }

    fun addCourse(name: String, onAdded: (Long) -> Unit) {
        viewModelScope.launch { onAdded(store.addCourse(name)) }
    }

    fun deleteCourse(id: Long) {
        AppScope.launch { store.deleteCourse(id) }
    }

    fun saveRound(round: GolfRound) {
        AppScope.launch { store.saveRound(round) }
    }

    fun deleteRound(id: Long) {
        AppScope.launch { store.deleteRound(id) }
    }

    private companion object {
        const val RESCAN_MS = 30L * 24 * 60 * 60 * 1000
        const val RESCAN_MILES = 10.0
    }
}

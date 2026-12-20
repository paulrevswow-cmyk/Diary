package app.dadsdiary.sos

import app.dadsdiary.AppScope
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.PubVisit
import java.time.LocalDate

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.dadsdiary.golf.GolfPrefs
import app.dadsdiary.golf.Here
import app.dadsdiary.golf.LocateResult
import app.dadsdiary.golf.LocationFinder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SosStatus { Idle, Locating, NeedPermission, LocationOff, NotFound }

class SosViewModel(app: Application) : AndroidViewModel(app) {
    private val finder = LocationFinder(app)
    // Shares the last known place with Golf, so distances show straight away.
    private val prefs = GolfPrefs.get(app)

    private val _here = MutableStateFlow(prefs.lastPlace?.let { Here(it, prefs.lastPlaceAt, live = false) })
    val here: StateFlow<Here?> = _here.asStateFlow()

    private val _status = MutableStateFlow(SosStatus.Idle)
    val status: StateFlow<SosStatus> = _status.asStateFlow()

    private val pubs = flow { emit(HoltsPubs.load(getApplication()).pubs) }.flowOn(Dispatchers.IO)

    /** The nearest pubs, nearest first; null until there's somewhere to measure from. */
    val nearest: StateFlow<List<NearbyPub>?> = combine(pubs, _here) { p, h -> h?.let { HoltsPubs.nearest(p, it.place) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val visitDao = AppDatabase.get(app).pubVisitDao()

    /** Every Holts pub; null until the list has loaded. */
    val allPubs: StateFlow<List<Pub>?> = pubs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Stamps in the pub passport, oldest first. */
    val visits: StateFlow<List<PubVisit>> = visitDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The pub stamped most recently on this visit to the page, so its stamp can thump down. */
    private val _justStamped = MutableStateFlow<String?>(null)
    val justStamped: StateFlow<String?> = _justStamped.asStateFlow()

    fun stamp(pub: Pub, date: LocalDate = LocalDate.now()) {
        _justStamped.value = pub.key
        app.dadsdiary.sound.SoundEffects.play(getApplication(), app.dadsdiary.sound.Sfx.Stamp)
        AppScope.launch {
            visitDao.insert(PubVisit(pubKey = pub.key, name = pub.name, date = date.toString()))
        }
    }

    fun unstamp(pub: Pub) {
        if (_justStamped.value == pub.key) _justStamped.value = null
        AppScope.launch { visitDao.delete(pub.key) }
    }

    /** His verdict on a stamped pub: 1 to 5 pints (null to clear) and a note. */
    fun setVerdict(pub: Pub, rating: Int?, note: String?) {
        AppScope.launch { visitDao.setVerdict(pub.key, rating, note?.trim()?.takeIf { it.isNotEmpty() }) }
    }

    fun hasPermission() = finder.hasPermission()

    /** False when only approximate location is allowed: distances can then be a couple of miles out. */
    private val _precise = MutableStateFlow(finder.hasPrecise())
    val precise: StateFlow<Boolean> = _precise.asStateFlow()

    fun permissionDenied() {
        _status.value = SosStatus.NeedPermission
    }

    /** Always asks the phone for a new position, so "Check where I am again" really does. */
    fun locate() {
        if (_status.value == SosStatus.Locating) return
        _precise.value = finder.hasPrecise()
        viewModelScope.launch {
            _status.value = SosStatus.Locating
            _status.value = when (val r = finder.find(fresh = true)) {
                is LocateResult.Found -> {
                    // "Live" if the fix is from the last 15 minutes; an older one gets its date shown.
                    val live = System.currentTimeMillis() - r.at < 15 * 60_000L
                    _here.value = Here(r.place, r.at, live)
                    prefs.lastPlace = r.place
                    prefs.lastPlaceAt = r.at
                    SosStatus.Idle
                }
                LocateResult.NoPermission -> SosStatus.NeedPermission
                LocateResult.Off -> SosStatus.LocationOff
                LocateResult.NotFound -> SosStatus.NotFound
            }
        }
    }
}

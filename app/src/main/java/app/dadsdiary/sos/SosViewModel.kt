package app.dadsdiary.sos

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

    fun hasPermission() = finder.hasPermission()

    fun permissionDenied() {
        _status.value = SosStatus.NeedPermission
    }

    fun locate() {
        if (_status.value == SosStatus.Locating) return
        viewModelScope.launch {
            _status.value = SosStatus.Locating
            _status.value = when (val r = finder.find()) {
                is LocateResult.Found -> {
                    val now = System.currentTimeMillis()
                    _here.value = Here(r.place, now, live = true)
                    prefs.lastPlace = r.place
                    prefs.lastPlaceAt = now
                    SosStatus.Idle
                }
                LocateResult.NoPermission -> SosStatus.NeedPermission
                LocateResult.Off -> SosStatus.LocationOff
                LocateResult.NotFound -> SosStatus.NotFound
            }
        }
    }
}

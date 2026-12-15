package app.dadsdiary.golf

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Golf settings kept on the phone: Dad's handicap, and where and when courses were last found. */
class GolfPrefs private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("golf", Context.MODE_PRIVATE)

    private val _handicap = MutableStateFlow(prefs.getString("handicap", null)?.toDoubleOrNull())
    /** Handicap index, negative for a plus handicap; null if not entered. */
    val handicap: StateFlow<Double?> = _handicap.asStateFlow()

    fun setHandicap(index: Double?) {
        prefs.edit().apply { if (index == null) remove("handicap") else putString("handicap", index.toString()) }.apply()
        _handicap.value = index
    }

    /** Where the phone last was when Golf was opened, so distances show straight away next time. */
    var lastPlace: Place?
        get() = readPlace("place")
        set(value) = writePlace("place", value)

    var lastPlaceAt: Long
        get() = prefs.getLong("place_at", 0)
        set(value) = prefs.edit().putLong("place_at", value).apply()

    /** Where and when the last course search was made. */
    var lastScanPlace: Place?
        get() = readPlace("scan")
        set(value) = writePlace("scan", value)

    var lastScanAt: Long
        get() = prefs.getLong("scan_at", 0)
        set(value) = prefs.edit().putLong("scan_at", value).apply()

    private fun readPlace(key: String): Place? {
        val lat = prefs.getString("${key}_lat", null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString("${key}_lon", null)?.toDoubleOrNull() ?: return null
        return Place(lat, lon)
    }

    private fun writePlace(key: String, p: Place?) {
        prefs.edit().apply {
            if (p == null) {
                remove("${key}_lat"); remove("${key}_lon")
            } else {
                putString("${key}_lat", p.lat.toString()); putString("${key}_lon", p.lon.toString())
            }
        }.apply()
    }

    companion object {
        @Volatile private var instance: GolfPrefs? = null
        fun get(context: Context): GolfPrefs =
            instance ?: synchronized(this) { instance ?: GolfPrefs(context.applicationContext).also { instance = it } }
    }
}

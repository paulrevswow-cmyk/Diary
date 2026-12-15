package app.dadsdiary.golf

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

sealed interface LocateResult {
    /** [at] is when the phone took the fix (epoch millis). */
    data class Found(val place: Place, val at: Long) : LocateResult
    data object NoPermission : LocateResult
    /** Location is switched off on the phone. */
    data object Off : LocateResult
    data object NotFound : LocateResult
}

/**
 * Finds where the phone is, using Android's own location service (no Google account needed).
 * Precise location is asked for, as SOS needs it to pick the nearest pub; if Dad only allows
 * approximate location, that still works (Android blurs it to within a couple of miles).
 */
class LocationFinder(context: Context) {
    private val app = context.applicationContext
    private val lm = app.getSystemService(LocationManager::class.java)

    fun hasPermission(): Boolean =
        PERMISSIONS.any { app.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    /** False when Dad chose "Approximate" location, which is blurred to within a couple of miles. */
    fun hasPrecise(): Boolean = app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /**
     * Where the phone is. Unless [fresh], a position from the last 15 minutes is reused (quick, and
     * fine for Golf). With [fresh], the phone is asked for a new one; the last known position is
     * only used if that fails.
     */
    @SuppressLint("MissingPermission")
    suspend fun find(fresh: Boolean = false): LocateResult = withContext(Dispatchers.Main) {
        if (!hasPermission()) return@withContext LocateResult.NoPermission
        val providers = try {
            lm.getProviders(true)
        } catch (e: SecurityException) {
            return@withContext LocateResult.NoPermission
        }
        val live = listOf(FUSED, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).filter { it in providers }
        val lastKnown = providers.mapNotNull { p ->
            try { lm.getLastKnownLocation(p) } catch (e: SecurityException) { null }
        }.maxByOrNull { it.time }
        if (!fresh && lastKnown != null && System.currentTimeMillis() - lastKnown.time < FRESH_MS) return@withContext lastKnown.found()
        if (live.isEmpty() && lastKnown == null) return@withContext LocateResult.Off
        for (p in live) {
            withTimeoutOrNull(TIMEOUT_MS) { current(p) }?.let { return@withContext it.found() }
        }
        lastKnown?.found() ?: LocateResult.NotFound
    }

    private fun Location.found() = LocateResult.Found(Place(latitude, longitude), time.takeIf { it > 0 } ?: System.currentTimeMillis())

    @SuppressLint("MissingPermission")
    private suspend fun current(provider: String): Location? = suspendCancellableCoroutine { cont ->
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val cancel = CancellationSignal()
                cont.invokeOnCancellation { cancel.cancel() }
                lm.getCurrentLocation(provider, cancel, app.mainExecutor) { cont.resume(it) }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        if (cont.isActive) cont.resume(location)
                    }
                    @Deprecated("Needed before Android 10") override fun onStatusChanged(p: String?, s: Int, e: Bundle?) = Unit
                    override fun onProviderEnabled(p: String) = Unit
                    override fun onProviderDisabled(p: String) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
                cont.invokeOnCancellation { lm.removeUpdates(listener) }
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }
        } catch (e: Exception) {
            if (cont.isActive) cont.resume(null)
        }
    }

    companion object {
        /** Android 12+ lets Dad choose precise or approximate; both are asked for together, as Android requires. */
        val PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        private const val FUSED = "fused"
        private const val FRESH_MS = 15 * 60_000L
        private const val TIMEOUT_MS = 20_000L
    }
}

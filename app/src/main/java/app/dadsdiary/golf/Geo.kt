package app.dadsdiary.golf

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class Place(val lat: Double, val lon: Double)

object Geo {
    const val SEARCH_MILES = 50.0
    const val METRES_PER_MILE = 1609.344
    private const val EARTH_MILES = 3958.8

    /** Straight-line ("as the crow flies") distance in miles. */
    fun miles(a: Place, b: Place): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_MILES * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    /** "0.4 miles", "8.7 miles", "23 miles". */
    fun milesText(m: Double): String = when {
        m < 10 -> "%.1f miles".format(m)
        else -> "%d miles".format(Math.round(m))
    }
}

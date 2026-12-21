package app.dadsdiary.weather

import app.dadsdiary.data.DayWeather
import app.dadsdiary.golf.Place
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.Locale

/** The weather service has had too many requests (from this phone's connection) today. */
class WeatherLimitException : IOException("The weather service's daily limit was reached")

/**
 * Daily weather from Open-Meteo (open-meteo.com): free, no account or key. Only a rounded
 * position (about 1 km) and the dates are sent. Recent days come from the forecast service,
 * older ones from its historical archive, which goes back to 1940.
 */
object OpenMeteo {
    private const val DAILY = "weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum"

    fun url(place: Place, start: LocalDate, end: LocalDate, archive: Boolean): String {
        val host = if (archive) "https://archive-api.open-meteo.com/v1/archive" else "https://api.open-meteo.com/v1/forecast"
        fun f(x: Double) = String.format(Locale.ROOT, "%.2f", x)
        return "$host?latitude=${f(place.lat)}&longitude=${f(place.lon)}&daily=$DAILY&timezone=auto&start_date=$start&end_date=$end"
    }

    /** The days in an Open-Meteo answer. Days it has no figures for are left out. */
    fun parse(text: String, fetchedAt: Long): List<DayWeather> {
        val root = try {
            Json.parseToJsonElement(text).jsonObject
        } catch (e: Exception) {
            throw IOException("The weather service sent something unexpected", e)
        }
        val daily = root["daily"] as? JsonObject ?: return emptyList()
        fun column(vararg names: String): JsonArray? = names.firstNotNullOfOrNull { daily[it] as? JsonArray }
        val time = column("time") ?: return emptyList()
        val code = column("weather_code", "weathercode") ?: return emptyList()
        val high = column("temperature_2m_max") ?: return emptyList()
        val low = column("temperature_2m_min") ?: return emptyList()
        val rain = column("precipitation_sum")
        return time.indices.mapNotNull { i ->
            val date = time[i].jsonPrimitive.content
            val c = code.getOrNull(i)?.takeUnless { it is JsonNull }?.jsonPrimitive?.intOrNull
            val h = high.getOrNull(i)?.takeUnless { it is JsonNull }?.jsonPrimitive?.doubleOrNull
            val l = low.getOrNull(i)?.takeUnless { it is JsonNull }?.jsonPrimitive?.doubleOrNull
            if (c == null || h == null || l == null) return@mapNotNull null
            val mm = rain?.getOrNull(i)?.takeUnless { it is JsonNull }?.jsonPrimitive?.doubleOrNull
            DayWeather(date = date, code = c, highC = h, lowC = l, rainMm = mm, fetchedAt = fetchedAt)
        }
    }

    fun fetch(place: Place, start: LocalDate, end: LocalDate, archive: Boolean, now: Long = System.currentTimeMillis()): List<DayWeather> {
        val conn = URL(url(place, start, end, archive)).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "MissionLog-Android/1.0 (personal diary app)")
            val code = conn.responseCode
            if (code == 429) throw WeatherLimitException()
            if (code != 200) throw IOException("The weather service said $code")
            return parse(conn.inputStream.use { it.readBytes().decodeToString() }, now)
        } finally {
            conn.disconnect()
        }
    }
}

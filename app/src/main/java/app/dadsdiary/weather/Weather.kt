package app.dadsdiary.weather

import app.dadsdiary.data.DayWeather
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** The kinds of weather the report shows an icon for. */
enum class Sky { Sun, PartCloud, Cloud, Fog, Drizzle, Rain, Snow, Storm }

/**
 * The weather on a day, in words. Codes are the WMO ones Open-Meteo uses for the day's main
 * weather; temperatures are the day's high and low in °C.
 */
object Weather {
    fun describe(code: Int): String = when (code) {
        0 -> "Sunny"
        1 -> "Mostly sunny"
        2 -> "Sunny spells"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        51 -> "Light drizzle"
        53 -> "Drizzle"
        55 -> "Heavy drizzle"
        56, 57 -> "Freezing drizzle"
        61 -> "Light rain"
        63 -> "Rain"
        65 -> "Heavy rain"
        66, 67 -> "Freezing rain"
        71 -> "Light snow"
        73 -> "Snow"
        75 -> "Heavy snow"
        77 -> "Sleet"
        80 -> "Light showers"
        81 -> "Showers"
        82 -> "Heavy showers"
        85 -> "Snow showers"
        86 -> "Heavy snow showers"
        95 -> "Thunderstorms"
        96, 99 -> "Thunderstorms and hail"
        else -> "Mixed weather"
    }

    fun sky(code: Int): Sky = when (code) {
        0, 1 -> Sky.Sun
        2 -> Sky.PartCloud
        3 -> Sky.Cloud
        45, 48 -> Sky.Fog
        in 51..57 -> Sky.Drizzle
        in 61..67, in 80..82 -> Sky.Rain
        in 71..77, 85, 86 -> Sky.Snow
        in 95..99 -> Sky.Storm
        else -> Sky.Cloud
    }

    /** "Light rain, 4–9°C" */
    fun line(w: DayWeather): String {
        val low = w.lowC.roundToInt()
        val high = w.highC.roundToInt()
        val temps = if (low == high) "$high°C" else "${low}–$high°C"
        return "${describe(w.code)}, $temps"
    }

    /** The same, read out properly by TalkBack ("4 to 9 degrees"). */
    fun spoken(w: DayWeather): String =
        "${describe(w.code)}, ${w.lowC.roundToInt()} to ${w.highC.roundToInt()} degrees"

    /** How many days back the forecast service has; older days come from the archive. */
    const val RECENT_DAYS = 90L

    /** The archive is about five days behind: the last week comes from the forecast service. */
    const val ARCHIVE_LAG_DAYS = 7L

    /**
     * Whether [w] for [date] should be fetched again: it was fetched before the day was over
     * (so it's a forecast), and either the day has now ended or it's over 3 hours old.
     */
    fun stale(w: DayWeather?, date: LocalDate, now: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        if (w == null) return true
        val dayEnds = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        if (w.fetchedAt >= dayEnds) return false
        return now >= dayEnds || now - w.fetchedAt > 3 * 3_600_000L
    }
}

/**
 * Searching the files for weather: "rain", "snowy", "sunny", "foggy", "thunder", "hot", "cold".
 * A weather word finds days with that weather as well as reports that mention it.
 */
object WeatherSearch {
    private val kinds: Map<String, (DayWeather) -> Boolean> = run {
        val rain: (DayWeather) -> Boolean = { it.code in 51..67 || it.code in 80..82 || it.code in 95..99 }
        val snow: (DayWeather) -> Boolean = { it.code in 71..77 || it.code == 85 || it.code == 86 }
        val sun: (DayWeather) -> Boolean = { it.code in 0..2 }
        val fog: (DayWeather) -> Boolean = { it.code == 45 || it.code == 48 }
        val storm: (DayWeather) -> Boolean = { it.code in 95..99 }
        val drizzle: (DayWeather) -> Boolean = { it.code in 51..57 }
        val cloud: (DayWeather) -> Boolean = { it.code == 3 }
        val hot: (DayWeather) -> Boolean = { it.highC >= 25.0 }
        val cold: (DayWeather) -> Boolean = { it.lowC <= 0.0 }
        mapOf(
            "rain" to rain, "rainy" to rain, "raining" to rain, "wet" to rain, "showers" to rain,
            "snow" to snow, "snowy" to snow, "snowing" to snow, "sleet" to snow,
            "sun" to sun, "sunny" to sun, "sunshine" to sun,
            "fog" to fog, "foggy" to fog, "mist" to fog, "misty" to fog,
            "thunder" to storm, "thunderstorm" to storm, "storm" to storm, "stormy" to storm, "lightning" to storm,
            "drizzle" to drizzle,
            "cloudy" to cloud, "overcast" to cloud,
            "hot" to hot, "heatwave" to hot, "scorcher" to hot,
            "cold" to cold, "freezing" to cold, "frost" to cold, "frosty" to cold,
        )
    }

    fun isWeatherWord(word: String): Boolean = word.lowercase() in kinds

    /** True if [w] fits every weather word in [words] (other words are ignored). */
    fun matches(words: List<String>, w: DayWeather): Boolean =
        words.mapNotNull { kinds[it.lowercase()] }.all { it(w) }
}

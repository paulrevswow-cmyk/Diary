package app.dadsdiary.weather

import app.dadsdiary.data.DayWeather
import app.dadsdiary.data.SearchHit
import app.dadsdiary.diary.SearchQuery
import app.dadsdiary.diary.WeatherHits
import app.dadsdiary.golf.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class WeatherTest {
    private fun w(date: String, code: Int, high: Double = 10.0, low: Double = 4.0, fetchedAt: Long = 0) =
        DayWeather(date, code, high, low, null, fetchedAt)

    @Test
    fun wordsAndLines() {
        assertEquals("Light rain, 4–9°C", Weather.line(w("2026-12-21", 61, 9.4, 3.6)))
        assertEquals("Sunny, 21°C", Weather.line(w("2026-07-01", 0, 21.2, 20.8)))
        assertEquals("Light rain, 4 to 9 degrees", Weather.spoken(w("2026-12-21", 61, 9.4, 3.6)))
        assertEquals("Heavy snow", Weather.describe(75))
        assertEquals("Mixed weather", Weather.describe(42))
        assertEquals(Sky.Rain, Weather.sky(81))
        assertEquals(Sky.Storm, Weather.sky(95))
        assertEquals(Sky.Sun, Weather.sky(1))
        // Every code has words and an icon.
        (0..99).forEach { Weather.describe(it); Weather.sky(it) }
    }

    @Test
    fun forecastsAreFetchedAgainButFinishedDaysAreNot() {
        val zone = ZoneOffset.UTC
        val day = LocalDate.of(2026, 12, 21)
        val morning = day.atTime(8, 0).toInstant(zone).toEpochMilli()
        val hour = 3_600_000L
        assertTrue("nothing yet", Weather.stale(null, day, morning, zone))
        val forecast = w("2026-12-21", 61, fetchedAt = morning)
        assertFalse("fresh forecast", Weather.stale(forecast, day, morning + hour, zone))
        assertTrue("forecast over 3 hours old", Weather.stale(forecast, day, morning + 4 * hour, zone))
        val tomorrow = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        assertTrue("the day is over: get the real thing", Weather.stale(forecast, day, tomorrow + hour, zone))
        val final = w("2026-12-21", 61, fetchedAt = tomorrow + hour)
        assertFalse("fetched after the day ended: done", Weather.stale(final, day, tomorrow + 100 * hour, zone))
    }

    @Test
    fun searchWords() {
        assertTrue(WeatherSearch.isWeatherWord("Rain"))
        assertTrue(WeatherSearch.isWeatherWord("sunny"))
        assertFalse(WeatherSearch.isWeatherWord("golf"))
        assertTrue(WeatherSearch.matches(listOf("rain"), w("d", 63)))
        assertTrue(WeatherSearch.matches(listOf("rain"), w("d", 81)))
        assertFalse(WeatherSearch.matches(listOf("rain"), w("d", 0)))
        assertTrue(WeatherSearch.matches(listOf("golf", "sunny"), w("d", 1)))
        assertTrue(WeatherSearch.matches(listOf("hot"), w("d", 0, high = 27.0)))
        assertTrue(WeatherSearch.matches(listOf("cold"), w("d", 3, low = -2.0)))
        assertFalse(WeatherSearch.matches(listOf("cold", "snow"), w("d", 3, low = -2.0)))
    }

    @Test
    fun searchFindsReportsByWordOrByWeather() {
        val text = listOf(SearchHit("2026-03-01", "Golf in the ${SearchQuery.START}rain${SearchQuery.END}"))
        val candidates = listOf(
            SearchHit("2026-03-01", "Golf in the rain"),
            SearchHit("2026-02-01", "Golf with Dave"),
            SearchHit("2026-01-01", "Golf, freezing"),
        )
        val weather = mapOf("2026-02-01" to w("2026-02-01", 63, 8.0, 5.0), "2026-01-01" to w("2026-01-01", 0))
        val hits = WeatherHits.merge(text, candidates, weather, listOf("golf", "rain"))
        assertEquals(listOf("2026-03-01", "2026-02-01"), hits.map { it.date })
        val byWeather = SearchQuery.parseSnippet(hits[1].snippet)
        assertEquals("Rain, 5–8°C · Golf with Dave", byWeather.text)
        assertEquals(listOf(0 until 11), byWeather.highlights)
    }

    @Test
    fun readsTheWeatherService() {
        val json = """
            {"latitude":53.5,"daily_units":{},"daily":{
              "time":["2026-12-19","2026-12-20","2026-12-21"],
              "weather_code":[61,null,3],
              "temperature_2m_max":[9.1,8.0,7.5],
              "temperature_2m_min":[4.2,3.0,2.25],
              "precipitation_sum":[3.4,0.0,null]}}
        """.trimIndent()
        val days = OpenMeteo.parse(json, fetchedAt = 99)
        assertEquals(listOf("2026-12-19", "2026-12-21"), days.map { it.date })
        assertEquals(DayWeather("2026-12-19", 61, 9.1, 4.2, 3.4, 99), days[0])
        assertEquals(null, days[1].rainMm)
        // The older name for the code column works too.
        assertEquals(1, OpenMeteo.parse("""{"daily":{"time":["2020-01-01"],"weathercode":[0],"temperature_2m_max":[5],"temperature_2m_min":[1]}}""", 0).size)
        assertTrue(OpenMeteo.parse("""{"error":true,"reason":"Bad date"}""", 0).isEmpty())
    }

    @Test
    fun askOnlyForARoughPlace() {
        val url = OpenMeteo.url(Place(53.48123, -2.24256), LocalDate.of(2019, 1, 2), LocalDate.of(2019, 12, 30), archive = true)
        assertTrue(url.startsWith("https://archive-api.open-meteo.com/v1/archive?"))
        assertTrue(url.contains("latitude=53.48&longitude=-2.24&"))
        assertTrue(url.contains("start_date=2019-01-02&end_date=2019-12-30"))
        assertTrue(OpenMeteo.url(Place(1.0, 1.0), LocalDate.MIN, LocalDate.MIN, archive = false).startsWith("https://api.open-meteo.com/v1/forecast?"))
    }

    @Test
    fun olderReportsAreFetchedAYearAtATime() {
        val today = LocalDate.of(2026, 12, 21)
        val dates = listOf("2019-03-04", "2019-11-30", "2021-06-01", "2026-12-10", "2026-12-18", "2026-12-21").map(LocalDate::parse)
        assertEquals(
            listOf(
                WeatherRequest(LocalDate.of(2019, 3, 4), LocalDate.of(2019, 11, 30), archive = true),
                WeatherRequest(LocalDate.of(2021, 6, 1), LocalDate.of(2021, 6, 1), archive = true),
                WeatherRequest(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 10), archive = true),
                WeatherRequest(LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 21), archive = false),
            ),
            WeatherPlan.requests(dates, today),
        )
        assertTrue(WeatherPlan.requests(emptyList(), today).isEmpty())
    }
}

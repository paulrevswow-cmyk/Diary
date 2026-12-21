package app.dadsdiary.weather

import app.dadsdiary.golf.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Manual check against the real service: LIVE_WEATHER=1 ./gradlew testDebugUnitTest --tests '*OpenMeteoLive*' */
class OpenMeteoLiveTest {
    private val manchester = Place(53.48, -2.24)

    @Test
    fun recentDays() {
        if (System.getenv("LIVE_WEATHER") == null) return
        val today = LocalDate.now()
        val days = OpenMeteo.fetch(manchester, today.minusDays(3), today, archive = false)
        days.forEach { println("LIVE forecast ${it.date}: ${Weather.line(it)} rain=${it.rainMm}") }
        assertEquals(4, days.size)
        assertEquals(today.toString(), days.last().date)
    }

    @Test
    fun aYearFromTheArchive() {
        if (System.getenv("LIVE_WEATHER") == null) return
        val days = OpenMeteo.fetch(manchester, LocalDate.of(2019, 1, 1), LocalDate.of(2019, 12, 31), archive = true)
        println("LIVE archive 2019: ${days.size} days, first ${days.first().let { "${it.date} ${Weather.line(it)}" }}")
        assertEquals(365, days.size)
        assertTrue(days.any { it.code in 61..65 })
    }
}

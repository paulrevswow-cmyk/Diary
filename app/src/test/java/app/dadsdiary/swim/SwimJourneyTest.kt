package app.dadsdiary.swim

import org.junit.Assert.assertEquals
import org.junit.Test

class SwimJourneyTest {
    @Test
    fun partWayRound() {
        val p = SwimJourney.position(291_250)
        assertEquals(0, p.lapsDone)
        assertEquals("Douglas, Isle of Man", SwimJourney.STOPS[p.lastStop].name)
        assertEquals("Belfast", SwimJourney.STOPS[p.nextStop].name)
        assertEquals(18.75, p.kmToNext, 0.001)
        assertEquals("You've reached Douglas, Isle of Man. 19 km to Belfast, over to Belfast Lough.", SwimJourney.summary(p))
    }

    @Test
    fun theStartAndLaterLaps() {
        assertEquals("You've set off from Salford Quays. 65 km to Liverpool.", SwimJourney.summary(SwimJourney.position(0)))
        val p = SwimJourney.position((SwimJourney.LAP_KM + 10) * 1000L)
        assertEquals(1, p.lapsDone)
        assertEquals(0, p.lastStop)
        assertEquals("Home again, and off round once more. 55 km to Liverpool.", SwimJourney.summary(p))
        assertEquals(1, SwimJourney.position(SwimJourney.LAP_KM * 1000L).lapsDone)
    }

    @Test
    fun channelsAndRounding() {
        assertEquals(8, SwimJourney.channels(291_250))
        assertEquals("Under 1 km", SwimJourney.kmText(0.4))
        assertEquals("1,201 km", SwimJourney.kmText(1200.9))
    }
}

package app.dadsdiary.swim

import kotlin.math.floor

/** A port of call on the long swim, [km] from the start of the lap. */
data class Stop(val name: String, val km: Int, val via: String)

/** Where all his swimming would have taken him by now. */
data class JourneyPosition(
    /** Laps finished; the current lap is [lapsDone] + 1. */
    val lapsDone: Int,
    val kmIntoLap: Double,
    /** Index in [SwimJourney.STOPS] of the last stop reached. */
    val lastStop: Int,
    /** The next stop, and how far off it is. */
    val nextStop: Int,
    val kmToNext: Double,
)

/**
 * Every metre he has ever swum, laid end to end as one long swim: out of Salford Quays, down the
 * Ship Canal and round the Irish Sea, then home again. Distances are rough, along a swimmer's
 * route, and the trip starts again once he's home.
 */
object SwimJourney {
    const val TITLE = "Round the Irish Sea"

    val STOPS = listOf(
        Stop("Salford Quays", 0, "the start"),
        Stop("Liverpool", 65, "down the Ship Canal and the Mersey"),
        Stop("Douglas, Isle of Man", 200, "across the Irish Sea"),
        Stop("Belfast", 310, "over to Belfast Lough"),
        Stop("Dublin", 475, "down the Irish coast"),
        Stop("Holyhead", 585, "across to Anglesey"),
        Stop("Llandudno", 655, "along the North Wales coast"),
        Stop("Liverpool", 730, "back across Liverpool Bay"),
        Stop("Salford Quays", 795, "up the Ship Canal, home"),
    )
    val LAP_KM: Int = STOPS.last().km

    /** The English Channel, Dover to Cap Gris-Nez. */
    const val CHANNEL_METRES = 33_800L

    fun position(metres: Long): JourneyPosition {
        val km = metres.coerceAtLeast(0) / 1000.0
        val laps = floor(km / LAP_KM).toInt()
        val into = km - laps * LAP_KM
        val last = STOPS.indexOfLast { it.km <= into }
        val next = (last + 1).coerceAtMost(STOPS.lastIndex)
        return JourneyPosition(laps, into, last, next, STOPS[next].km - into)
    }

    /** Whole crossings of the Channel. */
    fun channels(metres: Long): Long = metres / CHANNEL_METRES

    /** "You've reached Douglas, Isle of Man, and you're 19 km short of Belfast." */
    fun summary(p: JourneyPosition): String {
        val last = STOPS[p.lastStop]
        val next = STOPS[p.nextStop]
        val toGo = kmText(p.kmToNext)
        return if (p.lastStop == 0) {
            if (p.lapsDone == 0) "You've set off from Salford Quays. $toGo to ${next.name}."
            else "Home again, and off round once more. $toGo to ${next.name}."
        } else {
            "You've reached ${last.name}. $toGo to ${next.name}, ${next.via}."
        }
    }

    /** "19 km", or "under 1 km". */
    fun kmText(km: Double): String = if (km < 1) "Under 1 km" else "%,d km".format(kotlin.math.round(km).toLong().coerceAtLeast(1))
}

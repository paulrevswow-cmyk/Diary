package app.dadsdiary.sos

import app.dadsdiary.data.PubVisit
import app.dadsdiary.golf.Geo
import app.dadsdiary.golf.Place

/** One pub on the passport page: the pub, its stamp if he has one, and how far away it is. */
data class PassportEntry(val pub: Pub, val visit: PubVisit?, val miles: Double?)

object Passport {
    /** Close enough to count as "at the pub": about 250 metres, allowing for a wobbly phone fix. */
    const val AT_THE_PUB_MILES = 0.15

    private val counties = setOf(
        "merseyside", "lancashire", "lancs", "cheshire", "greater manchester", "derbyshire",
        "west yorkshire", "cumbria", "staffordshire",
    )

    /** "Hard Lane, St Helens, Merseyside, WA10 6TL" → "St Helens"; "90/92 Portland Street, Manchester, M1 4GX" → "Manchester". */
    fun town(pub: Pub): String? {
        val parts = pub.address.split(',').map { it.trim() }.filter { it.isNotEmpty() && !it.equals(pub.postcode, ignoreCase = true) }
            .dropLastWhile { it.lowercase() in counties }
        return parts.takeIf { it.size >= 2 }?.last()
    }

    /** Letters for the middle of a stamp: "Old Monkey" → "OM", "Ape & Apple" → "AA", "Abbey" → "AB". */
    fun initials(name: String): String {
        val words = name.split(' ', '-').filter { w -> w.isNotBlank() && w.first().isLetter() && w.lowercase() !in setOf("the", "and", "of") }
        return when {
            words.isEmpty() -> name.take(2).uppercase()
            words.size == 1 -> words[0].take(2).uppercase()
            else -> "${words[0].first()}${words[1].first()}".uppercase()
        }
    }

    /** A slight tilt for each stamp, always the same for the same pub, so the page looks hand-stamped. */
    fun tilt(key: String): Float = (Math.floorMod(key.hashCode(), 15) - 7).toFloat()

    /**
     * Every pub, with stamps matched up. Nearest first when we know where he is, otherwise A to Z.
     * Visits are matched by key, so a stamp follows its pub even if the list is refreshed.
     */
    fun entries(pubs: List<Pub>, visits: List<PubVisit>, here: Place?): List<PassportEntry> {
        val byKey = visits.associateBy { it.pubKey }
        val list = pubs.map { PassportEntry(it, byKey[it.key], here?.let { h -> Geo.miles(h, it.place) }) }
        return if (here != null) list.sortedBy { it.miles } else list.sortedBy { it.pub.name.lowercase() }
    }

    /** Stamps for pubs in the list, oldest first (stamps for pubs no longer listed still count in the backup, not here). */
    fun stamped(pubs: List<Pub>, visits: List<PubVisit>): List<Pair<Pub, PubVisit>> {
        val byKey = pubs.associateBy { it.key }
        return visits.sortedBy { it.date }.mapNotNull { v -> byKey[v.pubKey]?.let { it to v } }
    }
}

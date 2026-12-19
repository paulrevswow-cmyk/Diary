package app.dadsdiary.sos

import android.content.Context
import app.dadsdiary.golf.Geo
import app.dadsdiary.golf.Place
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Pub(
    val name: String,
    val address: String,
    val postcode: String,
    val phone: String? = null,
    val lat: Double,
    val lon: Double,
    val url: String? = null,
) {
    val place get() = Place(lat, lon)

    /** Its id on the brewery's site (the end of its web address), used to remember passport stamps. */
    val key: String get() = url?.trimEnd('/')?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "$name|$postcode"
}

@Serializable
data class PubList(val source: String, val fetched: String, val pubs: List<Pub>)

data class NearbyPub(val pub: Pub, val miles: Double)

/**
 * Every Joseph Holt pub, from the brewery's own pub finder, shipped with the app (assets/holts_pubs.json)
 * so SOS works at once, with no server to wait for. `tools/holts_pubs.py` refreshes the list.
 */
object HoltsPubs {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile private var cached: PubList? = null

    fun parse(text: String): PubList = json.decodeFromString(PubList.serializer(), text)

    fun load(context: Context): PubList =
        cached ?: context.assets.open("holts_pubs.json").use { parse(it.readBytes().decodeToString()) }.also { cached = it }

    /** The [count] pubs nearest [here], nearest first. */
    fun nearest(pubs: List<Pub>, here: Place, count: Int = 5): List<NearbyPub> =
        pubs.map { NearbyPub(it, Geo.miles(here, it.place)) }.sortedBy { it.miles }.take(count)
}

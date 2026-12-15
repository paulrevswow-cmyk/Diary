package app.dadsdiary.golf

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** A golf course as OpenStreetMap describes it. */
data class FoundCourse(
    val osmId: String,
    val name: String,
    val place: Place,
    val town: String? = null,
    val website: String? = null,
    val phone: String? = null,
    val holes: Int? = null,
    val par: Int? = null,
    val privateClub: Boolean = false,
)

/** The course finder answered, but was too busy (or ran out of time) to do the search. */
class FinderBusyException(message: String) : IOException(message)

/**
 * Finds golf courses with OpenStreetMap's free Overpass service. Only the search area is sent:
 * no account, key or anything about Dad.
 */
object Overpass {
    /** Public Overpass servers, tried in turn. They're run by volunteers and are sometimes busy. */
    val servers = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.private.coffee/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
    )

    /**
     * A box just big enough to hold the 50-mile circle; [parse] trims it to the circle. A box is
     * far cheaper for the server than an "around" search, and the small timeout and memory
     * declared here let a busy server fit the request in sooner.
     */
    fun query(centre: Place, miles: Double = Geo.SEARCH_MILES): String {
        val dLat = miles / 69.0
        val dLon = miles / (69.17 * kotlin.math.cos(Math.toRadians(centre.lat))).coerceAtLeast(1.0)
        fun f(x: Double) = "%.4f".format(java.util.Locale.ROOT, x)
        val box = "${f(centre.lat - dLat)},${f(centre.lon - dLon)},${f(centre.lat + dLat)},${f(centre.lon + dLon)}"
        return "[out:json][timeout:60][maxsize:67108864][bbox:$box];nwr[\"leisure\"=\"golf_course\"];out center tags;"
    }

    /**
     * Asks each server in turn, and goes round twice more, after a pause, if they were all busy (busy servers usually say so within a second).
     * Throws [FinderBusyException] if a server answered but was busy, or [IOException] if none
     * could be reached. Blocks: call off the main thread.
     */
    fun fetch(centre: Place, miles: Double = Geo.SEARCH_MILES, rounds: Int = 3, pauseMs: Long = 3_000): List<FoundCourse> {
        val body = "data=" + URLEncoder.encode(query(centre, miles), "UTF-8")
        var busy: FinderBusyException? = null
        var unreachable: IOException? = null
        repeat(rounds) { round ->
            if (round > 0) Thread.sleep(pauseMs)
            for (server in servers) {
                try {
                    return parse(post(server, body), centre, miles)
                } catch (e: FinderBusyException) {
                    busy = e
                } catch (e: IOException) {
                    unreachable = e
                }
            }
        }
        throw busy ?: unreachable ?: IOException("No server answered")
    }

    private fun post(server: String, body: String): String {
        val conn = URL(server).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 75_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "MissionLog-Android/1.0 (personal diary app)")
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            if (code == 429 || code == 503 || code == 504) throw FinderBusyException("$server is busy ($code)")
            if (code != 200) throw IOException("$server said $code")
            return conn.inputStream.use { it.readBytes().decodeToString() }
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Turns an Overpass answer into courses within [miles] of [centre]. Unnamed areas are left out
     * (they're usually bits of a course mapped separately), and a course mapped twice under the
     * same name, close together, is kept once.
     */
    fun parse(text: String, centre: Place, miles: Double = Geo.SEARCH_MILES): List<FoundCourse> {
        val root = try {
            Json.parseToJsonElement(text).jsonObject
        } catch (e: Exception) {
            // Busy servers send an HTML error page, sometimes even with "200 OK".
            if (text.contains("too busy") || text.contains("runtime error") || text.contains("rate_limited")) {
                throw FinderBusyException("The course finder is busy")
            }
            throw IOException("Unexpected answer from the course finder", e)
        }
        // A search that ran out of time or memory says so here, and its results would be incomplete.
        root.str("remark")?.let { if (it.contains("runtime error")) throw FinderBusyException(it) }
        val elements = root["elements"]?.jsonArray ?: return emptyList()
        val found = elements.mapNotNull { el ->
            val o = el.jsonObject
            val type = o.str("type") ?: return@mapNotNull null
            val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val point = (o["center"]?.jsonObject ?: o)
            val lat = point["lat"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val lon = point["lon"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val tags = o["tags"]?.jsonObject ?: JsonObject(emptyMap())
            val name = (tags.str("name") ?: tags.str("name:en") ?: tags.str("official_name"))
                ?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            if (notACourse(name, tags)) return@mapNotNull null
            val description = tags.str("description").orEmpty()
            FoundCourse(
                osmId = "$type/$id",
                name = name,
                place = Place(lat, lon),
                town = tags.first("addr:city", "addr:town", "addr:village", "addr:suburb", "addr:place"),
                website = tags.first("website", "contact:website", "url")?.let(::cleanWebsite),
                phone = tags.first("phone", "contact:phone"),
                holes = (
                    tags.first("golf:holes", "holes", "golf:course:holes")?.toIntOrNull()
                        ?: tags.str("golf:course")?.let { holesTag.matchEntire(it) }?.groupValues?.get(1)?.toIntOrNull()
                        ?: descriptionHoles.find(description)?.groupValues?.get(1)?.toIntOrNull()
                        ?: descriptionHoles.find(name)?.groupValues?.get(1)?.toIntOrNull()
                    )?.takeIf { it in 1..72 },
                par = (
                    tags.first("golf:par", "par")?.toIntOrNull()
                        ?: descriptionPar.find(description)?.groupValues?.get(1)?.toIntOrNull()
                    )?.takeIf { it in 20..80 },
                privateClub = tags.str("access") in setOf("private", "members", "customers"),
            )
        }.filter { Geo.miles(centre, it.place) <= miles }

        // Same name within 2 miles: keep the way/relation (the whole course) over a single point.
        val rank = mapOf("relation" to 0, "way" to 1, "node" to 2)
        val kept = mutableListOf<FoundCourse>()
        for (c in found.sortedBy { f -> rank[f.osmId.substringBefore('/')] ?: 3 }) {
            val twin = kept.indexOfFirst { sameName(it.name, c.name) && Geo.miles(it.place, c.place) < 2 }
            if (twin < 0) kept += c else kept[twin] = kept[twin].fillFrom(c)
        }
        return kept.sortedBy { Geo.miles(centre, it.place) }
    }

    private val holesTag = Regex("""(\d+)_hole""")
    private val descriptionHoles = Regex("""\b(\d{1,2})[ -]holes?\b""", RegexOption.IGNORE_CASE)
    private val descriptionPar = Regex("""\bpar (\d{2})\b""", RegexOption.IGNORE_CASE)
    private val notCourseKinds = setOf("pitch_and_putt", "driving_range", "miniature_golf", "footgolf", "disc_golf")
    private val notCourseName = Regex(
        """\(closed\)|\bindoor\b|\bstudio\b|simulator|pitch (&|and|n) putt|foot ?golf|adventure golf|crazy golf|mini(ature)? golf|disc golf""",
        RegexOption.IGNORE_CASE,
    )
    private val rangeName = Regex("""\b(driving )?range\b""", RegexOption.IGNORE_CASE)
    private val clubName = Regex("""\b(club|course|links)\b""", RegexOption.IGNORE_CASE)

    /** Driving ranges, pitch and putt, indoor studios and closed courses are left out. */
    private fun notACourse(name: String, tags: JsonObject): Boolean =
        tags.str("golf") == "driving_range" ||
            tags.str("golf:course") in notCourseKinds ||
            tags.str("disused") == "yes" ||
            notCourseName.containsMatchIn(name) ||
            (rangeName.containsMatchIn(name) && !clubName.containsMatchIn(name))

    fun sameName(a: String, b: String): Boolean = normalise(a) == normalise(b)

    private fun normalise(s: String) = s.lowercase().replace("&", "and").replace(Regex("[^a-z0-9]"), "")

    private fun cleanWebsite(s: String): String {
        val t = s.trim().split(';').first().trim()
        return if (t.startsWith("http://") || t.startsWith("https://")) t else "https://$t"
    }

    private fun FoundCourse.fillFrom(o: FoundCourse) = copy(
        town = town ?: o.town, website = website ?: o.website, phone = phone ?: o.phone,
        holes = holes ?: o.holes, par = par ?: o.par, privateClub = privateClub || o.privateClub,
    )

    private fun JsonObject.str(key: String) = this[key]?.jsonPrimitive?.contentOrNull
    private fun JsonObject.first(vararg keys: String) = keys.firstNotNullOfOrNull { str(it)?.trim()?.takeIf(String::isNotEmpty) }
}

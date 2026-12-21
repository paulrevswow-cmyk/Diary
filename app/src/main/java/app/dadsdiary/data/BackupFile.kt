package app.dadsdiary.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The app's import/backup file format. `tools/import_xlsx.py` writes it from the
 * original spreadsheet, and the app's export (phase 5) will write the same thing,
 * so one importer handles both the first load and restoring a backup.
 */
@Serializable
data class BackupFile(
    val format: String,
    val version: Int,
    @SerialName("exported_at") val exportedAt: String? = null,
    val diary: List<DiaryItem> = emptyList(),
    val swims: List<SwimItem> = emptyList(),
    val sayings: List<SayingItem> = emptyList(),
    /** Added in version 2. Null in older files and those made from the spreadsheet. */
    val golf: GolfSection? = null,
    /** Added in version 4: the Holts pub passport. */
    val pubs: List<PubVisitItem>? = null,
    /** The weather filed with reports. Optional, so older versions of the app skip it. */
    val weather: List<WeatherItem>? = null,
) {
    @Serializable
    data class WeatherItem(
        val date: String,
        /** WMO weather code. */
        val code: Int,
        @SerialName("high_c") val highC: Double,
        @SerialName("low_c") val lowC: Double,
        @SerialName("rain_mm") val rainMm: Double? = null,
    )

    @Serializable
    data class PubVisitItem(
        val key: String,
        val name: String,
        val date: String,
        /** 1 to 5 pints; left out if not rated. */
        val rating: Int? = null,
        val note: String? = null,
    )

    @Serializable
    data class DiaryItem(val date: String, val text: String)

    @Serializable
    data class SwimItem(
        val date: String,
        val metres: Int,
        val lengths: Int? = null,
        @SerialName("pool_metres") val poolMetres: Int? = null,
        val note: String? = null,
    )

    @Serializable
    data class SayingItem(
        val text: String,
        /** The day it was added to the app (yyyy-MM-dd); left out when not known, as for the spreadsheet's sayings. */
        val added: String? = null,
    )

    @Serializable
    data class GolfSection(
        /** Dad's current handicap index; negative for a plus handicap. */
        val handicap: Double? = null,
        val courses: List<CourseItem> = emptyList(),
        val rounds: List<RoundItem> = emptyList(),
    )

    /** [ref] links rounds to their course within the file. */
    @Serializable
    data class CourseItem(
        val ref: String,
        val name: String,
        @SerialName("osm_id") val osmId: String? = null,
        val lat: Double? = null,
        val lon: Double? = null,
        val town: String? = null,
        val website: String? = null,
        val phone: String? = null,
        val holes: Int? = null,
        val par: Int? = null,
        @SerialName("course_rating") val courseRating: Double? = null,
        val slope: Int? = null,
        val yards: Int? = null,
        @SerialName("private_club") val privateClub: Boolean = false,
        @SerialName("my_rating") val myRating: Int? = null,
        @SerialName("played_before") val playedBefore: Boolean = false,
        val notes: String? = null,
        val hidden: Boolean = false,
        /** Version 3: each hole's par, null where not set. */
        @SerialName("hole_pars") val holePars: List<Int?>? = null,
    )

    @Serializable
    data class RoundItem(
        val course: String,
        val date: String,
        val score: Int,
        val handicap: Double? = null,
        val notes: String? = null,
        /** Version 3: strokes on each hole, null where not played yet. */
        @SerialName("hole_scores") val holeScores: List<Int?>? = null,
    )

    companion object {
        const val FORMAT = "dads-diary"
        const val VERSION = 4

        private val json = Json { ignoreUnknownKeys = true }
        private val prettyJson = Json { prettyPrint = true }

        fun encode(file: BackupFile): String = prettyJson.encodeToString(serializer(), file)
        private val isoDate = Regex("""\d{4}-\d{2}-\d{2}""")

        /** Parses and checks a backup file. Throws [IllegalArgumentException] with a readable message. */
        fun parse(text: String): BackupFile {
            val file = try {
                json.decodeFromString(serializer(), text)
            } catch (e: Exception) {
                throw IllegalArgumentException("This isn't a diary file the app recognises.", e)
            }
            require(file.format == FORMAT) { "This isn't a diary file the app recognises." }
            require(file.version <= VERSION) { "This file was made by a newer version of the app." }
            file.diary.forEach { require(isoDate.matches(it.date)) { "Bad diary date: ${it.date}" } }
            file.pubs?.forEach {
                require(isoDate.matches(it.date)) { "Bad pub visit date: ${it.date}" }
                require(it.rating == null || it.rating in 1..5) { "Bad pub rating: ${it.rating}" }
            }
            file.weather?.forEach {
                require(isoDate.matches(it.date)) { "Bad weather date: ${it.date}" }
                require(it.code in 0..99) { "Bad weather code on ${it.date}" }
            }
            file.sayings.forEach { s -> s.added?.let { require(isoDate.matches(it)) { "Bad saying date: $it" } } }
            file.swims.forEach {
                require(isoDate.matches(it.date)) { "Bad swim date: ${it.date}" }
                require(it.metres > 0) { "Bad swim distance on ${it.date}" }
            }
            file.golf?.let { g ->
                val refs = g.courses.map { it.ref }.toSet()
                require(refs.size == g.courses.size) { "The file has two golf courses with the same ref." }
                g.rounds.forEach {
                    require(isoDate.matches(it.date)) { "Bad golf round date: ${it.date}" }
                    require(it.course in refs) { "A golf round on ${it.date} is for a course that isn't in the file." }
                    require(it.score > 0 || it.holeScores != null) { "Bad golf score on ${it.date}" }
                }
            }
            require(file.diary.map { it.date }.toSet().size == file.diary.size) {
                "The file has two diary entries for the same day."
            }
            return file
        }
    }
}

package app.dadsdiary.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

/** One diary entry per day. [date] is ISO "YYYY-MM-DD" so it sorts correctly as text. */
@Entity(tableName = "diary_entry", indices = [Index(value = ["date"], unique = true)])
data class DiaryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val text: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/** Full-text index over [DiaryEntry.text]; Room keeps it in sync with triggers. */
@Fts4(contentEntity = DiaryEntry::class)
@Entity(tableName = "diary_fts")
data class DiaryFts(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Long,
    val text: String,
)

@Entity(tableName = "swim", indices = [Index(value = ["date"])])
data class Swim(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val metres: Int,
    /** Lengths counted, when the swim was entered as lengths. */
    val lengths: Int? = null,
    @ColumnInfo(name = "pool_metres") val poolMetres: Int? = null,
    val note: String? = null,
)

@Entity(tableName = "saying")
data class Saying(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val position: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/**
 * A golf course: found with OpenStreetMap ([osmId] set) or added by hand. Location and contact
 * details come from the map; par, rating, slope and the rest Dad fills in from the scorecard.
 */
@Entity(tableName = "golf_course", indices = [Index(value = ["osm_id"], unique = true)])
data class GolfCourse(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "osm_id") val osmId: String? = null,
    val name: String,
    val lat: Double? = null,
    val lon: Double? = null,
    val town: String? = null,
    val website: String? = null,
    val phone: String? = null,
    val holes: Int? = null,
    val par: Int? = null,
    /** Official WHS course rating for the tees Dad plays, e.g. 70.4. */
    @ColumnInfo(name = "course_rating") val courseRating: Double? = null,
    /** WHS slope rating, 55–155 (113 is average). */
    val slope: Int? = null,
    val yards: Int? = null,
    @ColumnInfo(name = "private_club") val privateClub: Boolean = false,
    /** Dad's own score for the course, 1–10. */
    @ColumnInfo(name = "my_rating") val myRating: Int? = null,
    /** Played here before, even with no round logged. */
    @ColumnInfo(name = "played_before") val playedBefore: Boolean = false,
    val notes: String? = null,
    val hidden: Boolean = false,
    /** Par of each hole, comma-separated ("4,3,5,,4…", blank = not set); see golf.Holes. Added in version 3. */
    @ColumnInfo(name = "hole_pars") val holePars: String? = null,
)

/**
 * One round of golf. [handicap] is Dad's handicap index on the day, so old rounds keep their verdict.
 * A round scored hole by hole has [holeScores] (comma-separated, blank = not played yet) and its
 * [score] is their sum; until every hole has a score it's "in progress".
 */
@Entity(tableName = "golf_round", indices = [Index(value = ["course_id"])])
data class GolfRound(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "course_id") val courseId: Long,
    val date: String,
    val score: Int,
    val handicap: Double? = null,
    val notes: String? = null,
    @ColumnInfo(name = "hole_scores") val holeScores: String? = null,
)

/**
 * A stamp in Dad's Holts pub passport: the first time he marked a pub as visited.
 * [pubKey] is the pub's id from the brewery's list (the end of its web address); [name] is kept
 * too, so a stamp still makes sense if the list changes.
 */
@Entity(tableName = "pub_visit", indices = [Index(value = ["pub_key"], unique = true)])
data class PubVisit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "pub_key") val pubKey: String,
    val name: String,
    val date: String,
    /** His verdict: 1 to 5 pints, or null if not rated. */
    val rating: Int? = null,
    val note: String? = null,
)

/**
 * A photo on a day's report. The picture itself is a file in the app's own storage
 * (see PhotoStore); [file] is its name there. Photos aren't in the backup file.
 */
@Entity(tableName = "photo", indices = [Index(value = ["date"])])
data class Photo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val file: String,
    @ColumnInfo(name = "added_at") val addedAt: Long,
)

/**
 * The day's weather where he was, filed with the report (see weather.WeatherKeeper). [code] is
 * the WMO weather code; temperatures are the day's high and low in °C.
 */
@Entity(tableName = "weather")
data class DayWeather(
    @PrimaryKey val date: String,
    val code: Int,
    @ColumnInfo(name = "high_c") val highC: Double,
    @ColumnInfo(name = "low_c") val lowC: Double,
    @ColumnInfo(name = "rain_mm") val rainMm: Double? = null,
    /** When it was fetched: before the day ended, it's that day's forecast. */
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
)

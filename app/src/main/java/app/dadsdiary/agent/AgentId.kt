package app.dadsdiary.agent

import android.content.Context
import androidx.core.content.edit
import app.dadsdiary.golf.isComplete
import app.dadsdiary.today.Codename
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

/** What's printed on the agent's ID card, worked out from the files. */
data class IdCardFacts(
    val rank: String,
    val clearance: String,
    val reports: Int,
    val km: Double,
    val rounds: Int,
    val pubs: Int,
    val medals: Int,
    /** The year of the first report, or null with none yet. */
    val since: Int?,
)

object AgentId {
    /** Rank rises with reports filed. */
    fun rank(reports: Int): String = when {
        reports < 50 -> "Cadet"
        reports < 200 -> "Field Agent"
        reports < 500 -> "Senior Agent"
        reports < 1000 -> "Double-O Agent"
        else -> "Head of Section"
    }

    /** Clearance rises with commendations earned. */
    fun clearance(medals: Int): String = when {
        medals < 3 -> "Restricted"
        medals < 8 -> "Confidential"
        medals < 14 -> "Secret"
        medals < 20 -> "Top Secret"
        else -> "Eyes Only"
    }

    fun facts(f: AgentFiles): IdCardFacts {
        val reports = f.entries.size
        val medals = f.medals.size
        return IdCardFacts(
            rank = rank(reports),
            clearance = clearance(medals),
            reports = reports,
            km = f.swims.sumOf { it.metres.toLong() } / 1000.0,
            rounds = f.rounds.count { it.isComplete },
            pubs = f.pubVisits.size,
            medals = medals,
            since = f.reportDates.firstOrNull()?.year,
        )
    }

    /** A codename for the card, "VELVET KIPPER": one of the daily names, never a festive one. */
    fun newCodename(random: Random = Random.Default): String {
        while (true) {
            val day = LocalDate.ofEpochDay(random.nextLong(0, 40L * 41L))
            if (day.monthValue != 12) return Codename.of(day).removePrefix("OPERATION ")
        }
    }

    /** The line of chevrons along the bottom, like the machine-readable strip on a passport. */
    fun machineLine(number: String, codename: String, length: Int = 30): String {
        val core = "<<" + number.filter { it.isLetterOrDigit() }.uppercase() + "<<" +
            codename.uppercase().map { if (it.isLetterOrDigit()) it else '<' }.joinToString("")
        return core.take(length).padEnd(length, '<')
    }
}

/** The bits of the ID card he sets himself, and his photo for it. */
class AgentProfile(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("agent", Context.MODE_PRIVATE)

    val photo: File get() = File(app.filesDir, "agent.jpg")

    var name: String
        get() = prefs.getString("name", "").orEmpty()
        set(v) = prefs.edit { putString("name", v.trim()) }

    var number: String
        get() = prefs.getString("number", null) ?: "007"
        set(v) = prefs.edit { putString("number", v.trim().ifEmpty { "007" }) }

    /** Picked once, the first time the card is opened, so it stays his. */
    var codename: String
        get() = prefs.getString("codename", null) ?: AgentId.newCodename().also { codename = it }
        set(v) = prefs.edit { putString("codename", v) }
}

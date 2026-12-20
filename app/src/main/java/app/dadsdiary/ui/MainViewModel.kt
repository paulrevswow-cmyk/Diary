package app.dadsdiary.ui

import androidx.core.content.edit
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.BackupFile
import app.dadsdiary.data.replaceAllWith
import app.dadsdiary.golf.GolfPrefs
import app.dadsdiary.medals.Medal
import app.dadsdiary.medals.Medals
import app.dadsdiary.medals.earnedMedals
import java.time.LocalDate
import app.dadsdiary.agent.Debrief
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class Counts(val diary: Int, val swims: Int, val swimMetres: Long, val sayings: Int) {
    val isEmpty get() = diary == 0 && swims == 0 && sayings == 0
}

sealed interface ImportState {
    data object Idle : ImportState
    data object Working : ImportState
    data class Done(val message: String) : ImportState
    data class Failed(val message: String) : ImportState
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val prefs = app.getSharedPreferences("app", android.content.Context.MODE_PRIVATE)

    /** True once Dad has loaded a file or chosen to start an empty diary. */
    private val _setUpDone = MutableStateFlow(prefs.getBoolean(KEY_SET_UP, false))
    val setUpDone: StateFlow<Boolean> = _setUpDone.asStateFlow()

    fun startEmpty() = markSetUp()

    private fun markSetUp() {
        // A new install starts with nothing to announce.
        prefs.edit { putBoolean(KEY_SET_UP, true).putInt(KEY_WHATS_NEW, WhatsNew.VERSION) }
        _setUpDone.update { true }
    }

    private val _showWhatsNew = MutableStateFlow(
        WhatsNew.shouldShow(prefs.getBoolean(KEY_SET_UP, false), prefs.getInt(KEY_WHATS_NEW, 0)),
    )
    /** True after an update with news Dad hasn't seen yet. */
    val showWhatsNew: StateFlow<Boolean> = _showWhatsNew.asStateFlow()

    fun whatsNewSeen() {
        prefs.edit { putInt(KEY_WHATS_NEW, WhatsNew.VERSION) }
        _showWhatsNew.value = false
    }

    /** Null until the first read from the database completes. */
    val counts: StateFlow<Counts?> = combine(
        db.diaryDao().count(), db.swimDao().count(), db.swimDao().totalMetres(), db.sayingDao().count(),
    ) { d, s, m, y -> Counts(d, s, m, y) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Commendations earned, by id, with the day each was earned (null if that can't be told). */
    val medals: StateFlow<Map<String, LocalDate?>?> = earnedMedals(app)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val seenMedals = MutableStateFlow(prefs.getStringSet(KEY_MEDALS_SEEN, emptySet())!!.toSet())

    /** Medals earned since Dad was last told, to announce. */
    val newMedals: StateFlow<List<Medal>> = combine(medals, seenMedals) { earned, seen ->
        earned.orEmpty().keys.let { ids -> Medals.ALL.filter { it.id in ids && it.id !in seen } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun medalsSeen() {
        val all = seenMedals.value + medals.value.orEmpty().keys
        prefs.edit { putStringSet(KEY_MEDALS_SEEN, all) }
        seenMedals.value = all
    }

    private val _showChristmasCard = MutableStateFlow(
        Festive.cardDay(LocalDate.now()) && !prefs.getBoolean("christmas_card_${LocalDate.now().year}", false),
    )
    /** HQ's Christmas card, once a year between Christmas Eve and Boxing Day. */
    val showChristmasCard: StateFlow<Boolean> = _showChristmasCard.asStateFlow()

    fun christmasCardSeen() {
        prefs.edit { putBoolean("christmas_card_${LocalDate.now().year}", true) }
        _showChristmasCard.value = false
    }

    private val _debriefReady = MutableStateFlow(
        Debrief.announceYear(LocalDate.now())?.takeUnless { prefs.getBoolean("debrief_seen_$it", false) },
    )
    /** The year whose debrief is ready to announce (from New Year's Eve through January), once. */
    val debriefReady: StateFlow<Int?> = _debriefReady.asStateFlow()

    fun debriefSeen() {
        _debriefReady.value?.let { y -> prefs.edit { putBoolean("debrief_seen_$y", true) } }
        _debriefReady.value = null
    }

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState.asStateFlow()

    fun import(uri: Uri) {
        _importState.value = ImportState.Working
        viewModelScope.launch {
            _importState.value = try {
                val summary = withContext(Dispatchers.IO) {
                    val text = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.use { it.readBytes().decodeToString() }
                        ?: throw IllegalArgumentException("Couldn't open that file.")
                    val file = BackupFile.parse(text)
                    db.replaceAllWith(file).also {
                        // A backup carries Dad's handicap too; the spreadsheet file doesn't, so leave it.
                        file.golf?.let { g -> GolfPrefs.get(getApplication()).setHandicap(g.handicap) }
                    }
                }
                markSetUp()
                ImportState.Done(
                    "Files received: ${summary.diaryEntries} reports, ${summary.swims} swims, " +
                        "${summary.sayings} sayings" + if (summary.golfRounds > 0) " and ${summary.golfRounds} golf rounds." else ".",
                )
            } catch (e: IllegalArgumentException) {
                ImportState.Failed(e.message ?: "That file couldn't be loaded.")
            } catch (e: Exception) {
                ImportState.Failed("That file couldn't be loaded.")
            }
        }
    }

    fun dismissImportMessage() {
        _importState.value = ImportState.Idle
    }

    private companion object {
        const val KEY_SET_UP = "set_up_done"
        const val KEY_WHATS_NEW = "whats_new_seen"
        // Renamed when medals began counting from 25 November 2026, so they're announced afresh.
        const val KEY_MEDALS_SEEN = "medals_seen_from_2026_11_25"
    }
}

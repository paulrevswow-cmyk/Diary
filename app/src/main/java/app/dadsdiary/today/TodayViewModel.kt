package app.dadsdiary.today

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.dadsdiary.AppScope
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.RoomDiaryStore
import app.dadsdiary.data.SwimStore
import app.dadsdiary.reminder.Reminders
import app.dadsdiary.swim.DaySwim
import app.dadsdiary.swim.SwimPrefs
import app.dadsdiary.swim.toDaySwims
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import app.dadsdiary.voice.AndroidSpeechEngine
import app.dadsdiary.voice.DictationSession
import app.dadsdiary.voice.DictationState
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(app: Application) : AndroidViewModel(app) {
    // AppScope, not viewModelScope: a save started as the screen closes must still finish.
    private val db = AppDatabase.get(app)
    private val editor = EntryEditor(AppScope, RoomDiaryStore(db), LocalDate.now())
    val state: StateFlow<EditorState> = editor.state

    init {
        // Once today's report is saved, the evening reminder (if it's showing) has done its job.
        viewModelScope.launch {
            state.collect { s ->
                if (s.status == SaveStatus.Saved && s.date == LocalDate.now() && s.text.isNotBlank()) {
                    Reminders.clear(getApplication())
                }
            }
        }
    }

    private val swimStore = SwimStore(db)
    val swimPrefs = SwimPrefs(app)

    /** The swim for the day being shown, if any. */
    val swim: StateFlow<DaySwim?> = state.map { it.date }.distinctUntilChanged()
        .flatMapLatest { date -> db.swimDao().observeOn(date.toString()).map { it.toDaySwims().firstOrNull() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun saveSwim(date: LocalDate, swim: DaySwim?) {
        AppScope.launch { swimStore.setDaySwim(date, swim) }
    }

    // Speech arrives on the main thread; each update replaces the entry text, which autosaves.
    private val dictation = DictationSession(AndroidSpeechEngine(app), viewModelScope, editor::onTextChange)
    val dictationState: StateFlow<DictationState> = dictation.state

    fun startDictation() {
        val s = state.value
        if (!s.loading) dictation.start(s.text)
    }
    fun stopDictation() = dictation.stop()
    fun clearDictationMessage() = dictation.clearError()

    /** Date that "today" was last time we looked; used to follow midnight. */
    private var knownToday: LocalDate = LocalDate.now()

    fun today(): LocalDate = LocalDate.now()

    fun onTextChange(text: String) = editor.onTextChange(text)
    fun open(date: LocalDate) {
        dictation.stop()
        val today = today()
        editor.open(if (date.isAfter(today)) today else date)
    }
    fun previousDay() = open(state.value.date.minusDays(1))
    fun nextDay() = open(state.value.date.plusDays(1))
    fun goToToday() = open(today())
    /** App going to the background or leaving the tab: stop the microphone and save. */
    fun onLeave() {
        dictation.stop()
        editor.flush()
    }

    /** When the screen comes back: re-read from the database, and if it was showing today and
     *  the date has changed since (app left open overnight), move on to the new today. */
    fun onResume() {
        val now = today()
        if (now != knownToday && state.value.date == knownToday) editor.open(now) else editor.reload()
        knownToday = now
    }

    override fun onCleared() {
        dictation.destroy()
        editor.flush()
    }
}

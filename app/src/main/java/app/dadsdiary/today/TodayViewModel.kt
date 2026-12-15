package app.dadsdiary.today

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import app.dadsdiary.AppScope
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.RoomDiaryStore
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

class TodayViewModel(app: Application) : AndroidViewModel(app) {
    // AppScope, not viewModelScope: a save started as the screen closes must still finish.
    private val editor = EntryEditor(AppScope, RoomDiaryStore(AppDatabase.get(app)), LocalDate.now())
    val state: StateFlow<EditorState> = editor.state

    /** Date that "today" was last time we looked; used to follow midnight. */
    private var knownToday: LocalDate = LocalDate.now()

    fun today(): LocalDate = LocalDate.now()

    fun onTextChange(text: String) = editor.onTextChange(text)
    fun open(date: LocalDate) {
        val today = today()
        editor.open(if (date.isAfter(today)) today else date)
    }
    fun previousDay() = open(state.value.date.minusDays(1))
    fun nextDay() = open(state.value.date.plusDays(1))
    fun goToToday() = open(today())
    fun flush() = editor.flush()

    /** When the screen comes back: re-read from the database, and if it was showing today and
     *  the date has changed since (app left open overnight), move on to the new today. */
    fun onResume() {
        val now = today()
        if (now != knownToday && state.value.date == knownToday) editor.open(now) else editor.reload()
        knownToday = now
    }

    override fun onCleared() {
        editor.flush()
    }
}

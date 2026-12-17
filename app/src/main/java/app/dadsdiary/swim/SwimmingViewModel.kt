package app.dadsdiary.swim

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.dadsdiary.AppScope
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.SwimStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class SwimmingViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val store = SwimStore(db)
    val prefs = SwimPrefs(app)

    /** Every day with a swim, newest first. Null until loaded. */
    val swims: StateFlow<List<DaySwim>?> = db.swimDao().observeAll()
        .map { it.toDaySwims() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _goals = kotlinx.coroutines.flow.MutableStateFlow(prefs.goals)
    val goals: StateFlow<SwimGoals> = _goals

    fun setGoals(goals: SwimGoals) {
        prefs.goals = goals
        _goals.value = goals
    }

    fun today(): LocalDate = LocalDate.now()

    fun swimOn(date: LocalDate): DaySwim? = swims.value?.firstOrNull { it.date == date }

    fun save(date: LocalDate, swim: DaySwim?) {
        AppScope.launch { store.setDaySwim(date, swim) }
    }
}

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import app.dadsdiary.data.Photo
import app.dadsdiary.photos.PhotoStore
import java.time.LocalDate
import app.dadsdiary.data.DayWeather
import app.dadsdiary.weather.WeatherKeeper
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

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

    private val weatherKeeper = WeatherKeeper.get(app)

    /** The weather filed for the day being shown (nothing if weather is turned off). */
    val weather: StateFlow<DayWeather?> = combine(state.map { it.date }.distinctUntilChanged(), weatherKeeper.enabled) { d, on -> d to on }
        .flatMapLatest { (date, on) -> if (on) db.weatherDao().observeOn(date.toString()) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        // Today always gets its weather; another day only once it has a report.
        viewModelScope.launch {
            state.map { it.date to (it.text.isNotBlank() && !it.loading) }.distinctUntilChanged().collect { (date, filed) ->
                if (date == LocalDate.now() || filed) weatherKeeper.refresh(date)
            }
        }
    }

    val photoStore = PhotoStore(app)

    /** Photos on the day being shown, oldest first. */
    val photos: StateFlow<List<Photo>> = state.map { it.date }.distinctUntilChanged()
        .flatMapLatest { date -> db.photoDao().observeOn(date.toString()) }
        // A photo whose picture didn't come back with a restore is left out.
        .map { list -> list.filter { photoStore.file(it).exists() } }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _photosAdding = MutableStateFlow(0)
    /** How many photos are still being copied in. */
    val photosAdding: StateFlow<Int> = _photosAdding.asStateFlow()

    private val _photoMessage = MutableStateFlow<String?>(null)
    val photoMessage: StateFlow<String?> = _photoMessage.asStateFlow()
    fun clearPhotoMessage() { _photoMessage.value = null }
    fun showPhotoMessage(text: String) { _photoMessage.value = text }

    /** Adds the pictures to [date]'s report; [afterwards] runs once they're in (to tidy a camera file). */
    fun addPhotos(date: LocalDate, uris: List<Uri>, afterwards: () -> Unit = {}) {
        if (uris.isEmpty()) return
        _photosAdding.update { it + uris.size }
        AppScope.launch {
            var failed = 0
            uris.forEach { uri ->
                if (!photoStore.add(date, uri)) failed++
                _photosAdding.update { it - 1 }
            }
            afterwards()
            if (failed > 0) {
                _photoMessage.value = if (failed == 1) "That photo couldn't be added." else "$failed photos couldn't be added."
            }
        }
    }

    fun deletePhoto(photo: Photo) {
        AppScope.launch { photoStore.delete(photo) }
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
    private val _filed = MutableStateFlow(0)
    /** Goes up by one each time Dad presses "Finished" on a report with words in it. */
    val filed: StateFlow<Int> = _filed.asStateFlow()

    /** Dad's "Finished" button: stop listening, save straight away, and stamp it. */
    fun finish() {
        dictation.stop()
        editor.flush()
        if (state.value.text.isNotBlank()) _filed.update { it + 1 }
    }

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
        // Back in the app: the day's forecast may be due an update.
        val s = state.value
        if (s.date == now || s.text.isNotBlank()) weatherKeeper.refresh(s.date)
    }

    override fun onCleared() {
        dictation.destroy()
        editor.flush()
    }
}

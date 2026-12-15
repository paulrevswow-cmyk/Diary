package app.dadsdiary.today

import app.dadsdiary.data.DiaryStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

enum class SaveStatus { Saved, Unsaved, Saving, Failed }

data class EditorState(
    val date: LocalDate,
    val text: String = "",
    val loading: Boolean = true,
    val status: SaveStatus = SaveStatus.Saved,
)

/**
 * Holds the text being written for one day and saves it automatically:
 * shortly after typing stops, before switching day, and whenever [flush] is called
 * (the screen calls it when the app goes into the background).
 *
 * Plain Kotlin, no Android, so it can be unit tested.
 */
class EntryEditor(
    private val scope: CoroutineScope,
    private val store: DiaryStore,
    startDate: LocalDate,
    private val debounceMillis: Long = 1_000,
) {
    private val _state = MutableStateFlow(EditorState(startDate))
    val state: StateFlow<EditorState> = _state.asStateFlow()

    // Serialises loads and saves so a day is never read while its save is still pending.
    private val mutex = Mutex()
    private var pendingSave: Job? = null

    // Text on screen that hasn't been written yet: the date it belongs to and the text.
    private var dirty: Pair<LocalDate, String>? = null

    init {
        open(startDate)
    }

    /** Shows [date]: saves the current day first if needed, then loads [date]. */
    fun open(date: LocalDate): Job {
        pendingSave?.cancel()
        _state.update { it.copy(date = date, loading = true) }
        return scope.launch {
            mutex.withLock {
                writeDirtyLocked()
                val text = try {
                    store.load(date)
                } catch (e: Exception) {
                    ""
                }
                // A newer open() may have happened while we were loading.
                if (_state.value.date == date) {
                    _state.update {
                        it.copy(text = text, loading = false, status = if (dirty == null) SaveStatus.Saved else it.status)
                    }
                }
            }
        }
    }

    /** Re-reads the current day from the database (after an import, for example). */
    fun reload(): Job = open(_state.value.date)

    fun onTextChange(text: String) {
        val s = _state.value
        if (s.loading || text == s.text) return
        dirty = s.date to text
        _state.update { it.copy(text = text, status = SaveStatus.Unsaved) }
        pendingSave?.cancel()
        pendingSave = scope.launch {
            delay(debounceMillis)
            mutex.withLock { writeDirtyLocked() }
        }
    }

    /** Saves straight away if anything is unsaved. */
    fun flush(): Job {
        pendingSave?.cancel()
        return scope.launch { mutex.withLock { writeDirtyLocked() } }
    }

    private suspend fun writeDirtyLocked() {
        val (date, text) = dirty ?: return
        setStatusFor(date, SaveStatus.Saving)
        try {
            store.save(date, text)
            // Only clear if nothing newer was typed while saving.
            if (dirty == date to text) {
                dirty = null
                setStatusFor(date, SaveStatus.Saved)
            }
        } catch (e: Exception) {
            setStatusFor(date, SaveStatus.Failed)
        }
    }

    private fun setStatusFor(date: LocalDate, status: SaveStatus) {
        _state.update { if (it.date == date) it.copy(status = status) else it }
    }
}

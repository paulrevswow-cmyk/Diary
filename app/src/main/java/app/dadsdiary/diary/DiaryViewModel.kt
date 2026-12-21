package app.dadsdiary.diary

import androidx.core.content.edit
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.SearchHit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import app.dadsdiary.weather.WeatherSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn

sealed interface SearchResults {
    /** Nothing typed: show the browse list. */
    data object None : SearchResults
    data object Searching : SearchResults
    data class Found(val words: List<String>, val hits: List<SearchHit>) : SearchResults
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class DiaryViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).diaryDao()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    fun setQuery(text: String) {
        _query.value = text
    }

    // Remembered between visits, like the text size.
    private val prefs = app.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
    private val _order = MutableStateFlow(
        FilesOrder.entries.firstOrNull { it.name == prefs.getString("files_order", null) } ?: FilesOrder.NewestFirst,
    )
    val order: StateFlow<FilesOrder> = _order.asStateFlow()

    fun setOrder(order: FilesOrder) {
        prefs.edit { putString("files_order", order.name) }
        _order.value = order
    }

    /** The browse list. Recomputed whenever entries change; "On this day" uses today's date. */
    val browse: StateFlow<BrowseList?> = run {
        val today = LocalDate.now()
        combine(dao.previews(), dao.onThisDay(today.toString().substring(5), today.toString()), _order) { all, otd, order ->
            buildBrowseList(all, otd, order)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val results: StateFlow<SearchResults> = _query
        .map { it.trim() }
        .distinctUntilChanged()
        .debounce { if (it.isEmpty()) 0L else 250L } // wait for a pause in typing
        .flatMapLatest { typed ->
            val match = SearchQuery.toFtsMatch(typed)
            if (match == null) {
                flowOf(SearchResults.None)
            } else {
                val words = SearchQuery.words(typed)
                combine<List<SearchHit>, FilesOrder, SearchResults>(hitsFor(match, words), _order) { hits, order ->
                    SearchResults.Found(words, if (order == FilesOrder.OldestFirst) hits.reversed() else hits)
                }
                    .onStart { emit(SearchResults.Searching) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResults.None)

    private val weatherDao = AppDatabase.get(app).weatherDao()

    /** Reports with every word; with weather words, also days whose weather fits (see WeatherHits). */
    private fun hitsFor(match: String, words: List<String>): Flow<List<SearchHit>> {
        val textHits = dao.search(match, SearchQuery.START, SearchQuery.END)
        if (words.none(WeatherSearch::isWeatherWord)) return textHits
        val others = SearchQuery.toFtsMatch(words.filterNot(WeatherSearch::isWeatherWord).joinToString(" "))
        val candidates = if (others == null) {
            dao.previews().map { list -> list.map { SearchHit(it.date, it.preview) } }
        } else {
            dao.search(others, SearchQuery.START, SearchQuery.END)
        }
        return combine(textHits, candidates, weatherDao.observeAll()) { t, c, w ->
            WeatherHits.merge(t, c, w.associateBy { it.date }, words)
        }.flowOn(Dispatchers.Default)
    }
}

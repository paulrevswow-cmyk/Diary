package app.dadsdiary.sayings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.dadsdiary.AppScope
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.Saying
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SayingsViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).sayingDao()

    val sayings: StateFlow<List<Saying>?> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Adds a new saying, or changes [id]'s text. Blank text is ignored. */
    fun save(id: Long?, text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        AppScope.launch {
            if (id == null) {
                dao.insert(Saying(text = t, position = dao.nextPosition(), createdAt = System.currentTimeMillis()))
            } else {
                dao.updateText(id, t)
            }
        }
    }

    fun delete(id: Long) {
        AppScope.launch { dao.delete(id) }
    }
}

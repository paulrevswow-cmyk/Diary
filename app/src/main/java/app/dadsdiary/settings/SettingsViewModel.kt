package app.dadsdiary.settings

import android.app.Application
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.BackupFile
import app.dadsdiary.data.exportBackup
import app.dadsdiary.export.DiaryWorkbook
import app.dadsdiary.export.XlsxWriter
import app.dadsdiary.golf.GolfPrefs
import app.dadsdiary.swim.SwimPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

sealed interface SettingsEvent {
    data class Share(val uri: Uri, val subject: String) : SettingsEvent
    data class Message(val text: String) : SettingsEvent
}

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    val settings = AppSettings.get(app)
    val swimPrefs = SwimPrefs(app)
    private val golfPrefs = GolfPrefs.get(app)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _event = MutableStateFlow<SettingsEvent?>(null)
    val event: StateFlow<SettingsEvent?> = _event.asStateFlow()
    fun eventHandled() { _event.value = null }

    private val _lastBackup = MutableStateFlow(settings.lastBackupMillis)
    val lastBackup: StateFlow<Long> = _lastBackup.asStateFlow()

    private fun markBackedUp() {
        settings.lastBackupMillis = System.currentTimeMillis()
        _lastBackup.value = settings.lastBackupMillis
    }

    fun backupFileName() = "mission-log-backup-${LocalDate.now()}.json"

    /** Writes an Excel copy of everything and asks to share it (email, WhatsApp, Drive…). */
    fun sendExcel() = work {
        val app = getApplication<Application>()
        val file = withContext(Dispatchers.IO) {
            val dir = File(app.cacheDir, "exports").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() } // only keep the latest
            val f = File(dir, "Mission-Log-${LocalDate.now()}.xlsx")
            f.outputStream().use { XlsxWriter.write(DiaryWorkbook.sheets(db.exportBackup(handicap = golfPrefs.handicap.value)), it) }
            f
        }
        markBackedUp()
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.files", file)
        SettingsEvent.Share(uri, "Mission Log files up to ${LocalDate.now()}")
    }

    /** Writes a backup file (the app's own format, which "Restore" loads back) to where Dad chose. */
    fun saveBackup(uri: Uri) = work {
        val app = getApplication<Application>()
        val summary = withContext(Dispatchers.IO) {
            val data = db.exportBackup(handicap = golfPrefs.handicap.value)
            app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(BackupFile.encode(data).toByteArray()) }
                ?: throw IllegalStateException("Couldn't open the file to write")
            val rounds = data.golf?.rounds?.size ?: 0
            "${data.diary.size} reports, ${data.swims.size} swims, ${data.sayings.size} sayings and $rounds golf round${if (rounds == 1) "" else "s"}"
        }
        markBackedUp()
        SettingsEvent.Message("Secret backup saved: $summary.")
    }

    private fun work(block: suspend () -> SettingsEvent) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            _event.value = try {
                block()
            } catch (e: Exception) {
                SettingsEvent.Message("Sorry, that didn't work. Please try again.")
            }
            _busy.value = false
        }
    }
}

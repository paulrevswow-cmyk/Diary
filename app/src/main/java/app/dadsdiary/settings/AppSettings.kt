package app.dadsdiary.settings

import androidx.core.content.edit
import app.dadsdiary.reminder.ReminderTime
import java.time.LocalTime
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TextSize(val label: String, val scale: Float) {
    Normal("Normal", 1.0f),
    Large("Large", 1.15f),
    ExtraLarge("Extra large", 1.3f),
}

/** Dark is the original look; Bright is easier to read in sunshine. */
enum class Look(val label: String) {
    Dark("Dark"),
    Bright("Bright"),
    Phone("Match phone"),
}

/** App-wide settings kept between visits. */
class AppSettings private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _textSize = MutableStateFlow(TextSize.entries.getOrElse(prefs.getInt("text_size", 0)) { TextSize.Normal })
    val textSize: StateFlow<TextSize> = _textSize.asStateFlow()

    fun setTextSize(size: TextSize) {
        prefs.edit { putInt("text_size", size.ordinal) }
        _textSize.value = size
    }

    private val _look = MutableStateFlow(Look.entries.getOrElse(prefs.getInt("look", 0)) { Look.Dark })
    val look: StateFlow<Look> = _look.asStateFlow()

    fun setLook(look: Look) {
        prefs.edit { putInt("look", look.ordinal) }
        _look.value = look
    }

    private val _reminderOn = MutableStateFlow(prefs.getBoolean("reminder_on", false))
    /** The evening "today's report is due" reminder. */
    val reminderOn: StateFlow<Boolean> = _reminderOn.asStateFlow()

    private val _reminderTime = MutableStateFlow(
        ReminderTime.fromMinutes(prefs.getInt("reminder_minutes", ReminderTime.toMinutes(ReminderTime.DEFAULT))),
    )
    val reminderTime: StateFlow<LocalTime> = _reminderTime.asStateFlow()

    fun setReminder(on: Boolean, time: LocalTime = _reminderTime.value) {
        prefs.edit { putBoolean("reminder_on", on).putInt("reminder_minutes", ReminderTime.toMinutes(time)) }
        _reminderOn.value = on
        _reminderTime.value = time
    }

    private val _soundEffects = MutableStateFlow(prefs.getBoolean("sound_effects", false))
    /** Stamps, fanfares and ricochets: off until he turns them on. */
    val soundEffects: StateFlow<Boolean> = _soundEffects.asStateFlow()

    fun setSoundEffects(on: Boolean) {
        prefs.edit { putBoolean("sound_effects", on) }
        _soundEffects.value = on
    }

    /** When a backup file was last saved or the diary last sent (epoch millis), or 0. */
    var lastBackupMillis: Long
        get() = prefs.getLong("last_backup", 0)
        set(value) = prefs.edit { putLong("last_backup", value) }

    companion object {
        @Volatile private var instance: AppSettings? = null
        fun get(context: Context): AppSettings =
            instance ?: synchronized(this) { instance ?: AppSettings(context.applicationContext).also { instance = it } }
    }
}

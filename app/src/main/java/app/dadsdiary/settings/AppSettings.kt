package app.dadsdiary.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TextSize(val label: String, val scale: Float) {
    Normal("Normal", 1.0f),
    Large("Large", 1.15f),
    ExtraLarge("Extra large", 1.3f),
}

/** App-wide settings kept between visits. */
class AppSettings private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _textSize = MutableStateFlow(TextSize.entries.getOrElse(prefs.getInt("text_size", 0)) { TextSize.Normal })
    val textSize: StateFlow<TextSize> = _textSize.asStateFlow()

    fun setTextSize(size: TextSize) {
        prefs.edit().putInt("text_size", size.ordinal).apply()
        _textSize.value = size
    }

    private val _reminderOn = MutableStateFlow(prefs.getBoolean("reminder_on", false))
    /** The evening "today's report is due" reminder. */
    val reminderOn: StateFlow<Boolean> = _reminderOn.asStateFlow()

    private val _reminderTime = MutableStateFlow(
        app.dadsdiary.reminder.ReminderTime.fromMinutes(prefs.getInt("reminder_minutes", app.dadsdiary.reminder.ReminderTime.toMinutes(app.dadsdiary.reminder.ReminderTime.DEFAULT))),
    )
    val reminderTime: StateFlow<java.time.LocalTime> = _reminderTime.asStateFlow()

    fun setReminder(on: Boolean, time: java.time.LocalTime = _reminderTime.value) {
        prefs.edit().putBoolean("reminder_on", on).putInt("reminder_minutes", app.dadsdiary.reminder.ReminderTime.toMinutes(time)).apply()
        _reminderOn.value = on
        _reminderTime.value = time
    }

    /** When a backup file was last saved or the diary last sent (epoch millis), or 0. */
    var lastBackupMillis: Long
        get() = prefs.getLong("last_backup", 0)
        set(value) = prefs.edit().putLong("last_backup", value).apply()

    companion object {
        @Volatile private var instance: AppSettings? = null
        fun get(context: Context): AppSettings =
            instance ?: synchronized(this) { instance ?: AppSettings(context.applicationContext).also { instance = it } }
    }
}

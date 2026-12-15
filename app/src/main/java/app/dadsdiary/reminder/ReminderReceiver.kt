package app.dadsdiary.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.dadsdiary.AppScope
import app.dadsdiary.data.AppDatabase
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Wakes for the daily alarm, and after a restart, an app update or a change of clock or time zone
 * (when Android forgets alarms or their times move) to set the next one.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        if (intent.action != Reminders.ACTION_REMIND) {
            Reminders.schedule(app)
            return
        }
        val done = goAsync()
        AppScope.launch {
            try {
                val written = AppDatabase.get(app).diaryDao().getByDate(LocalDate.now().toString())?.text?.isNotBlank() == true
                if (!written) Reminders.show(app)
            } finally {
                Reminders.schedule(app)
                done.finish()
            }
        }
    }
}

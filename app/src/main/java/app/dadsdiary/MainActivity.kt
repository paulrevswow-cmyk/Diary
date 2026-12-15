package app.dadsdiary

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsdiary.reminder.Reminders
import app.dadsdiary.settings.AppSettings
import app.dadsdiary.ui.DiaryApp
import app.dadsdiary.ui.theme.DiaryTheme

class MainActivity : ComponentActivity() {
    /** Goes up by one each time the reminder notification is tapped: DiaryApp then shows today's report. */
    private val openReport = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Always light icons on the dark theme, whatever the phone's own dark-mode setting.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val settings = AppSettings.get(this)
        if (savedInstanceState == null) takeReminderTap(intent)
        // Puts the reminder back if Android has dropped it (for example after "Force stop").
        Reminders.schedule(this)
        setContent {
            val textSize by settings.textSize.collectAsStateWithLifecycle()
            DiaryTheme(textScale = textSize.scale) { DiaryApp(openReport = openReport.intValue) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeReminderTap(intent)
    }

    private fun takeReminderTap(intent: Intent?) {
        if (intent?.getBooleanExtra(Reminders.EXTRA_OPEN_REPORT, false) == true) {
            intent.removeExtra(Reminders.EXTRA_OPEN_REPORT)
            openReport.intValue++
        }
    }
}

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
import app.dadsdiary.settings.Look
import app.dadsdiary.ui.OpeningTitles
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import app.dadsdiary.ui.DiaryApp
import app.dadsdiary.ui.theme.DiaryTheme

class MainActivity : ComponentActivity() {
    /** Goes up by one each time the reminder notification is tapped: DiaryApp then shows today's report. */
    private val openReport = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        systemBars(bright = false)
        val settings = AppSettings.get(this)
        if (savedInstanceState == null) takeReminderTap(intent)
        // Puts the reminder back if Android has dropped it (for example after "Force stop").
        Reminders.schedule(this)
        setContent {
            val textSize by settings.textSize.collectAsStateWithLifecycle()
            val look by settings.look.collectAsStateWithLifecycle()
            val bright = when (look) {
                Look.Dark -> false
                Look.Bright -> true
                Look.Phone -> !isSystemInDarkTheme()
            }
            LaunchedEffect(bright) { systemBars(bright) }
            DiaryTheme(textScale = textSize.scale, bright = bright) {
                OpeningTitles { DiaryApp(openReport = openReport.intValue) }
            }
        }
    }

    /** Status and navigation bar icons that show up on the app's own background, whatever the phone's setting. */
    private fun systemBars(bright: Boolean) {
        val clear = android.graphics.Color.TRANSPARENT
        val style = if (bright) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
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

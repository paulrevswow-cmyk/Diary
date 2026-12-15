package app.dadsdiary

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsdiary.settings.AppSettings
import app.dadsdiary.ui.DiaryApp
import app.dadsdiary.ui.theme.DiaryTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Always light icons on the dark theme, whatever the phone's own dark-mode setting.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val settings = AppSettings.get(this)
        setContent {
            val textSize by settings.textSize.collectAsStateWithLifecycle()
            DiaryTheme(textScale = textSize.scale) { DiaryApp() }
        }
    }
}

package app.dadsdiary.screens

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dadsdiary.MainActivity
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.BackupFile
import app.dadsdiary.data.replaceAllWith
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Renders the real screens with made-up data, for looking at layout without a phone.
 * Skipped unless run with -Pscreenshots: ./gradlew testDebugUnitTest -Pscreenshots --tests '*ScreenshotTest*'
 * Images go to app/build/screenshots/.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        assumeTrue(System.getProperty("screenshots") == "true")
        val today = LocalDate.now()
        val db = AppDatabase.get(ApplicationProvider.getApplicationContext())
        runBlocking {
            db.replaceAllWith(
                BackupFile(
                    format = BackupFile.FORMAT, version = 1,
                    diary = (0L until 400L).map { i ->
                        val d = today.minusDays(i * 3 + 1)
                        BackupFile.DiaryItem(d.toString(), "Up early / Work till 11ish / Home, cheese on toast and a shower / Played golf with Dave at the club, lost 3 balls / Tea / Pint in the Wellington with Ross (entry $i)")
                    },
                    swims = (0L until 300L).map { i ->
                        val d = today.minusDays(i * 4 + 2)
                        BackupFile.SwimItem(d.toString(), (20 + (i % 40).toInt()) * 25, 20 + (i % 40).toInt(), 25)
                    },
                    sayings = listOf(BackupFile.SayingItem("Close the car door before you drive off")),
                ),
            )
        }
        ApplicationProvider.getApplicationContext<android.app.Application>()
            .getSharedPreferences("app", 0).edit().putBoolean("set_up_done", true).commit()
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test
    fun screens() {
        compose.mainClock.advanceTimeBy(2_000)
        shot("1-today")
        compose.onNodeWithText("Files").performClick()
        shot("2-diary")
        compose.onNodeWithText("Search the files").performClick()
        compose.onNodeWithText("Search the files").performTextInput("golf dave")
        compose.mainClock.advanceTimeBy(1_000)
        shot("3-search")
        compose.onNodeWithText("Training").performClick()
        shot("4-swimming")
        compose.onNodeWithText("  Log a swim mission").performClick()
        shot("5-swim-dialog")
    }

    @Test
    fun filesAndQBranch() {
        compose.mainClock.advanceTimeBy(2_000)
        compose.onNodeWithText("Files").performClick()
        compose.onNodeWithText("Oldest first").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        shot("6-files-oldest-first")
        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("Q Branch: settings and backup").performClick()
        shot("7-q-branch")
    }
}

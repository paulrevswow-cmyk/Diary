package app.dadsdiary.screens

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dadsdiary.ui.ChristmasCard
import app.dadsdiary.ui.theme.DiaryTheme
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** HQ's Christmas card, which only shows from Christmas Eve to Boxing Day, drawn on its own. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ChristmasScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setUp() = assumeTrue(System.getProperty("screenshots") == "true")

    @Test
    fun christmasCard() {
        compose.setContent { DiaryTheme { ChristmasCard(onDismiss = {}) } }
        compose.mainClock.advanceTimeBy(3_000)
        captureScreenRoboImage("build/screenshots/normal-15-christmas-card.png")
    }
}

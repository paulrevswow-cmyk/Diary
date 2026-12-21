package app.dadsdiary.today

import android.app.Activity
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsdiary.MainActivity
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.ui.WhatsNew
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Typing a report with the phone's keyboard up: the words must stay in view, above the keyboard,
 * with room to read them. (They were once squeezed out of sight.)
 */
@RunWith(AndroidJUnit4::class)
class TypingTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private var scenario: ActivityScenario<MainActivity>? = null
    private var keyboards = ""

    @Before
    fun setUp() {
        AppDatabase.get(context).clearAllTables()
        // Straight to the Report tab: set up, and no pop-ups in the way.
        val y = LocalDate.now().year
        context.getSharedPreferences("app", 0).edit()
            .putBoolean("set_up_done", true)
            .putInt("whats_new_seen", WhatsNew.VERSION)
            .putBoolean("christmas_card_$y", true)
            .putBoolean("debrief_seen_$y", true)
            .putBoolean("debrief_seen_${y - 1}", true)
            .commit()
        // Show the on-screen keyboard even if the emulator has a hardware one.
        shell("settings put secure show_ime_with_hard_keyboard 1")
        keyboards = "keyboards [${shell("ime list -s").trim()}], default [${shell("settings get secure default_input_method").trim()}], " +
            "with hardware keyboard [${shell("settings get secure show_ime_with_hard_keyboard").trim()}]"
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        scenario?.close()
        AppDatabase.get(context).clearAllTables()
    }

    /** Runs a shell command on the device and waits for it to finish. */
    private fun shell(command: String): String {
        val pipe = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pipe).use { it.readBytes().decodeToString() }
    }

    private fun activity(): Activity {
        var a: Activity? = null
        scenario!!.onActivity { a = it }
        return a!!
    }

    /** The keyboard's top edge in window pixels, or null while it's hidden. */
    private fun keyboardTop(): Int? {
        var top: Int? = null
        scenario!!.onActivity { a ->
            val root = a.window.decorView
            val insets = ViewCompat.getRootWindowInsets(root) ?: return@onActivity
            if (insets.isVisible(WindowInsetsCompat.Type.ime())) top = root.height - insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
        }
        return top
    }

    @Test
    fun finishedFilesTheReportAndPutsTheKeyboardAway() {
        startTyping("Swim at six / Pint at the Wellington")
        compose.onNodeWithText("Finished: file the report").performClick()
        compose.waitUntil("the keyboard to go away", 15_000) { keyboardTop() == null }
        compose.waitUntil("Report filed to show", 10_000) {
            compose.onAllNodesWithText("Report filed").fetchSemanticsNodes().isNotEmpty()
        }
        // Saved for real, and the rest of the page is back.
        val saved = runBlocking { AppDatabase.get(context).diaryDao().getByDate(LocalDate.now().toString())?.text }
        assertEquals("Swim at six / Pint at the Wellington", saved)
        compose.onNodeWithText("Report in").assertIsDisplayed()
        compose.onAllNodesWithText("Finished: file the report").assertCountEquals(0)
    }

    /** Taps into today's report, gets the keyboard up and types [words]. */
    private fun startTyping(words: String) {
        compose.waitUntil("the report's typing box to appear", 15_000) {
            compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
        }
        val field = compose.onNode(hasSetTextAction())
        field.performClick()
        val opened = runCatching { compose.waitUntil(5_000) { keyboardTop() != null } }.isSuccess
        if (!opened) {
            // Some emulators ignore the tap; ask for the keyboard directly, as the box is focused.
            scenario!!.onActivity { a ->
                WindowCompat.getInsetsController(a.window, a.window.decorView).show(WindowInsetsCompat.Type.ime())
            }
        }
        runCatching { compose.waitUntil(15_000) { keyboardTop() != null } }
            .onFailure { throw AssertionError("The on-screen keyboard never opened: $keyboards", it) }
        field.performTextInput(words)
        compose.waitForIdle()
    }

    @Test
    fun theWordsStayInViewWhileTyping() {
        startTyping("Golf with Dave, lost 3 balls / Pint in the Wellington")
        compose.waitForIdle()
        Thread.sleep(500) // let the page settle around the keyboard
        compose.waitForIdle()

        val density = activity().resources.displayMetrics.density
        val box = compose.onNode(hasSetTextAction()).fetchSemanticsNode().boundsInWindow
        val keyboard = keyboardTop()!!
        val heightDp = box.height / density
        println("TypingTest: typing area ${heightDp}dp tall, ${box.top}..${box.bottom}px; keyboard from ${keyboard}px")
        assertTrue("typing area too small: ${heightDp}dp", heightDp >= 120f)
        assertTrue("typing area runs under the keyboard: ${box.bottom} > $keyboard", box.bottom <= keyboard + 1)
        val finished = compose.onNodeWithText("Finished: file the report").fetchSemanticsNode().boundsInWindow
        assertTrue("Finished button hidden by the keyboard: ${finished.bottom} > $keyboard", finished.bottom <= keyboard + 1)
    }
}

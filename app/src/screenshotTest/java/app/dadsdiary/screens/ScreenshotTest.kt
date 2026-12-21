package app.dadsdiary.screens

import app.dadsdiary.settings.Look
import app.dadsdiary.swim.SwimGoals
import app.dadsdiary.swim.SwimPrefs
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasSetTextAction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dadsdiary.MainActivity
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.BackupFile
import app.dadsdiary.data.Photo
import app.dadsdiary.agent.AgentFiles
import app.dadsdiary.agent.QuizMaker
import app.dadsdiary.data.replaceAllWith
import app.dadsdiary.golf.GolfPrefs
import app.dadsdiary.golf.Place
import app.dadsdiary.settings.AppSettings
import app.dadsdiary.settings.TextSize
import com.github.takahirom.roborazzi.captureScreenRoboImage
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
 * Renders the real screens with made-up data, for looking at layout without a phone: every screen,
 * at each text size.
 * Skipped unless run with -Pscreenshots: ./gradlew testDebugUnitTest -Pscreenshots --tests '*ScreenshotTest*'
 * Images go to app/build/screenshots/.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Before
    fun setUp() {
        assumeTrue(System.getProperty("screenshots") == "true")
        val today = LocalDate.now()
        val pars = listOf(4, 4, 3, 5, 4, 4, 3, 4, 5, 4, 3, 4, 5, 4, 4, 3, 5, 4)
        runBlocking {
            AppDatabase.get(app).replaceAllWith(
                BackupFile(
                    format = BackupFile.FORMAT, version = BackupFile.VERSION,
                    diary = (0L until 400L).map { i ->
                        val d = today.minusDays(i * 3 + 1)
                        BackupFile.DiaryItem(d.toString(), "Up early / Work till 11ish / Home, cheese on toast and a shower / Played golf with Dave at the club, lost 3 balls / Tea / Pint in the Wellington with Ross (entry $i)")
                    },
                    swims = (0L until 300L).map { i ->
                        val d = today.minusDays(i * 4 + 2)
                        BackupFile.SwimItem(d.toString(), (20 + (i % 40).toInt()) * 25, 20 + (i % 40).toInt(), 25)
                    },
                    pubs = listOf("old-monkey", "ape-and-apple", "abbey", "bay-horse", "bird-in-hand", "atherton-arms", "ashley-brook")
                        .mapIndexed { i, key ->
                            BackupFile.PubVisitItem(
                                key, key.replace('-', ' '), today.minusDays(40L - i * 5).toString(),
                                rating = listOf(4, 5, null, 3, null, 2, null)[i],
                                note = if (key == "ape-and-apple") "Best Bitter in Bolton" else null,
                            )
                        },
                    // Weather on the last 60 reports, a different sky each time.
                    weather = (0L until 60L).map { i ->
                        val d = today.minusDays(i * 3 + 1)
                        val code = listOf(61, 3, 0, 80, 2, 45, 71, 95, 53, 1)[(i % 10).toInt()]
                        BackupFile.WeatherItem(d.toString(), code, 8.0 + (i % 7), 2.0 + (i % 5))
                    } + BackupFile.WeatherItem(today.toString(), 2, 9.0, 4.0),
                    sayings = listOf(
                        BackupFile.SayingItem("Close the car door before you drive off"),
                        BackupFile.SayingItem("Never trust a man with two first names"),
                    ),
                    golf = BackupFile.GolfSection(
                        handicap = 18.4,
                        courses = listOf(
                            BackupFile.CourseItem(
                                "c1", "Heaton Park Golf Centre", lat = 53.536, lon = -2.252, town = "Prestwich", holes = 18, par = 70,
                                courseRating = 69.1, slope = 121, website = "https://example.com", phone = "0161 000 0000",
                                myRating = 8, playedBefore = true, holePars = pars,
                            ),
                            BackupFile.CourseItem("c2", "Worsley Golf Club", lat = 53.503, lon = -2.383, town = "Eccles", holes = 18, par = 71, privateClub = true),
                            BackupFile.CourseItem("c3", "Didsbury Golf Club", lat = 53.405, lon = -2.231, town = "Didsbury", holes = 18),
                            BackupFile.CourseItem("c4", "Chorlton-cum-Hardy Golf Club", lat = 53.425, lon = -2.278, holes = 18, par = 69),
                        ),
                        rounds = listOf(
                            BackupFile.RoundItem("c1", today.minusDays(20).toString(), 92, 18.4),
                            BackupFile.RoundItem("c1", today.minusDays(5).toString(), 88, 18.4, holeScores = pars.map { it + 1 }),
                            BackupFile.RoundItem(
                                "c1", today.minusDays(12).toString(), 87, 18.4,
                                holeScores = pars.mapIndexed { i, p -> p + listOf(0, 1, 2, 0, 1)[i % 5] },
                            ),
                        ),
                    ),
                ),
            )
        }
        app.getSharedPreferences("app", 0).edit().putBoolean("set_up_done", true).commit()
        // Two photos on yesterday's report: a drawn sunset and a green.
        val photoDir = java.io.File(app.filesDir, "photos").apply { mkdirs() }
        listOf("sunset" to 0xFFE8A33D.toInt(), "green" to 0xFF3F7D3A.toInt()).forEachIndexed { i, (name, ground) ->
            val bmp = android.graphics.Bitmap.createBitmap(800, 600, android.graphics.Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(bmp).apply {
                drawColor(0xFF6FA8DC.toInt())
                val paint = android.graphics.Paint().apply { color = 0xFFFFE08A.toInt() }
                drawCircle(560f, 220f, 90f, paint)
                paint.color = ground
                drawRect(0f, 380f, 800f, 600f, paint)
            }
            java.io.File(photoDir, "$name.jpg").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
            runBlocking {
                AppDatabase.get(app).photoDao().insert(
                    Photo(date = LocalDate.now().minusDays(1).toString(), file = "$name.jpg", addedAt = i.toLong()),
                )
            }
        }
        SwimPrefs(app).goals = SwimGoals(week = 2000, month = 8000, year = 100_000)
        app.getSharedPreferences("agent", 0).edit().putString("codename", "VELVET KIPPER").commit()
        // No end-of-year or Christmas pop-ups, whatever the date the screenshots are taken on.
        app.getSharedPreferences("app", 0).edit().apply {
            val y = LocalDate.now().year
            listOf("debrief_seen_$y", "debrief_seen_${y - 1}", "christmas_card_$y").forEach { putBoolean(it, true) }
        }.commit()
        GolfPrefs.get(app).apply {
            lastPlace = Place(53.4808, -2.2426) // central Manchester
            lastPlaceAt = System.currentTimeMillis() - 2 * 3_600_000L
        }
    }

    private val problems = sortedSetOf<String>()

    private fun shot(name: String) {
        compose.waitForIdle()
        captureScreenRoboImage("build/screenshots/$name.png")
        checkForScreenReader(name.substringAfter('-'))
    }

    /**
     * What TalkBack would trip over: something tappable with nothing to read aloud, or a tap
     * target under 48dp (Android's minimum for a finger). Written to build/screenshots/a11y.txt.
     */
    private fun checkForScreenReader(screen: String) {
        val density = app.resources.displayMetrics.density
        compose.onAllNodes(androidx.compose.ui.test.hasClickAction(), useUnmergedTree = false)
            .fetchSemanticsNodes().forEach { node ->
                val c = node.config
                val words = (c.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                    c.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                    listOfNotNull(c.getOrNull(SemanticsProperties.EditableText)?.text)).joinToString(" ").trim()
                val w = node.boundsInRoot.width / density
                val h = node.boundsInRoot.height / density
                if (words.isEmpty()) problems += "$screen: tappable with no label, at ${node.boundsInRoot}"
                // Ignore items cut off at the screen edge: they're partly scrolled out of view.
                if ((w < 47.5f || h < 47.5f) && node.boundsInRoot.top > 0f && w > 1f && h > 1f) {
                    val size = "%.0f×%.0fdp".format(w, h)
                    problems += "$screen: small tap target $size \"${words.take(40)}\""
                }
            }
    }

    private fun tap(text: String) = compose.onAllNodesWithText(text).onFirst().performClick()

    /** The database loads off the main thread, which the test clock doesn't wait for. */
    private fun waitFor(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun scrollTo(inList: String, target: String) =
        compose.onNode(hasScrollAction() and hasAnyDescendant(hasText(inList, substring = true)))
            .performScrollToNode(hasText(target, substring = true))

    @Test
    fun everyScreenAtEachTextSize() {
        compose.mainClock.advanceTimeBy(2_000)
        // The medals the test files earn are announced first; once seen, they stay out of the way.
        waitFor("Carry on")
        shot("normal-00-medals-awarded")
        tap("Carry on")
        TextSize.entries.forEach { size ->
            compose.runOnUiThread { AppSettings.get(app).setTextSize(size) }
            walk(size.name.lowercase())
        }
        // Bright mode, at normal text size.
        compose.runOnUiThread {
            AppSettings.get(app).setTextSize(TextSize.Normal)
            AppSettings.get(app).setLook(Look.Bright)
        }
        walk("bright")
        java.io.File("build/screenshots/a11y.txt").writeText(problems.joinToString("\n", postfix = "\n"))
    }

    private fun walk(size: String) {
        tap("Report")
        shot("$size-01-report")
        // Writing a report, then the Finished button. (No on-screen keyboard here, so this is
        // the box selected with the keyboard put away.) Cleared again afterwards.
        val box = compose.onNode(hasSetTextAction())
        box.performClick()
        box.performTextInput("Lunch at the Ape and Apple / Swim at six")
        shot("$size-01a-writing")
        tap("Finished: file the report")
        compose.mainClock.advanceTimeBy(500)
        waitFor("Report filed")
        shot("$size-01a2-filed")
        box.performTextReplacement("")
        if (compose.onAllNodesWithText("Finished: file the report").fetchSemanticsNodes().isNotEmpty()) {
            tap("Finished: file the report")
        }
        waitFor("No report filed")
        compose.mainClock.advanceTimeBy(5_000)
        compose.onNodeWithContentDescription("Previous day").performClick()
        waitFor("Up early")
        shot("$size-01b-report-filed")
        compose.onNodeWithContentDescription("Photo 1 of 2").performClick()
        shot("$size-01c-photo")
        compose.onNodeWithContentDescription("Close").performClick()
        tap("Today's report")

        tap("Files")
        compose.mainClock.advanceTimeBy(1_000)
        shot("$size-02-files")
        tap("Oldest first")
        compose.mainClock.advanceTimeBy(1_000)
        shot("$size-03-files-oldest-first")
        tap("Newest first")
        compose.onNodeWithText("Search the files").performClick()
        compose.onNodeWithText("Search the files").performTextInput("golf dave")
        compose.mainClock.advanceTimeBy(1_000)
        shot("$size-04-search")
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("Search the files").performTextInput("rain")
        compose.mainClock.advanceTimeBy(1_000)
        waitFor("found for")
        shot("$size-04b-search-weather")
        compose.onNodeWithContentDescription("Clear search").performClick()

        compose.onNodeWithContentDescription("More options").performClick()
        tap("The Ste P dossier")
        shot("$size-05-sayings")
        compose.onNodeWithContentDescription("Back").performClick()

        compose.onNodeWithContentDescription("More options").performClick()
        tap("Commendations: your medals")
        waitFor("MEDALS EARNED")
        shot("$size-05b-medals")
        compose.onNodeWithContentDescription("Licence to Swim", substring = true).performClick()
        shot("$size-05d-medal-details")
        tap("Close")
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Holts pubs"))
        shot("$size-05c-medals-lower")
        compose.onNodeWithContentDescription("Back").performClick()

        compose.onNodeWithContentDescription("More options").performClick()
        tap("Agent ID card")
        waitFor("GOLF ROUNDS")
        shot("$size-05e-id-card")
        compose.onNodeWithText("  Add your photo").performScrollTo()
        shot("$size-05f-id-card-lower")
        tap("  Add your photo")
        shot("$size-05f2-id-card-add-photo")
        tap("Cancel")
        compose.onNodeWithContentDescription("Back").performClick()

        compose.onNodeWithContentDescription("More options").performClick()
        tap("Mission debrief: your year")
        waitFor("TOP SECRET")
        compose.mainClock.advanceTimeBy(1_000)
        shot("$size-05g-debrief")
        compose.onNodeWithText("LICENCE RENEWED", substring = true).performScrollTo()
        shot("$size-05h-debrief-end")
        compose.onNodeWithContentDescription("Back").performClick()

        // A fresh quiz each pass: forget last pass's score.
        app.getSharedPreferences("quiz", 0).edit().clear().commit()
        val quiz = runBlocking { QuizMaker.make(AgentFiles.load(app), LocalDate.now()) }!!
        compose.onNodeWithContentDescription("More options").performClick()
        tap("Q's quiz")
        waitFor("Start the quiz")
        shot("$size-05i-quiz")
        tap("Start the quiz")
        quiz.forEachIndexed { i, q ->
            if (i == 0) shot("$size-05j-quiz-question")
            // Gets the first one wrong, for the picture; the rest right.
            val pick = if (i == 0) (q.answer + 1) % q.choices.size else q.answer
            compose.onAllNodesWithText(q.choices[pick]).onFirst().performScrollTo().performClick()
            if (i == 0) {
                compose.onNodeWithText("Not quite.").performScrollTo()
                shot("$size-05k-quiz-answered")
            }
            compose.onAllNodesWithText(if (i == quiz.lastIndex) "See your score" else "Next question").onFirst().performScrollTo().performClick()
        }
        waitFor("THIS WEEK'S SCORE")
        shot("$size-05l-quiz-score")
        compose.onNodeWithContentDescription("Back").performClick()

        compose.onNodeWithContentDescription("More options").performClick()
        tap("Q Branch: settings and backup")
        shot("$size-06-q-branch")
        scrollTo("Text size", "Weather data by Open-Meteo")
        shot("$size-06b-q-branch-weather")
        scrollTo("Text size", "Safeguarding the files")
        shot("$size-07-q-branch-lower")
        compose.onNodeWithContentDescription("Back").performClick()

        tap("Training")
        // Back to the top: the list remembers where it was scrolled to on the last pass.
        compose.waitUntil(10_000) { compose.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(0)
        waitFor("THIS WEEK")
        shot("$size-08-training")
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Change goals"))
        shot("$size-08b-training-goals")
        tap("Change goals")
        shot("$size-08c-goals-dialog")
        tap("Cancel")
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Show the route"))
        tap("Show the route")
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("THE LONG SWIM"))
        shot("$size-08d-journey")
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("You are here", substring = true))
        shot("$size-08e-journey-route")
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Hide the route"))
        tap("Hide the route")
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("  Log a swim mission"))
        tap("  Log a swim mission")
        shot("$size-09-swim-dialog")
        tap("Cancel")

        tap("Golf")
        waitFor("Heaton Park Golf Centre")
        shot("$size-10-golf")
        tap("Heaton Park Golf Centre")
        shot("$size-11-course")
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Hole by hole"))
        shot("$size-11b-course-holes")
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Log a total score"))
        shot("$size-12-course-lower")
        compose.onNodeWithContentDescription("Back").performClick()

        tap("SOS")
        waitFor("Old Monkey")
        shot("$size-13-sos")
        compose.onNodeWithText("Open your pub passport").performScrollTo()
        shot("$size-13b-sos-lower")
        tap("Open your pub passport")
        waitFor("HOLTS PUBS VISITED")
        shot("$size-14-passport")
        val stamp = androidx.compose.ui.test.hasContentDescription(", stamped ", substring = true)
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(stamp)
        compose.onAllNodes(stamp).onFirst().performClick()
        shot("$size-14d-verdict")
        tap("Cancel")
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Your top pubs"))
        shot("$size-14c-top-pubs")
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(0)
        tap("  See them on a map")
        compose.mainClock.advanceTimeBy(1_000)
        shot("$size-14b-pub-map")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("Back").performClick()

        // Pulling the SOS page down checks the location again. Location isn't allowed here, so
        // the pull should ask for it.
        waitFor("Nearest Joseph Holt pub")
        val shadow = org.robolectric.Shadows.shadowOf(compose.activity)
        val before = shadow.lastRequestedPermission
        compose.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeDown(durationMillis = 400) }
        compose.waitForIdle()
        val asked = shadow.lastRequestedPermission
        check(asked != null && asked !== before && "android.permission.ACCESS_FINE_LOCATION" in asked.requestedPermissions) {
            "Pulling down didn't ask for location"
        }
    }
}

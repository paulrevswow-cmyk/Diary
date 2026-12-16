package app.dadsdiary.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

/** Short and gentle: enough to show where a page came from, never enough to wait for. */
object Transitions {
    /** Opening a page (Q Branch, a course): it slides in a little from the right. */
    val open: ContentTransform =
        (slideInHorizontally(tween(220)) { it / 6 } + fadeIn(tween(220))) togetherWith fadeOut(tween(120))

    /** Going back: the page slides away to the right. */
    val back: ContentTransform =
        fadeIn(tween(220)) togetherWith (slideOutHorizontally(tween(180)) { it / 6 } + fadeOut(tween(150)))

    /** Changing tab: a quick fade. */
    val tab: ContentTransform = fadeIn(tween(150)) togetherWith fadeOut(tween(100))
}

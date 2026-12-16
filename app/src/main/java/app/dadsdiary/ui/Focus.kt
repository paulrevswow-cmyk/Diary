package app.dadsdiary.ui

import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester

/**
 * Puts the cursor in a text box when a dialog opens. A dialog's contents can appear a frame or two
 * after it opens, and asking for focus before then throws, so wait for it and try a few times.
 */
suspend fun FocusRequester.focusWhenReady() {
    repeat(5) {
        withFrameNanos {}
        if (runCatching { requestFocus() }.isSuccess) return
    }
}

package app.dadsdiary.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * "New from Q Branch": shown once after an update, so Dad finds out about new features without
 * anyone having to tell him. To announce more, add to [ITEMS] and raise [VERSION] by one.
 */
object WhatsNew {
    const val VERSION = 2

    val ITEMS = listOf(
        "An evening reminder if today's report isn't filed. Turn it on in Q Branch.",
        "Files: month buttons under the years, and Newest first or Oldest first.",
        "The field guide is in Q Branch. Tap Bigger to read it more easily.",
        "Golf lists courses within 20 miles: pull the list down to scan again. Each course has a big Get directions button.",
        "Scored a course hole by hole? Its page now shows your average on every hole, and your hardest and easiest.",
    )

    /** Only after an update: a new install has nothing to compare with. */
    fun shouldShow(setUpDone: Boolean, seenVersion: Int): Boolean = setUpDone && seenVersion < VERSION
}

@Composable
fun WhatsNewDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New from Q Branch") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WhatsNew.ITEMS.forEach { Text("•  $it", style = MaterialTheme.typography.bodyLarge) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Understood") } },
    )
}

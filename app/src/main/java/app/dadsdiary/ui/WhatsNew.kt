package app.dadsdiary.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    const val VERSION = 4

    val ITEMS = listOf(
        "A smarter look, and boxes that pop up now follow your text size too.",
        "Too dark outdoors? Q Branch, then Look, then Bright: ivory and gold, easy to read in sunshine.",
        "Your report is a page from a dossier, stamped SECURED once it's saved.",
        "Swim goals: on the Training tab, aim for so many metres a week, month or year, and see how you're doing.",
        "Golf: each course you've scored hole by hole shows your average on every hole, and your hardest and easiest.",
    )

    /** Only after an update: a new install has nothing to compare with. */
    fun shouldShow(setUpDone: Boolean, seenVersion: Int): Boolean = setUpDone && seenVersion < VERSION
}

@Composable
fun WhatsNewDialog(onDismiss: () -> Unit) {
    app.dadsdiary.ui.SpyAlertDialog(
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

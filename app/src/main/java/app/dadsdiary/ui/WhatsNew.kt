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
    const val VERSION = 7

    val ITEMS = listOf(
        "Agent ID card: your photo (take one or choose one), codename, rank and figures on a spy pass. In the ⋮ menu on Files; send it as a picture.",
        "Q's quiz: five questions a week from your own files. Pass to keep your winning streak.",
        "Mission debrief: your year in one top-secret file, ready for the family from New Year's Eve.",
        "Pub verdicts: tap a stamp in your pub passport to give it up to 5 pints and a note. Your top pubs are listed.",
        "Sound effects for stamps, fanfares and ricochets: turn them on in Q Branch. And watch out for snow in December.",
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

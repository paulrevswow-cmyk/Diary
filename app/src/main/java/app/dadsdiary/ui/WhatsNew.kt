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
    const val VERSION = 6

    val ITEMS = listOf(
        "Photos: add pictures to any day's report, with the camera or from your phone. Tap one to see it full size.",
        "Holts pub map: on your pub passport, tap See them on a map. Stamped pubs are solid gold; tap a pub for directions.",
        "Tap a medal you've earned to see what it was for.",
        "Pub passport, the long swim round the Irish Sea, commendations, golf fanfares and daily codenames, if you haven't found them yet.",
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

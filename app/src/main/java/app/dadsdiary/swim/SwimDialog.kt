package app.dadsdiary.swim

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import app.dadsdiary.ui.focusWhenReady
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.dadsdiary.today.longText
import app.dadsdiary.ui.PickDateDialog
import java.time.LocalDate

/**
 * Add, change or remove the swim for a day.
 *
 * @param existing the day's current swim, or null for a new one
 * @param canChangeDate lets Dad pick a different day (used by "Add a swim")
 * @param swimOn looks up the swim already saved for a day, so picking a day that has one edits it
 */
@Composable
fun SwimDialog(
    date: LocalDate,
    existing: DaySwim?,
    today: LocalDate,
    prefs: SwimPrefs,
    canChangeDate: Boolean,
    swimOn: (LocalDate) -> DaySwim?,
    onSave: (LocalDate, DaySwim?) -> Unit,
    onDismiss: () -> Unit,
) {
    var day by rememberSaveable { mutableStateOf(date) }
    var current by remember { mutableStateOf(existing) }
    var unit by rememberSaveable { mutableStateOf(existing?.let { if (it.lengths != null) SwimUnit.Lengths else SwimUnit.Metres } ?: prefs.unit) }
    var amount by rememberSaveable { mutableStateOf(existing?.let { (it.lengths ?: it.metres).toString() } ?: "") }
    var pool by rememberSaveable { mutableStateOf((existing?.poolMetres ?: prefs.poolMetres).toString()) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var showError by rememberSaveable { mutableStateOf(false) }

    fun load(swim: DaySwim?) {
        current = swim
        if (swim != null) {
            unit = if (swim.lengths != null) SwimUnit.Lengths else SwimUnit.Metres
            amount = (swim.lengths ?: swim.metres).toString()
            swim.poolMetres?.let { pool = it.toString() }
        } else {
            amount = ""
        }
    }

    val result = SwimInput.parse(amount, unit, pool)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.focusWhenReady() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (current == null) "Log a swim mission" else "Change swim mission") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).then(if (canChangeDate) Modifier.clickable { pickingDate = true } else Modifier),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(day.longText(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (canChangeDate) Icon(Icons.Filled.CalendarMonth, contentDescription = "Change day", tint = MaterialTheme.colorScheme.primary)
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SwimUnit.entries.forEachIndexed { i, u ->
                        SegmentedButton(
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = unit == u,
                            onClick = { unit = u; showError = false },
                            shape = SegmentedButtonDefaults.itemShape(i, SwimUnit.entries.size),
                            icon = {}, // no tick: the gold fill shows the choice, and leaves room for big text
                        ) { Text(if (u == SwimUnit.Metres) "Metres" else "Lengths", style = MaterialTheme.typography.labelLarge) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it.take(7); showError = false },
                        modifier = Modifier.width(150.dp).focusRequester(focus)
                            .semantics { contentDescription = if (unit == SwimUnit.Metres) "Metres swum" else "Lengths swum" },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineMedium,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    Text(if (unit == SwimUnit.Metres) "metres" else "lengths", style = MaterialTheme.typography.titleMedium)
                }
                if (unit == SwimUnit.Lengths) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("of a", style = MaterialTheme.typography.bodyLarge)
                        OutlinedTextField(
                            value = pool,
                            onValueChange = { pool = it.take(3); showError = false },
                            modifier = Modifier.width(80.dp).semantics { contentDescription = "Pool length in metres" },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        Text("metre pool", style = MaterialTheme.typography.bodyLarge)
                    }
                    if (result is SwimInputResult.Ok) {
                        Text("= ${"%,d".format(result.metres)} metres", style = MaterialTheme.typography.titleMedium)
                    }
                }
                if (showError && result is SwimInputResult.Invalid) {
                    Text(result.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when (result) {
                    is SwimInputResult.Invalid -> showError = true
                    SwimInputResult.Empty -> onSave(day, null)
                    is SwimInputResult.Ok -> {
                        prefs.unit = unit
                        result.poolMetres?.let { prefs.poolMetres = it }
                        onSave(day, DaySwim(day, result.metres, result.lengths, result.poolMetres))
                    }
                }
            }) { Text("Log it") }
        },
        dismissButton = {
            Row {
                if (current != null) {
                    TextButton(onClick = { onSave(day, null) }) {
                        Text("Scrub", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )

    if (pickingDate) {
        PickDateDialog(
            initial = day,
            today = today,
            onPicked = {
                pickingDate = false
                day = it
                load(swimOn(it))
            },
            onDismiss = { pickingDate = false },
        )
    }
}

/** "1,150 m (46 lengths)" */
fun DaySwim.describe(): String =
    "%,d m".format(metres) + (lengths?.let { " ($it length${if (it == 1) "" else "s"})" } ?: "")

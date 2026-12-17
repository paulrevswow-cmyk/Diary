package app.dadsdiary.golf

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import app.dadsdiary.ui.focusWhenReady
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.dadsdiary.data.GolfCourse
import app.dadsdiary.data.GolfRound
import app.dadsdiary.today.longText
import app.dadsdiary.ui.PickDateDialog
import java.time.LocalDate

@Composable
private fun Error(message: String?) {
    if (message != null) Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, decimal: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(7)) },
        label = { Text(label) },
        singleLine = true,
        modifier = modifier,
        textStyle = MaterialTheme.typography.titleMedium,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
    )
}

@Composable
fun HandicapDialog(current: Double?, onSave: (Double?) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(current?.let(Handicap::format) ?: "") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.focusWhenReady() }
    app.dadsdiary.ui.SpyAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your handicap") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Your handicap index, as on your club's app or card, e.g. 18.4. For a plus handicap, type + first.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(5); error = null },
                    singleLine = true,
                    modifier = Modifier.width(140.dp).focusRequester(focus),
                    textStyle = MaterialTheme.typography.headlineMedium,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Error(error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (text.isBlank()) onSave(null)
                else Handicap.parse(text)?.let(onSave) ?: run { error = "That doesn't look like a handicap. Try something like 18.4." }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun AddCourseDialog(onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.focusWhenReady() }
    app.dadsdiary.ui.SpyAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a course") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("For a course the scan didn't find. You can fill in the scorecard next.", style = MaterialTheme.typography.bodyLarge)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Course name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onAdd(name) }, enabled = name.isNotBlank()) { Text("Add it") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun DetailsDialog(course: GolfCourse, onSave: (CourseDetails) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(course.name) }
    var holes by rememberSaveable { mutableStateOf(course.holes?.toString() ?: "") }
    var par by rememberSaveable { mutableStateOf(course.par?.toString() ?: "") }
    var rating by rememberSaveable { mutableStateOf(course.courseRating?.toString() ?: "") }
    var slope by rememberSaveable { mutableStateOf(course.slope?.toString() ?: "") }
    var yards by rememberSaveable { mutableStateOf(course.yards?.toString() ?: "") }
    var notes by rememberSaveable { mutableStateOf(course.notes ?: "") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    app.dadsdiary.ui.SpyAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("The scorecard") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Use the tees you play from. Leave a box empty if you don't know it.", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(80); error = null }, label = { Text("Name") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberField("Par", par, { par = it; error = null }, Modifier.weight(1f))
                    NumberField("Holes", holes, { holes = it; error = null }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberField("Course rating", rating, { rating = it; error = null }, Modifier.weight(1f), decimal = true)
                    NumberField("Slope", slope, { slope = it; error = null }, Modifier.weight(1f))
                }
                NumberField("Yards", yards, { yards = it; error = null }, Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = notes, onValueChange = { notes = it.take(500) }, label = { Text("Notes (green fees, the café, the 7th…)") },
                    modifier = Modifier.fillMaxWidth(), minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Error(error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                CourseDetails.parse(name, holes, par, rating, slope, yards, notes)
                    .onSuccess(onSave)
                    .onFailure { error = it.message }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Log or change a round. The handicap box starts with Dad's current handicap. */
@Composable
fun RoundDialog(
    existing: GolfRound?,
    course: GolfCourse,
    handicap: Double?,
    today: LocalDate,
    onSave: (GolfRound) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var date by rememberSaveable { mutableStateOf(existing?.date?.let(LocalDate::parse) ?: today) }
    var score by rememberSaveable { mutableStateOf(existing?.score?.toString() ?: "") }
    var hcp by rememberSaveable { mutableStateOf((existing?.handicap ?: if (existing == null) handicap else null)?.let(Handicap::format) ?: "") }
    var notes by rememberSaveable { mutableStateOf(existing?.notes ?: "") }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (existing == null) focus.focusWhenReady() }

    val scoreValue = score.trim().toIntOrNull()?.takeIf { it in 18..200 || (course.holes != null && course.holes <= 9 && it in 9..120) }
    val hcpValue = if (hcp.isBlank()) null else Handicap.parse(hcp)
    val preview = scoreValue?.let { Handicap.verdict(it, hcpValue, course.holes, course.par, course.courseRating, course.slope) }

    app.dadsdiary.ui.SpyAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Log a round" else "Change this round") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth().clickable { pickingDate = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(date.longText(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.CalendarMonth, contentDescription = "Change day", tint = MaterialTheme.colorScheme.primary)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = score,
                        onValueChange = { score = it.filter(Char::isDigit).take(3); error = null },
                        label = { Text("Score") },
                        singleLine = true,
                        modifier = Modifier.width(130.dp).focusRequester(focus),
                        textStyle = MaterialTheme.typography.headlineMedium,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    Text("strokes" + (course.par?.let { "\n(par $it)" } ?: ""), style = MaterialTheme.typography.bodyLarge)
                }
                NumberField("Your handicap that day", hcp, { hcp = it.take(5); error = null }, Modifier.fillMaxWidth(), decimal = true)
                if (preview != null) {
                    Text("${preview.text}: net ${preview.net}.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                } else if (scoreValue != null && course.par == null) {
                    Text("Add the course's par to compare with your handicap.", style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedTextField(
                    value = notes, onValueChange = { notes = it.take(300) }, label = { Text("Notes (who with, the weather…)") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Error(error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    scoreValue == null -> error = "Type your total score for the round, e.g. 92."
                    hcp.isNotBlank() && hcpValue == null -> error = "That handicap doesn't look right. Try something like 18.4, or leave it empty."
                    else -> onSave(
                        GolfRound(
                            id = existing?.id ?: 0, courseId = course.id, date = date.toString(), score = scoreValue,
                            handicap = hcpValue, notes = notes.trim().ifEmpty { null },
                        ),
                    )
                }
            }) { Text("Log it") }
        },
        dismissButton = {
            Row {
                if (existing != null) TextButton(onClick = { onDelete(existing.id) }) { Text("Scrub", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )

    if (pickingDate) {
        PickDateDialog(initial = date, today = today, onPicked = { date = it; pickingDate = false }, onDismiss = { pickingDate = false })
    }
}

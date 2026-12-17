package app.dadsdiary.swim

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.dadsdiary.ui.SectionTitle
import app.dadsdiary.ui.focusWhenReady
import androidx.compose.ui.focus.focusRequester
import app.dadsdiary.ui.SpyCard
import java.time.LocalDate

/** Goals on the Training tab: an invitation when none are set, otherwise a bar for each. */
@Composable
fun GoalsCard(goals: SwimGoals, progress: List<GoalProgress>, streak: Int, onEdit: () -> Unit) {
    SpyCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (goals.isEmpty) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    Text("Set yourself a target", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "Pick how far to swim each week, month or year, and see how you're doing.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Set swim goals") }
                return@Column
            }
            SectionTitle("Goals")
            progress.forEach { GoalRow(it) }
            if (streak >= 2) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        "Weekly goal met $streak weeks running",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            TextButton(onClick = onEdit, modifier = Modifier.heightIn(min = 48.dp)) { Text("Change goals") }
        }
    }
}

@Composable
private fun GoalRow(g: GoalProgress) {
    val figures = "${"%,d".format(g.done)} of ${"%,d".format(g.target)} m"
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "${g.period.label}: $figures. ${g.status()}." },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(g.period.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text(figures, style = MaterialTheme.typography.titleMedium)
        LinearProgressIndicator(
            progress = { g.fraction },
            modifier = Modifier.fillMaxWidth().height(12.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (g.met) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(
                g.status(),
                style = MaterialTheme.typography.bodyMedium,
                color = if (g.met) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (g.met) FontWeight.Bold else null,
            )
        }
    }
}

/** Three boxes, in metres; an empty box means no goal for that period. */
@Composable
fun GoalsDialog(goals: SwimGoals, swims: List<DaySwim>, today: LocalDate, onSave: (SwimGoals) -> Unit, onDismiss: () -> Unit) {
    var week by rememberSaveable { mutableStateOf(goals.week?.toString() ?: "") }
    var month by rememberSaveable { mutableStateOf(goals.month?.toString() ?: "") }
    var year by rememberSaveable { mutableStateOf(goals.year?.toString() ?: "") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    // Straight into the first box, keyboard up, like the other dialogs.
    val focus = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { focus.focusWhenReady() }

    app.dadsdiary.ui.SpyAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Swim goals") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("How many metres? Leave a box empty for no goal.", style = MaterialTheme.typography.bodyLarge)
                GoalField("Each week", week, SwimGoalMaths.lately(swims, GoalPeriod.Week, today), GoalPeriod.Week, Modifier.focusRequester(focus)) { week = it; error = null }
                GoalField("Each month", month, SwimGoalMaths.lately(swims, GoalPeriod.Month, today), GoalPeriod.Month) { month = it; error = null }
                GoalField("Each year", year, SwimGoalMaths.lately(swims, GoalPeriod.Year, today), GoalPeriod.Year) { year = it; error = null }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = listOf(week, month, year).map(SwimGoalMaths::parse)
                if (parsed.any { it == -1 }) {
                    error = "Use whole metres, like 2000."
                } else {
                    onSave(SwimGoals(parsed[0], parsed[1], parsed[2]))
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun GoalField(label: String, value: String, lately: Long?, period: GoalPeriod, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    // Plain words above and below the box, rather than a floating label, so it reads simply at big text sizes.
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$label, in metres", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = value,
            onValueChange = { onChange(it.filter { c -> c.isDigit() || c == ',' }.take(10)) },
            singleLine = true,
            // A fixed width, like the other number boxes: ample for a million metres.
            modifier = modifier.width(200.dp).semantics { contentDescription = "$label, in metres" },
            textStyle = MaterialTheme.typography.titleMedium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        )
        lately?.let {
            Text(
                "Lately about ${"%,d".format(it)} m ${period.each}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

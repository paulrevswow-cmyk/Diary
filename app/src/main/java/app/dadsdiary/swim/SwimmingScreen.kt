package app.dadsdiary.swim

import androidx.compose.material.icons.filled.Pool
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.dadsdiary.today.longText
import java.time.LocalDate

private enum class ChartMode { Months, Years }

/** Which swim dialog is open: a day to edit, or "add" with a day that can be changed. */
private data class DialogFor(val date: LocalDate, val canChangeDate: Boolean)

private fun metres(m: Long) = "%,d m".format(m)

@Composable
fun SwimmingScreen(modifier: Modifier = Modifier, vm: SwimmingViewModel = viewModel()) {
    val swims by vm.swims.collectAsStateWithLifecycle()
    val list = swims ?: run {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val today = vm.today()
    var dialog by rememberSaveable(stateSaver = dialogSaver) { mutableStateOf<DialogFor?>(null) }

    var mode by rememberSaveable { mutableStateOf(ChartMode.Months) }
    val years = SwimStats.years(list, today.year)
    // Open on the latest year with swims, so the chart isn't empty after a break.
    var year by rememberSaveable { mutableIntStateOf(list.firstOrNull()?.date?.year ?: today.year) }
    var selected by rememberSaveable(mode, year) { mutableStateOf<Int?>(null) }
    val goals by vm.goals.collectAsStateWithLifecycle()
    var editingGoals by rememberSaveable { mutableStateOf(false) }
    if (editingGoals) {
        GoalsDialog(goals, list, today, onSave = { vm.setGoals(it); editingGoals = false }, onDismiss = { editingGoals = false })
    }

    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "title") { app.dadsdiary.ui.TabHeader("MISSION LOG · TRAINING", "Swim training") }
        val totals = SwimStats.totals(list, today)
        item(key = "totals") { TotalsGrid(totals) }
        item(key = "add") {
            Button(
                onClick = { dialog = DialogFor(today, canChangeDate = true) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).heightIn(min = 64.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(28.dp))
                Text("  Log a swim mission", style = MaterialTheme.typography.titleMedium)
            }
        }

        item(key = "goals") {
            GoalsCard(
                goals = goals,
                progress = SwimGoalMaths.progress(goals, totals, today),
                streak = SwimGoalMaths.weekStreak(list, goals.week, today),
                onEdit = { editingGoals = true },
            )
        }

        if (list.isNotEmpty()) {
            item(key = "journey") { SwimJourneyCard(totals.allTime, vm.prefs.poolMetres) }
        }

        if (list.isNotEmpty()) {
            item(key = "chart") {
                val bars = if (mode == ChartMode.Months) SwimStats.monthly(list, year) else SwimStats.yearly(list, today.year)
                ChartCard(
                    mode = mode,
                    onMode = { mode = it },
                    year = year,
                    canGoBack = years.any { it < year },
                    canGoForward = years.any { it > year },
                    onYear = { delta ->
                        year = if (delta < 0) years.last { it < year } else years.first { it > year }
                    },
                    bars = bars,
                    // This month (or this year) stands out.
                    current = if (mode == ChartMode.Months) (today.monthValue - 1).takeIf { year == today.year } else bars.lastIndex,
                    selected = selected?.takeIf { it in bars.indices },
                    onSelect = { selected = it },
                )
            }
        }

        item(key = "list-heading") {
            if (list.isEmpty()) {
                app.dadsdiary.ui.EmptyState(Icons.Filled.Pool, "No missions logged yet", "Tap Log a swim mission after your next swim, and your totals and chart start here.")
            } else {
                app.dadsdiary.ui.SectionTitle("Mission record", Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp))
                HorizontalDivider()
            }
        }
        items(list, key = { it.date.toString() }) { swim ->
            Row(
                Modifier.fillMaxWidth().clickable(onClickLabel = "Change this swim") { dialog = DialogFor(swim.date, false) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(swim.date.longText(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(swim.describe(), style = MaterialTheme.typography.titleMedium)
            }
            HorizontalDivider()
        }
    }

    dialog?.let { d ->
        SwimDialog(
            date = d.date,
            existing = vm.swimOn(d.date),
            today = today,
            prefs = vm.prefs,
            canChangeDate = d.canChangeDate,
            swimOn = vm::swimOn,
            onSave = { date, swim -> vm.save(date, swim); dialog = null },
            onDismiss = { dialog = null },
        )
    }
}

@Composable
private fun TotalsGrid(t: SwimTotals) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("This week", metres(t.week), null, Modifier.weight(1f))
            StatTile("This month", metres(t.month), null, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("This year", metres(t.year), "${t.swimsThisYear} swim${if (t.swimsThisYear == 1) "" else "s"}", Modifier.weight(1f))
            StatTile("All time", metres(t.allTime), "${"%,d".format(t.swimsAllTime)} swims", Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, note: String?, modifier: Modifier) {
    app.dadsdiary.ui.SpyCard(modifier) {
        Column(Modifier.padding(14.dp).semantics(mergeDescendants = true) {}) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp), color = MaterialTheme.colorScheme.primary, maxLines = 1)
            // Big serif figures; a step smaller for long ones (a million metres and up) so they fit at big text sizes.
            Text(
                value,
                style = if (value.length >= 11) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                maxLines = 1,
            )
            if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ChartCard(
    mode: ChartMode,
    onMode: (ChartMode) -> Unit,
    year: Int,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onYear: (Int) -> Unit,
    bars: List<ChartBar>,
    current: Int?,
    selected: Int?,
    onSelect: (Int?) -> Unit,
) {
    app.dadsdiary.ui.SpyCard(Modifier.fillMaxWidth().padding(12.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ChartMode.entries.forEachIndexed { i, m ->
                    SegmentedButton(
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = mode == m,
                        onClick = { onMode(m) },
                        shape = SegmentedButtonDefaults.itemShape(i, ChartMode.entries.size),
                        icon = {}, // no tick: the gold fill shows the choice, and leaves room for big text
                    ) { Text(if (m == ChartMode.Months) "By month" else "By year", style = MaterialTheme.typography.labelLarge) }
                }
            }
            if (mode == ChartMode.Months) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onYear(-1) }, enabled = canGoBack) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Earlier year", Modifier.size(32.dp))
                    }
                    Text(
                        year.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    IconButton(onClick = { onYear(1) }, enabled = canGoForward) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Later year", Modifier.size(32.dp))
                    }
                }
            }
            // The figure for the tapped bar, or the total for what's shown.
            val headline = selected?.let { bars[it] }?.let { b ->
                "${b.fullLabel}: ${metres(b.metres)}" + if (b.swims > 0) " in ${b.swims} swim${if (b.swims == 1) "" else "s"}" else ""
            } ?: if (mode == ChartMode.Months) {
                "$year total: ${metres(bars.sumOf { it.metres })}"
            } else {
                "Tap a bar to see its total"
            }
            Text(headline, style = MaterialTheme.typography.titleMedium)
            val description = (if (mode == ChartMode.Months) "Metres swum each month in $year: " else "Metres swum each year: ") +
                bars.joinToString(", ") { "${it.fullLabel} ${"%,d".format(it.metres)}" }
            SwimChart(bars, selected, onSelect, description, current = current)
            ChartKey(bars, current, mode)
        }
    }
}

/** What the gold bar and the dashed line mean, and the best month or year itself. */
@Composable
private fun ChartKey(bars: List<ChartBar>, current: Int?, mode: ChartMode) {
    val best = bars.filter { it.metres > 0 }.maxByOrNull { it.metres }
    val unit = if (mode == ChartMode.Months) "month" else "year"
    val text = listOfNotNull(
        "Strongest bar: this $unit".takeIf { current != null && current in bars.indices },
        best?.let { "Dashed line: best $unit, ${it.fullLabel} (${metres(it.metres)})" },
    ).joinToString("\n")
    if (text.isNotEmpty()) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val dialogSaver = androidx.compose.runtime.saveable.Saver<DialogFor?, String>(
    save = { it?.let { d -> "${d.date}|${d.canChangeDate}" } ?: "" },
    restore = { s -> s.takeIf { it.isNotEmpty() }?.split('|')?.let { DialogFor(LocalDate.parse(it[0]), it[1].toBoolean()) } },
)

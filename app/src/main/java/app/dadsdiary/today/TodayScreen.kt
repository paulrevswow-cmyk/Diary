package app.dadsdiary.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun TodayScreen(
    modifier: Modifier = Modifier,
    vm: TodayViewModel = viewModel(),
    /** Shown as a "Back to search" button after opening an entry from the Diary tab. */
    onBackToDiary: (() -> Unit)? = null,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val dictation by vm.dictationState.collectAsStateWithLifecycle()
    var pickingDate by rememberSaveable { mutableStateOf(false) }

    // Save when the app goes to the background, and when leaving this tab.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.onLeave() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onResume() }
    DisposableEffect(Unit) { onDispose { vm.onLeave() } }

    val today = vm.today()
    Column(modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        DateHeader(
            date = state.date,
            today = today,
            onPrevious = vm::previousDay,
            onNext = vm::nextDay,
            onPickDate = { pickingDate = true },
        )
        if (state.date != today || onBackToDiary != null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            ) {
                if (onBackToDiary != null) {
                    OutlinedButton(onClick = onBackToDiary, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Back to diary")
                    }
                }
                if (state.date != today) {
                    OutlinedButton(onClick = vm::goToToday, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Go to today")
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = state.text,
            onValueChange = vm::onTextChange,
            // Read-only while listening so speech and typing can't tread on each other.
            readOnly = state.loading || dictation.listening,
            modifier = Modifier.fillMaxWidth().weight(1f),
            textStyle = MaterialTheme.typography.bodyLarge,
            placeholder = {
                Text(
                    if (state.loading) "" else "Nothing written for this day yet. Tap the button below to talk, or tap here to type.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = true),
        )
        SaveIndicator(state.status, Modifier.align(Alignment.End).padding(top = 6.dp))
        TalkControls(
            state = dictation,
            enabled = !state.loading,
            onStart = vm::startDictation,
            onStop = vm::stopDictation,
            onDismissMessage = vm::clearDictationMessage,
            modifier = Modifier.padding(top = 8.dp),
        )
    }

    if (pickingDate) {
        PickDateDialog(
            initial = state.date,
            today = today,
            onPicked = { pickingDate = false; vm.open(it) },
            onDismiss = { pickingDate = false },
        )
    }
}

@Composable
private fun DateHeader(
    date: LocalDate,
    today: LocalDate,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPickDate: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = onPrevious, modifier = Modifier.size(56.dp)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day", Modifier.size(36.dp))
        }
        Column(
            Modifier.weight(1f).clickable(onClickLabel = "Choose a date", onClick = onPickDate).padding(8.dp)
                .semantics(mergeDescendants = true) { heading() },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            date.relativeText(today)?.let {
                Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(date.longText(), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        FilledTonalIconButton(onClick = onNext, enabled = date.isBefore(today), modifier = Modifier.size(56.dp)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day", Modifier.size(36.dp))
        }
    }
}

@Composable
private fun SaveIndicator(status: SaveStatus, modifier: Modifier = Modifier) {
    val (text, ok) = when (status) {
        SaveStatus.Saved -> "Saved" to true
        SaveStatus.Unsaved, SaveStatus.Saving -> "Saving…" to true
        SaveStatus.Failed -> "Couldn't save. Will try again." to false
    }
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = text },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp),
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickDateDialog(initial: LocalDate, today: LocalDate, onPicked: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val todayMillis = today.toUtcMillis()
    val selectable = remember(todayMillis) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis
            override fun isSelectableYear(year: Int) = year <= today.year
        }
    }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.toUtcMillis(),
        yearRange = 2000..today.year,
        selectableDates = selectable,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                pickerState.selectedDateMillis?.let { onPicked(it.toUtcDate()) } ?: onDismiss()
            }) { Text("Go") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = pickerState)
    }
}

// The Material date picker works in UTC midnight milliseconds.
private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

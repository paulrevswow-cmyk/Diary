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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import kotlinx.coroutines.delay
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
import app.dadsdiary.ui.PickDateDialog
import app.dadsdiary.swim.SwimDialog
import app.dadsdiary.photos.AddPhotoDialog
import app.dadsdiary.photos.PhotoStrip
import app.dadsdiary.photos.PhotoViewer
import app.dadsdiary.photos.rememberPhotoActions
import app.dadsdiary.swim.describe
import androidx.compose.material.icons.filled.Pool
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    modifier: Modifier = Modifier,
    vm: TodayViewModel = viewModel(),
    /** Shown as a "Back to search" button after opening an entry from the Diary tab. */
    onBackToDiary: (() -> Unit)? = null,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val dictation by vm.dictationState.collectAsStateWithLifecycle()
    val swim by vm.swim.collectAsStateWithLifecycle()
    val photos by vm.photos.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    val photosAdding by vm.photosAdding.collectAsStateWithLifecycle()
    val photoMessage by vm.photoMessage.collectAsStateWithLifecycle()
    val filed by vm.filed.collectAsStateWithLifecycle()
    // "Report filed" shows for a few seconds after he presses Finished.
    var justFiled by remember { mutableStateOf(false) }
    var lastFiled by remember { mutableIntStateOf(filed) }
    LaunchedEffect(filed) {
        if (filed == lastFiled) return@LaunchedEffect
        lastFiled = filed
        justFiled = true
        delay(4_000)
        justFiled = false
    }
    LaunchedEffect(state.date) { justFiled = false }
    val reportBox = remember { MutableInteractionSource() }
    val writing by reportBox.collectIsFocusedAsState()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var addingPhoto by rememberSaveable { mutableStateOf(false) }
    var viewingPhoto by rememberSaveable { mutableStateOf<Int?>(null) }
    val photoActions = rememberPhotoActions(
        onPhotos = { uris, afterwards -> vm.addPhotos(state.date, uris, afterwards) },
        onProblem = vm::showPhotoMessage,
    )
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var editingSwim by rememberSaveable { mutableStateOf(false) }

    // Save when the app goes to the background, and when leaving this tab.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.onLeave() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onResume() }
    DisposableEffect(Unit) { onDispose { vm.onLeave() } }

    val today = vm.today()
    // While typing, the keyboard takes half the screen: show just the report (its FILE line has
    // the date) so the words stay in view. Everything else comes back when the keyboard goes.
    val typing = WindowInsets.isImeVisible
    Column(modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (!typing) DateHeader(
            date = state.date,
            today = today,
            onPrevious = vm::previousDay,
            onNext = vm::nextDay,
            onPickDate = { pickingDate = true },
        )
        if (!typing && (state.date != today || onBackToDiary != null)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            ) {
                if (onBackToDiary != null) {
                    OutlinedButton(onClick = onBackToDiary, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Back to the files")
                    }
                }
                if (state.date != today) {
                    OutlinedButton(onClick = vm::goToToday, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Today's report")
                    }
                }
            }
        }
        if (!typing) Spacer(Modifier.height(8.dp))
        ReportSheet(
            date = state.date,
            text = state.text,
            onTextChange = vm::onTextChange,
            // Read-only while listening so speech and typing can't tread on each other.
            readOnly = state.loading || dictation.listening,
            loading = state.loading,
            status = state.status,
            modifier = Modifier.weight(1f),
            weather = weather?.takeIf { it.date == state.date.toString() },
            filed = filed,
            interaction = reportBox,
        )
        SaveIndicator(state.status, justFiled, Modifier.align(Alignment.End).padding(top = 6.dp))
        if (typing || writing) {
            // One clear thing to press when he's done: saves now, puts the keyboard away and
            // brings the rest of the page back.
            Button(
                onClick = {
                    vm.finish()
                    keyboard?.hide()
                    focus.clearFocus()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 6.dp),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text("Finished: file the report", style = MaterialTheme.typography.titleMedium)
            }
            if (typing) return@Column
        }
        SwimRow(
            text = swim?.let { "Training: swam ${it.describe()}" } ?: "No training logged. Tap to log a swim.",
            onClick = { editingSwim = true },
            modifier = Modifier.padding(top = 8.dp),
        )
        PhotoStrip(
            photos = photos,
            store = vm.photoStore,
            adding = photosAdding,
            onAdd = { addingPhoto = true },
            onOpen = { viewingPhoto = it },
            modifier = Modifier.padding(top = 8.dp),
        )
        TalkControls(
            state = dictation,
            enabled = !state.loading,
            onStart = vm::startDictation,
            onStop = vm::stopDictation,
            onDismissMessage = vm::clearDictationMessage,
            modifier = Modifier.padding(top = 8.dp),
        )
    }

    if (editingSwim) {
        SwimDialog(
            date = state.date,
            existing = swim,
            today = today,
            prefs = vm.swimPrefs,
            canChangeDate = false,
            swimOn = { null },
            onSave = { date, s -> vm.saveSwim(date, s); editingSwim = false },
            onDismiss = { editingSwim = false },
        )
    }

    if (addingPhoto) {
        AddPhotoDialog(
            onTake = { addingPhoto = false; photoActions.takePhoto() },
            onChoose = { addingPhoto = false; photoActions.choosePhotos() },
            onDismiss = { addingPhoto = false },
        )
    }
    viewingPhoto?.let { start ->
        PhotoViewer(photos, start, vm.photoStore, onDelete = vm::deletePhoto, onClose = { viewingPhoto = null })
    }
    photoMessage?.let { m ->
        app.dadsdiary.ui.SpyAlertDialog(
            onDismissRequest = vm::clearPhotoMessage,
            text = { Text(m, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = vm::clearPhotoMessage) { Text("OK") } },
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
            Text(
                "MISSION LOG" + (date.relativeText(today)?.let { " · ${it.uppercase()}" } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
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
private fun SaveIndicator(status: SaveStatus, filed: Boolean, modifier: Modifier = Modifier) {
    val (text, ok) = when (status) {
        SaveStatus.Saved -> (if (filed) "Report filed" else "Secured") to true
        SaveStatus.Unsaved, SaveStatus.Saving -> "Securing…" to true
        SaveStatus.Failed -> "Couldn't secure it. Will try again." to false
    }
    Row(
        modifier.semantics(mergeDescendants = true) {
            contentDescription = text
            // Read out "Report filed" when he presses Finished, but not every "Securing…".
            if (filed) liveRegion = LiveRegionMode.Polite
        },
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

@Composable
private fun SwimRow(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    app.dadsdiary.ui.SpyCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Filled.Pool, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}

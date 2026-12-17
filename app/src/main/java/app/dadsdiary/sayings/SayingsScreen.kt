package app.dadsdiary.sayings

import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.dadsdiary.data.Saying
import app.dadsdiary.ui.ScreenHeader
import app.dadsdiary.ui.rememberSpeechInput
import app.dadsdiary.voice.VoiceText

/** Editing state: null = closed, id null = a new saying. */
private data class Editing(val id: Long?, val text: String)

@Composable
fun SayingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier, vm: SayingsViewModel = viewModel()) {
    val sayings by vm.sayings.collectAsStateWithLifecycle()
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingText by rememberSaveable { mutableStateOf<String?>(null) }
    val editing = editingText?.let { Editing(editingId, it) }

    Column(modifier.fillMaxSize()) {
        ScreenHeader("The Ste P dossier", onBack)
        Button(
            onClick = { editingId = null; editingText = "" },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).heightIn(min = 56.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text("  Add intel", style = MaterialTheme.typography.titleMedium)
        }
        val list = sayings
        when {
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { CircularProgressIndicator(Modifier.padding(24.dp)) }
            list.isEmpty() -> app.dadsdiary.ui.EmptyState(Icons.Filled.FormatQuote, "The dossier is empty", "Tap Add intel to file Ste P's first saying.")
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                itemsIndexed(list, key = { _, s -> s.id }) { i, s -> SayingRow(i + 1, s) { editingId = s.id; editingText = s.text } }
            }
        }
    }

    if (editing != null) {
        EditSayingDialog(
            editing = editing,
            onSave = { vm.save(editing.id, it); editingText = null },
            onDelete = editing.id?.let { id -> { vm.delete(id); editingText = null } },
            onDismiss = { editingText = null },
        )
    }
}

@Composable
private fun SayingRow(number: Int, saying: Saying, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Change this saying", onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("$number. ${saying.text}", style = MaterialTheme.typography.bodyLarge)
    }
    HorizontalDivider()
}

@Composable
private fun EditSayingDialog(editing: Editing, onSave: (String) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(editing.text) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val speak = rememberSpeechInput("Say the intel") { heard -> text = VoiceText.join(text.trimEnd(), VoiceText.format(heard)) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Shred this intel?") },
            text = { Text(editing.text, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = { TextButton(onClick = { onDelete?.invoke() }) { Text("Shred", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep it") } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing.id == null) "New intel" else "Change intel") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp).focusRequester(focus),
                textStyle = MaterialTheme.typography.bodyLarge,
                placeholder = { Text("Type, or tap the microphone", style = MaterialTheme.typography.bodyLarge) },
                trailingIcon = speak?.let { start ->
                    { IconButton(onClick = start) { Icon(Icons.Filled.Mic, contentDescription = "Say it", Modifier.size(28.dp)) } }
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text) }, enabled = text.isNotBlank()) { Text("Save") } },
        dismissButton = {
            androidx.compose.foundation.layout.Row {
                if (onDelete != null) TextButton(onClick = { confirmDelete = true }) { Text("Shred", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

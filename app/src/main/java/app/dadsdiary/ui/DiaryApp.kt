package app.dadsdiary.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.dadsdiary.today.TodayScreen
import java.text.NumberFormat

private enum class Tab(val label: String, val icon: ImageVector) {
    Today("Today", Icons.Filled.EditNote),
    Diary("Diary", Icons.Filled.Search),
    Swimming("Swimming", Icons.Filled.Pool),
}

@Composable
fun DiaryApp(vm: MainViewModel = viewModel()) {
    val counts by vm.counts.collectAsStateWithLifecycle()
    val importState by vm.importState.collectAsStateWithLifecycle()
    val setUpDone by vm.setUpDone.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    var confirmReplace by rememberSaveable { mutableStateOf(false) }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.import(uri)
    }
    val startImport = { pickFile.launch(arrayOf("*/*")) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label, style = MaterialTheme.typography.labelMedium) },
                    )
                }
            }
        },
    ) { padding ->
        val c = counts
        val firstRun = c != null && c.isEmpty && !setUpDone
        if (c != null && !firstRun && tab == Tab.Today) {
            TodayScreen(Modifier.padding(padding))
        } else {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(24.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when {
                    c == null -> CircularProgressIndicator()
                    firstRun -> FirstRun(
                        onImport = startImport,
                        onStartEmpty = vm::startEmpty,
                        working = importState == ImportState.Working,
                    )
                    else -> Placeholder(tab, c, onImport = { if (c.isEmpty) startImport() else confirmReplace = true })
                }
            }
        }
    }

    if (confirmReplace) {
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text("Replace everything?") },
            text = {
                Text(
                    "Loading a file deletes every diary entry, swim and saying now in the app and " +
                        "puts the file's contents in their place.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmReplace = false; startImport() }) { Text("Replace") }
            },
            dismissButton = { TextButton(onClick = { confirmReplace = false }) { Text("Cancel") } },
        )
    }

    when (val s = importState) {
        is ImportState.Done -> MessageDialog("All done", s.message, vm::dismissImportMessage)
        is ImportState.Failed -> MessageDialog("Couldn't load the file", s.message, vm::dismissImportMessage)
        else -> Unit
    }
}

@Composable
private fun FirstRun(onImport: () -> Unit, onStartEmpty: () -> Unit, working: Boolean) {
    Text("Welcome to your Diary", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    Text(
        "To bring in your old diary and swims, tap the button below and choose the diary file you were sent.",
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
    )
    if (working) {
        CircularProgressIndicator()
    } else {
        Button(onClick = onImport, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
            Text("Load diary file")
        }
        TextButton(onClick = onStartEmpty, modifier = Modifier.heightIn(min = 56.dp)) {
            Text("No file? Start an empty diary")
        }
    }
}

/** Temporary screens until phases 1–4 build the real ones. */
@Composable
private fun Placeholder(tab: Tab, c: Counts, onImport: () -> Unit) {
    val n = NumberFormat.getIntegerInstance()
    Text(tab.label, style = MaterialTheme.typography.headlineMedium)
    val body = when (tab) {
        Tab.Today -> ""
        Tab.Diary -> "${n.format(c.diary)} diary entries and ${n.format(c.sayings)} sayings loaded. Search is coming soon."
        Tab.Swimming -> "${n.format(c.swims)} swims, ${n.format(c.swimMetres)} metres in total. Charts are coming soon."
    }
    Text(body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    if (tab == Tab.Diary) {
        OutlinedButton(onClick = onImport, modifier = Modifier.heightIn(min = 56.dp)) {
            Text("Load a different diary file")
        }
        Text(
            "Loading a file replaces everything in the app.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MessageDialog(title: String, message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}

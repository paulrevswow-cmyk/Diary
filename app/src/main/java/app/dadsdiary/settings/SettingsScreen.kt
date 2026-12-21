package app.dadsdiary.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.dadsdiary.BuildConfig
import app.dadsdiary.swim.SwimInput
import app.dadsdiary.today.longText
import app.dadsdiary.ui.ScreenHeader
import java.time.Instant
import java.time.ZoneId

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
    vm: SettingsViewModel = viewModel(),
) {
    val context = LocalContext.current
    val textSize by vm.settings.textSize.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val event by vm.event.collectAsStateWithLifecycle()
    val lastBackup by vm.lastBackup.collectAsStateWithLifecycle()

    var showGuide by rememberSaveable { mutableStateOf(false) }
    if (showGuide) {
        app.dadsdiary.guide.GuideScreen(onBack = { showGuide = false }, modifier = modifier)
        return
    }

    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.saveBackup(uri)
    }

    Column(modifier.fillMaxSize()) {
        ScreenHeader("Q Branch", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Section("Field guide")
            Text("How to use every part of Mission Log, on two pages.", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { showGuide = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Read the field guide")
            }

            HorizontalDivider()
            Section("Text size")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                TextSize.entries.forEachIndexed { i, size ->
                    SegmentedButton(
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = textSize == size,
                        onClick = { vm.settings.setTextSize(size) },
                        shape = SegmentedButtonDefaults.itemShape(i, TextSize.entries.size),
                        icon = {}, // no tick: the gold fill shows the choice, and leaves room for big text
                    ) { Text(size.label, style = MaterialTheme.typography.labelMedium) }
                }
            }
            Text("Up early / Work till 11 / Swim, 40 lengths", style = MaterialTheme.typography.bodyLarge)

            HorizontalDivider()
            Section("Look")
            val look by vm.settings.look.collectAsStateWithLifecycle()
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                app.dadsdiary.settings.Look.entries.forEachIndexed { i, l ->
                    SegmentedButton(
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = look == l,
                        onClick = { vm.settings.setLook(l) },
                        shape = SegmentedButtonDefaults.itemShape(i, app.dadsdiary.settings.Look.entries.size),
                        icon = {},
                    ) { Text(l.label, style = MaterialTheme.typography.labelMedium) }
                }
            }
            Text("Bright is easier to read outdoors in sunshine.", style = MaterialTheme.typography.bodyMedium)

            HorizontalDivider()
            Section("Sound effects")
            val sounds by vm.settings.soundEffects.collectAsStateWithLifecycle()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .toggleable(value = sounds, role = Role.Switch) {
                        vm.settings.setSoundEffects(it)
                        if (it) app.dadsdiary.sound.SoundEffects.play(context, app.dadsdiary.sound.Sfx.Stamp)
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Stamps, fanfares and ricochets", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                androidx.compose.material3.Switch(checked = sounds, onCheckedChange = null)
            }
            Text("Never while the phone is on silent or vibrate.", style = MaterialTheme.typography.bodyMedium)

            HorizontalDivider()
            Section("Weather")
            app.dadsdiary.weather.WeatherSettings()

            HorizontalDivider()
            Section("Training")
            PoolLength(vm)

            HorizontalDivider()
            Section("Daily reminder")
            app.dadsdiary.reminder.DailyReminderSettings()

            HorizontalDivider()
            Section("Safeguarding the files")
            Text(
                "Your phone backs the files up to your Google account by itself, if Google backup is turned on. " +
                    "For an extra copy, send them to HQ (family) as an Excel file, or save a secret backup.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Last copy made: " + if (lastBackup == 0L) "never" else
                    Instant.ofEpochMilli(lastBackup).atZone(ZoneId.systemDefault()).toLocalDate().longText(),
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = vm::sendExcel, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Send the files to HQ (Excel)")
            }
            OutlinedButton(
                onClick = { saveFile.launch(vm.backupFileName()) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text("Save a secret backup") }
            OutlinedButton(onClick = onRestore, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Restore from a secret backup")
            }
            if (busy) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))

            HorizontalDivider()
            Text("Mission Log version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium)
            QBranchEmblem(Modifier.align(Alignment.CenterHorizontally))
        }
    }

    when (val e = event) {
        is SettingsEvent.Share -> LaunchedEffect(e) {
            vm.eventHandled()
            val send = Intent(Intent.ACTION_SEND)
                .setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .putExtra(Intent.EXTRA_STREAM, e.uri)
                .putExtra(Intent.EXTRA_SUBJECT, e.subject)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            try {
                context.startActivity(Intent.createChooser(send, "Send the files with…"))
            } catch (_: ActivityNotFoundException) {}
        }
        is SettingsEvent.Message -> app.dadsdiary.ui.SpyAlertDialog(
            onDismissRequest = vm::eventHandled,
            text = { Text(e.text, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = { TextButton(onClick = vm::eventHandled) { Text("OK") } },
        )
        null -> Unit
    }
}

@Composable
private fun Section(title: String) {
    app.dadsdiary.ui.SectionTitle(title)
}

@Composable
private fun PoolLength(vm: SettingsViewModel) {
    var text by rememberSaveable { mutableStateOf(vm.swimPrefs.poolMetres.toString()) }
    val value = text.trim().toIntOrNull()
    val valid = value != null && value in SwimInput.POOL_RANGE
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Pool length", style = MaterialTheme.typography.bodyLarge)
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it.take(3)
                it.trim().toIntOrNull()?.takeIf { v -> v in SwimInput.POOL_RANGE }?.let { v -> vm.swimPrefs.poolMetres = v }
            },
            modifier = Modifier.width(90.dp).semantics { contentDescription = "Pool length in metres" },
            singleLine = true,
            isError = !valid,
            textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Text("metres", style = MaterialTheme.typography.bodyLarge)
    }
    Text(
        if (valid) "Used when you enter a swim as lengths." else "Enter a number from ${SwimInput.POOL_RANGE.first} to ${SwimInput.POOL_RANGE.last}.",
        style = MaterialTheme.typography.bodyMedium,
        color = if (valid) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
    )
}

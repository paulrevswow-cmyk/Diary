package app.dadsdiary.reminder

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsdiary.settings.AppSettings
import java.time.LocalTime

/** Q Branch's "Daily reminder" section: on or off, and when. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyReminderSettings() {
    val context = LocalContext.current
    val settings = remember { AppSettings.get(context) }
    val on by settings.reminderOn.collectAsStateWithLifecycle()
    val time by settings.reminderTime.collectAsStateWithLifecycle()
    // Checked again each time Q Branch comes back into view, e.g. after a trip to the phone's settings.
    var allowed by remember { mutableStateOf(Reminders.canNotify(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = Reminders.canNotify(context)
        onPauseOrDispose {}
    }
    var picking by rememberSaveable { mutableStateOf(false) }

    fun set(on: Boolean, at: LocalTime = time) {
        settings.setReminder(on, at)
        Reminders.schedule(context)
    }

    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = Reminders.canNotify(context)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // The whole row is the switch: a bigger target, and TalkBack reads its name with it.
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(value = on, role = Role.Switch) { turnOn ->
                set(turnOn)
                if (turnOn && !allowed && Build.VERSION.SDK_INT >= 33) {
                    askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Remind me to file my report", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = on, onCheckedChange = null)
        }
        Text(
            if (on) "Each day at ${ReminderTime.text(time)}, if there's no report for today yet." else "Off.",
            style = MaterialTheme.typography.bodyMedium,
        )
        if (on) {
            OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Change the time (${ReminderTime.text(time)})")
            }
            if (!allowed) {
                Text(
                    "The phone is blocking Mission Log's notifications, so the reminder can't appear.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        try {
                            context.startActivity(intent)
                        } catch (_: ActivityNotFoundException) {}
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text("Allow notifications") }
            }
        }
    }

    if (picking) {
        val state = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Remind me at") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    set(true, LocalTime.of(state.hour, state.minute))
                    picking = false
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        )
    }
}

package app.dadsdiary.today

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.dadsdiary.voice.DictationError
import app.dadsdiary.voice.DictationState

private enum class MicDialog { Explain, OpenSettings }

/**
 * The big "Tap to talk" button, with the microphone permission flow,
 * a level meter while listening, and plain-English messages when something goes wrong.
 */
@Composable
fun TalkControls(
    state: DictationState,
    enabled: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var dialog by rememberSaveable { mutableStateOf<MicDialog?>(null) }

    val requestMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        when {
            granted -> onStart()
            // Refused with "don't ask again" (or twice): only Settings can change it now.
            context.findActivity()?.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) == false ->
                dialog = MicDialog.OpenSettings
        }
    }

    // Keep the screen awake while he's talking.
    val view = LocalView.current
    DisposableEffect(state.listening) {
        view.keepScreenOn = state.listening
        onDispose { view.keepScreenOn = false }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val tap = {
            if (state.listening) {
                onStop()
            } else {
                onDismissMessage()
                if (context.hasMicPermission()) onStart() else dialog = MicDialog.Explain
            }
        }
        Button(
            onClick = tap,
            enabled = enabled || state.listening,
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
            colors = if (state.listening) {
                ButtonDefaults.buttonColors(containerColor = Color.Listening, contentColor = androidx.compose.ui.graphics.Color.White)
            } else {
                ButtonDefaults.buttonColors()
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    if (state.listening) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    if (state.listening) "Listening… tap to end transmission" else "Report in",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        if (state.listening) {
            val level by animateFloatAsState(state.level, label = "mic level")
            LinearProgressIndicator(progress = { level }, modifier = Modifier.fillMaxWidth())
            Text(
                "Say \"slash\" for /, \"new line\" to start a new line.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        val message = when {
            state.stoppedForSilence -> "Transmission ended because it went quiet. Tap Report in to carry on."
            else -> state.error?.message()
        }
        if (message != null) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    when (dialog) {
        MicDialog.Explain -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Permission to listen in?") },
            text = {
                Text(
                    "To file your reports by talking, the app needs to hear you. " +
                        "On the next screen, choose \"While using the app\" or \"Allow\".",
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = {
                TextButton(onClick = { dialog = null; requestMic.launch(Manifest.permission.RECORD_AUDIO) }) {
                    Text("Continue")
                }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Not now") } },
        )
        MicDialog.OpenSettings -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Listening is switched off") },
            text = {
                Text(
                    "The microphone has been turned off for this app. To report in by talking, " +
                        "tap Open settings, then Permissions, then Microphone, and choose Allow.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    dialog = null
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }) { Text("Open settings") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
        null -> Unit
    }
}

private object Color {
    val Listening = app.dadsdiary.ui.theme.Spy.Signal
}

private fun DictationError.message(): String = when (this) {
    DictationError.NotAvailable ->
        "Reporting in by voice isn't available on this phone. You can still use the microphone key on the keyboard."
    DictationError.NoPermission -> "The app isn't allowed to use the microphone."
    DictationError.Network -> "No signal. Talking needs an internet connection on this phone. Check Wi-Fi or mobile data."
    DictationError.LanguageUnavailable ->
        "Speech for your language isn't downloaded on this phone. It may need an internet connection."
    DictationError.Other -> "The transmission was interrupted. Tap Report in to try again."
}

private fun Context.hasMicPermission() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

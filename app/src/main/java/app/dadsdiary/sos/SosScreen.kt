package app.dadsdiary.sos

import androidx.compose.material.icons.filled.Verified
import androidx.core.net.toUri
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.dadsdiary.golf.Geo
import app.dadsdiary.golf.LocationFinder
import app.dadsdiary.today.longText
import app.dadsdiary.ui.theme.Spy
import java.time.Instant
import java.time.ZoneId

@Composable
fun SosScreen(modifier: Modifier = Modifier, vm: SosViewModel = viewModel()) {
    val context = LocalContext.current
    val nearest by vm.nearest.collectAsStateWithLifecycle()
    val here by vm.here.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val precise by vm.precise.collectAsStateWithLifecycle()
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        askedOnce = true
        if (r.values.any { it }) vm.locate() else vm.permissionDenied()
    }

    LaunchedEffect(Unit) { if (vm.hasPermission()) vm.locate() else vm.permissionDenied() }

    var showPassport by rememberSaveable { mutableStateOf(false) }
    if (showPassport) {
        PassportScreen(vm, onBack = { showPassport = false }, modifier = modifier)
        return
    }
    val visits by vm.visits.collectAsStateWithLifecycle()
    val pubs by vm.allPubs.collectAsStateWithLifecycle()

    // Pull the page down to find where he is now and the pubs nearest to that.
    // The pull spinner springs back straight away: "Checking where you are…" at the top shows
    // the search, and two spinners at once looked muddled (as on the Golf tab).
    val checkAgain = {
        if (vm.hasPermission()) vm.locate() else askPermission.launch(LocationFinder.PERMISSIONS)
    }
    PullToRefreshBox(
        isRefreshing = false,
        onRefresh = { if (status != SosStatus.Locating) checkAgain() },
        modifier = modifier.fillMaxSize(),
    ) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        app.dadsdiary.ui.TabHeader(
            "SOS · EMERGENCY EXTRACTION", "Nearest Joseph Holt pub",
            inset = 4.dp,
            kickerColor = MaterialTheme.colorScheme.error,
        )

        when (status) {
            SosStatus.Locating -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(28.dp))
                Text("Checking where you are…", style = MaterialTheme.typography.bodyLarge)
            }
            SosStatus.NeedPermission -> Note {
                Text("To find the nearest Holts pub, allow the app to use your location.", style = MaterialTheme.typography.bodyLarge)
                Button(onClick = { askPermission.launch(LocationFinder.PERMISSIONS) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text("Allow location")
                }
                if (askedOnce) {
                    OutlinedButton(
                        onClick = { open(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) { Text("Open the phone's settings") }
                }
            }
            SosStatus.LocationOff -> Note {
                Text("Location is switched off. Turn it on (swipe down from the top of the screen), then tap Try again.", style = MaterialTheme.typography.bodyLarge)
                Button(onClick = vm::locate, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Try again") }
            }
            SosStatus.NotFound -> Note {
                Text("Couldn't work out where you are just now.", style = MaterialTheme.typography.bodyLarge)
                Button(onClick = vm::locate, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Try again") }
            }
            SosStatus.Idle -> Unit
        }
        if (status != SosStatus.NeedPermission && !precise && vm.hasPermission()) {
            Note {
                Text(
                    "Your phone is only sharing your rough location, so the distances could be a couple of miles out. " +
                        "Tap below and choose \"Precise\" to fix this.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Button(onClick = { askPermission.launch(LocationFinder.PERMISSIONS) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text("Use my exact location")
                }
            }
        }

        val list = nearest
        if (list != null && list.isNotEmpty()) {
            val best = list.first()
            app.dadsdiary.ui.SpyCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(best.pub.name, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif)
                    Text(Geo.milesText(best.miles), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                    Text("as the crow flies", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(best.pub.address, style = MaterialTheme.typography.bodyLarge)
                    // Standing in the pub? One tap stamps the passport.
                    if (best.miles <= Passport.AT_THE_PUB_MILES) {
                        val visit = visits.firstOrNull { it.pubKey == best.pub.key }
                        if (visit == null) {
                            Button(onClick = { vm.stamp(best.pub) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                                Icon(Icons.Filled.Verified, contentDescription = null)
                                Text("  I'm here: stamp my passport")
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    "In your passport since ${java.time.LocalDate.parse(visit.date).longText()}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    Button(onClick = { directions(context, best.pub) }, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                        Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(30.dp))
                        Text("  Get directions", style = MaterialTheme.typography.titleLarge)
                    }
                    best.pub.phone?.let { phone ->
                        OutlinedButton(onClick = { ring(context, phone) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                            Icon(Icons.Filled.Phone, contentDescription = null)
                            Text("  Ring the pub")
                        }
                    }
                }
            }
            here?.let { h ->
                Text(
                    checkedText(h) + " Pull down to check again.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (list.size > 1) {
                app.dadsdiary.ui.SectionTitle("Other Holts pubs nearby", Modifier.padding(start = 4.dp, top = 8.dp))
                HorizontalDivider()
                list.drop(1).forEach { n ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(start = 4.dp)) {
                            Text(n.pub.name, style = MaterialTheme.typography.titleMedium)
                            Text(Geo.milesText(n.miles) + " · " + n.pub.address, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { directions(context, n.pub) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.Directions, contentDescription = "Directions to ${n.pub.name}")
                        }
                    }
                    HorizontalDivider()
                }
            }
        }

        PassportCard(stamped = Passport.stamped(pubs.orEmpty(), visits).size, of = pubs?.size ?: 0) { showPassport = true }

        if (status != SosStatus.NeedPermission) {
            OutlinedButton(
                onClick = vm::locate,
                enabled = status != SosStatus.Locating,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = null)
                Text("  Check where I am again")
            }
        }
        Text(
            "Pub list from joseph-holt.com, December 2026.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
    }
}

/** "Location checked at 14:32." or, for an old position, "Measured from where you were on Tuesday 3 December." */
private fun checkedText(h: app.dadsdiary.golf.Here): String {
    val at = Instant.ofEpochMilli(h.at).atZone(ZoneId.systemDefault())
    return if (h.live) {
        "Location checked at " + at.toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("H:mm")) + "."
    } else {
        "Measured from where you were on " + at.toLocalDate().longText() + "."
    }
}

/** The way into the pub passport, with the tally so far. */
@Composable
private fun PassportCard(stamped: Int, of: Int, onOpen: () -> Unit) {
    app.dadsdiary.ui.SpyCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("PUB PASSPORT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text(
                when {
                    stamped == 0 -> "Collect a gold stamp for every Holts pub you visit."
                    of > 0 -> "$stamped of $of Holts pubs stamped"
                    else -> "$stamped Holts pubs stamped"
                },
                style = MaterialTheme.typography.titleMedium,
            )
            OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Open your pub passport")
            }
        }
    }
}

@Composable
private fun Note(content: @Composable () -> Unit) {
    app.dadsdiary.ui.SpyCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

/** Google Maps directions from here to the pub (in the Maps app if it's installed, otherwise the browser). */
fun directionsUri(pub: Pub): Uri = "https://www.google.com/maps/dir/?api=1&destination=${pub.lat},${pub.lon}".toUri()

internal fun directions(context: Context, pub: Pub) {
    val maps = Intent(Intent.ACTION_VIEW, directionsUri(pub)).setPackage("com.google.android.apps.maps")
    try {
        context.startActivity(maps)
    } catch (_: ActivityNotFoundException) {
        open(context, Intent(Intent.ACTION_VIEW, directionsUri(pub)))
    }
}

private fun ring(context: Context, phone: String) =
    open(context, Intent(Intent.ACTION_DIAL, ("tel:" + phone.filter { it.isDigit() || it == '+' }).toUri()))

private fun open(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}

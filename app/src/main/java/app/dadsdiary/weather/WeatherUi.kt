package app.dadsdiary.weather

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsdiary.golf.LocationFinder
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dehaze
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.dadsdiary.data.DayWeather

fun Sky.icon(): ImageVector = when (this) {
    Sky.Sun -> Icons.Filled.WbSunny
    Sky.PartCloud -> Icons.Filled.WbCloudy
    Sky.Cloud -> Icons.Filled.Cloud
    Sky.Fog -> Icons.Filled.Dehaze
    Sky.Drizzle -> Icons.Filled.Grain
    Sky.Rain -> Icons.Filled.Umbrella
    Sky.Snow -> Icons.Filled.AcUnit
    Sky.Storm -> Icons.Filled.Thunderstorm
}

/** "☂ Light rain, 4–9°C": the weather line under the codename on a report. */
@Composable
fun WeatherLine(w: DayWeather, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.clearAndSetSemantics { contentDescription = "Weather: " + Weather.spoken(w) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Weather.sky(w.code).icon(), contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(Weather.line(w), style = MaterialTheme.typography.labelMedium, color = color)
    }
}

/** Q Branch's weather section: on or off, and filling in the weather for older reports. */
@Composable
fun WeatherSettings() {
    val context = LocalContext.current
    val keeper = remember { WeatherKeeper.get(context) }
    val finder = remember { LocationFinder(context) }
    val on by keeper.enabled.collectAsStateWithLifecycle()
    val backfill by keeper.backfill.collectAsStateWithLifecycle()
    // Bumped when location is answered, to read the permission again.
    var asked by remember { mutableIntStateOf(0) }
    val hasLocation = remember(asked) { finder.hasPermission() }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { asked++ }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(value = on, role = Role.Switch) { keeper.setEnabled(it) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Weather on reports", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = on, onCheckedChange = null)
        }
        Text(
            "Each report gets the day's weather where you are: the sky, and the day's low and high. " +
                "Search the files for rain, snow, sunny, fog, hot or cold to find those days.",
            style = MaterialTheme.typography.bodyMedium,
        )
        if (on && !hasLocation) {
            Text("The weather needs to know roughly where you are.", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { askLocation.launch(LocationFinder.PERMISSIONS) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Allow location")
            }
        }
        if (on) {
            OutlinedButton(
                onClick = keeper::startBackfill,
                enabled = backfill !is Backfill.Working,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text("Fill in the weather for older reports") }
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (val b = backfill) {
                    is Backfill.Working -> {
                        Text(
                            if (b.total == 0) "Getting ready…" else "Fetching the weather, part ${b.done + 1} of ${b.total}…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        LinearProgressIndicator(
                            progress = { if (b.total == 0) 0f else b.done / b.total.toFloat() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    is Backfill.Done -> Text(
                        when (b.added) {
                            0 -> "Every report already has its weather."
                            1 -> "Weather added to 1 report."
                            else -> "Weather added to ${java.text.NumberFormat.getIntegerInstance().format(b.added)} reports."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    is Backfill.Failed -> Text(b.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    Backfill.Idle -> Text(
                        "Uses where you are now, so a report from a holiday gets the weather at home.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            "Weather data by Open-Meteo.com (free, no account).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

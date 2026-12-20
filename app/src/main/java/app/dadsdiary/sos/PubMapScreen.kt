package app.dadsdiary.sos

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsdiary.data.PubVisit
import app.dadsdiary.golf.Geo
import app.dadsdiary.today.longText
import app.dadsdiary.ui.ScreenHeader
import app.dadsdiary.ui.SpyCard
import app.dadsdiary.ui.theme.LocalBright
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.TilesOverlay
import java.io.File
import java.time.LocalDate

/**
 * Every Holts pub on a map (OpenStreetMap), stamped ones in solid gold. Tapping a pub shows its
 * name, whether it's stamped, directions, and a button to stamp it.
 */
@Composable
fun PubMapScreen(vm: SosViewModel, onStamp: (Pub) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onBack)
    val pubs by vm.allPubs.collectAsStateWithLifecycle()
    val visits by vm.visits.collectAsStateWithLifecycle()
    val here by vm.here.collectAsStateWithLifecycle()
    var selectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    val all = pubs.orEmpty()
    val stampedKeys = visits.map { it.pubKey }.toSet()
    val context = LocalContext.current
    val bright = LocalBright.current
    val gold = MaterialTheme.colorScheme.primary.toArgb()
    val dim = MaterialTheme.colorScheme.surfaceContainerHighest.toArgb()
    val density = LocalDensity.current.density

    val map = remember {
        setUpOsmdroid(context)
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true // bigger street names, easier to read
            minZoomLevel = 6.0
            maxZoomLevel = 19.0
            overlays.add(CopyrightOverlay(context))
        }
    }
    // The map's own start and stop follow the screen's.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> map.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        map.onResume()
        onDispose {
            lifecycle.removeObserver(observer)
            map.onPause()
            map.onDetach()
        }
    }
    // Where to look first: around him if we know where he is, otherwise all the pubs.
    androidx.compose.runtime.LaunchedEffect(all.isNotEmpty()) {
        if (all.isEmpty()) return@LaunchedEffect
        val h = here?.place
        val place = {
            if (h != null) {
                map.controller.setZoom(13.0)
                map.controller.setCenter(GeoPoint(h.lat, h.lon))
            } else {
                showAll(map, all)
            }
        }
        if (map.isLayoutOccurred) place() else map.addOnFirstLayoutListener { _, _, _, _, _ -> place() }
    }

    Column(modifier.fillMaxSize()) {
        ScreenHeader("Holts pub map", onBack)
        Text(
            "Solid gold: stamped. Ringed: not yet. Tap a pub for more.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        )
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            AndroidView(
                factory = { map },
                // The map draws its tiles beyond its edges unless clipped.
                modifier = Modifier.fillMaxSize().clipToBounds().semantics { contentDescription = "Map of Holts pubs" },
                update = { m ->
                    // The map's tiles are bright; turned negative they suit the dark look.
                    m.overlayManager.tilesOverlay.setColorFilter(if (bright) null else TilesOverlay.INVERT_COLORS)
                    m.overlays.removeAll { it is Marker }
                    val stampedIcon = dot(context, density, 26, gold, ring = 0xFF000000.toInt(), filled = true)
                    val openIcon = dot(context, density, 20, dim, ring = gold, filled = true)
                    val chosenIcon = dot(context, density, 38, gold, ring = 0xFFFFFFFF.toInt(), filled = true)
                    // Unstamped first, so stamped ones sit on top where they crowd together.
                    all.sortedBy { it.key in stampedKeys }.forEach { pub ->
                        m.overlays.add(
                            Marker(m).apply {
                                position = GeoPoint(pub.lat, pub.lon)
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                icon = when {
                                    pub.key == selectedKey -> chosenIcon
                                    pub.key in stampedKeys -> stampedIcon
                                    else -> openIcon
                                }
                                title = pub.name
                                setOnMarkerClickListener { _, _ -> selectedKey = pub.key; true }
                            },
                        )
                    }
                    here?.place?.let { h ->
                        m.overlays.add(
                            Marker(m).apply {
                                position = GeoPoint(h.lat, h.lon)
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                icon = dot(context, density, 18, 0xFF4A90E2.toInt(), ring = 0xFFFFFFFF.toInt(), filled = true)
                                title = "You"
                                setOnMarkerClickListener { _, _ -> true }
                            },
                        )
                    }
                    m.invalidate()
                },
            )
            Column(
                Modifier.align(Alignment.TopEnd).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MapButton(Icons.Filled.Add, "Zoom in") { map.controller.zoomIn() }
                MapButton(Icons.Filled.Remove, "Zoom out") { map.controller.zoomOut() }
                here?.place?.let { h ->
                    MapButton(Icons.Filled.MyLocation, "Show where I am") {
                        map.controller.animateTo(GeoPoint(h.lat, h.lon), 14.0, 600L)
                    }
                }
                MapButton(Icons.Filled.ZoomOutMap, "Show all the pubs") { showAll(map, all) }
            }
            val chosen = all.firstOrNull { it.key == selectedKey }
            if (chosen != null) {
                PubCard(
                    pub = chosen,
                    visit = visits.firstOrNull { it.pubKey == chosen.key },
                    miles = here?.place?.let { Geo.miles(it, chosen.place) },
                    onDirections = { directions(context, chosen) },
                    onStamp = { onStamp(chosen) },
                    onClose = { selectedKey = null },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp),
                )
            }
        }
    }
}

@Composable
private fun MapButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(56.dp)) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(30.dp))
    }
}

@Composable
private fun PubCard(
    pub: Pub,
    visit: PubVisit?,
    miles: Double?,
    onDirections: () -> Unit,
    onStamp: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SpyCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) { }) {
                    Text(pub.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        listOfNotNull(miles?.let { Geo.milesText(it) }, Passport.town(pub)).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        if (visit != null) "Stamped ${LocalDate.parse(visit.date).longText()}" else "Not stamped yet",
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (visit != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    visit?.rating?.let { PintsShown(it, Modifier.padding(top = 2.dp)) }
                    visit?.note?.let { Text("“$it”", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }
            Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDirections, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                    Icon(Icons.Filled.Directions, contentDescription = null)
                    Text(" Directions")
                }
                OutlinedButton(onClick = onStamp, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                    Text(if (visit != null) "Your verdict" else "Stamp it")
                }
            }
        }
    }
}

/** osmdroid's settings: who's asking for map tiles (OpenStreetMap asks apps to say), and where to keep them. */
private fun setUpOsmdroid(context: Context) {
    Configuration.getInstance().apply {
        userAgentValue = context.packageName
        osmdroidBasePath = File(context.cacheDir, "osmdroid")
        osmdroidTileCache = File(osmdroidBasePath, "tiles")
    }
}

private fun showAll(map: MapView, pubs: List<Pub>) {
    if (pubs.isEmpty()) return
    val box = BoundingBox(
        pubs.maxOf { it.lat }, pubs.maxOf { it.lon }, pubs.minOf { it.lat }, pubs.minOf { it.lon },
    ).increaseByScale(1.15f)
    map.zoomToBoundingBox(box, true, 40)
}

/** A round map pin, [sizeDp] across, filled with [fill] and edged with [ring]. */
private fun dot(context: Context, density: Float, sizeDp: Int, fill: Int, ring: Int, filled: Boolean): Drawable {
    val px = (sizeDp * density).toInt()
    val bmp = createBitmap(px, px)
    val c = Canvas(bmp)
    val r = px / 2f
    val stroke = 3 * density
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    if (filled) {
        paint.color = fill
        c.drawCircle(r, r, r - stroke / 2, paint)
    }
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = stroke
    paint.color = ring
    c.drawCircle(r, r, r - stroke / 2, paint)
    return bmp.toDrawable(context.resources)
}

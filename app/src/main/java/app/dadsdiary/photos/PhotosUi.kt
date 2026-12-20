package app.dadsdiary.photos

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.dadsdiary.data.Photo
import app.dadsdiary.ui.AppTextSize
import app.dadsdiary.ui.SpyAlertDialog
import app.dadsdiary.ui.SpyCard
import java.io.File

/** A photo from the app's storage, loaded off the main thread at about [maxSide] pixels. */
@Composable
fun PhotoImage(file: File, maxSide: Int, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val bitmap by produceState<android.graphics.Bitmap?>(null, file, maxSide) { value = PhotoStore.load(file, maxSide) }
    val b = bitmap
    if (b != null) {
        Image(b.asImageBitmap(), contentDescription = null, modifier = modifier, contentScale = contentScale)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest))
    }
}

/**
 * The day's photos under the report: a row of thumbnails with an add button, or, with none yet,
 * a card to add the first.
 */
@Composable
fun PhotoStrip(
    photos: List<Photo>,
    store: PhotoStore,
    adding: Int,
    onAdd: () -> Unit,
    onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gold = MaterialTheme.colorScheme.primary
    if (photos.isEmpty() && adding == 0) {
        SpyCard(onClick = onAdd, modifier = modifier.fillMaxWidth()) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Filled.AddAPhoto, contentDescription = null, tint = gold, modifier = Modifier.size(28.dp))
                Text("No photos. Tap to add one.", style = MaterialTheme.typography.titleMedium)
            }
        }
        return
    }
    SpyCard(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(photos, key = { _, p -> p.id }) { i, p ->
                PhotoImage(
                    store.file(p), maxSide = 240,
                    modifier = Modifier.size(THUMB).clip(RoundedCornerShape(10.dp))
                        .clickable(onClickLabel = "View it") { onOpen(i) }
                        .semantics { contentDescription = "Photo ${i + 1} of ${photos.size}" },
                )
            }
            if (adding > 0) {
                item(key = "adding") {
                    Box(Modifier.size(THUMB), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(32.dp).semantics { contentDescription = "Adding the photo" })
                    }
                }
            }
            item(key = "add") {
                Box(
                    Modifier.size(THUMB).clip(RoundedCornerShape(10.dp))
                        .border(2.dp, gold, RoundedCornerShape(10.dp))
                        .clickable(onClick = onAdd)
                        .semantics { contentDescription = "Add a photo" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = gold, modifier = Modifier.size(36.dp))
                }
            }
        }
    }
}

private val THUMB: Dp = 72.dp

/** "Add a photo": the camera, or one already on the phone. */
@Composable
fun AddPhotoDialog(onTake: () -> Unit, onChoose: () -> Unit, onDismiss: () -> Unit) {
    SpyAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a photo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onTake, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = null)
                    Text("  Take a photo", style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(onClick = onChoose, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Text("  Choose from your photos", style = MaterialTheme.typography.titleMedium)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * The day's photos full screen, one at a time: swipe between them, pinch or double-tap to zoom,
 * and a button to remove one.
 */
@Composable
fun PhotoViewer(photos: List<Photo>, start: Int, store: PhotoStore, onDelete: (Photo) -> Unit, onClose: () -> Unit) {
    // The last photo was removed: nothing left to show.
    if (photos.isEmpty()) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onClose() }
        return
    }
    val pager = rememberPagerState(initialPage = start.coerceIn(0, photos.lastIndex)) { photos.size }
    var zoomed by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        AppTextSize {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = !zoomed, key = { photos[it].id }) { page ->
                    ZoomableImage(store.file(photos[page]), onZoomed = { if (page == pager.currentPage) zoomed = it })
                }
                Row(
                    Modifier.fillMaxWidth().safeDrawingPadding().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(onClick = onClose, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", modifier = Modifier.size(30.dp))
                    }
                    Text(
                        "Photo ${pager.currentPage + 1} of ${photos.size}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalIconButton(onClick = { confirmDelete = true }, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove this photo", modifier = Modifier.size(30.dp))
                    }
                }
            }
            if (confirmDelete) {
                SpyAlertDialog(
                    onDismissRequest = { confirmDelete = false },
                    title = { Text("Remove this photo?") },
                    text = {
                        Text(
                            "It comes off this report. If it's also in your phone's photos, it stays there.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    confirmButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep it") } },
                    dismissButton = {
                        TextButton(onClick = {
                            confirmDelete = false
                            photos.getOrNull(pager.currentPage)?.let(onDelete)
                        }) { Text("Remove it", color = MaterialTheme.colorScheme.error) }
                    },
                )
            }
        }
    }
}

@Composable
private fun ZoomableImage(file: File, onZoomed: (Boolean) -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    fun set(s: Float, o: Offset) {
        scale = s.coerceIn(1f, 5f)
        offset = if (scale == 1f) Offset.Zero else o
        onZoomed(scale > 1f)
    }
    val state = rememberTransformableState { zoom, pan, _ -> set(scale * zoom, offset + pan * scale) }
    PhotoImage(
        file, maxSide = PhotoSizes.MAX_SIDE,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { set(if (scale > 1f) 1f else 2.5f, Offset.Zero) }) }
            .transformable(state, canPan = { scale > 1f })
            .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
    )
}

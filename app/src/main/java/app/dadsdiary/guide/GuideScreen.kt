package app.dadsdiary.guide

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.dadsdiary.ui.ScreenHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private const val ASSET = "field-guide.pdf"
private val ZOOMS = listOf(1f, 1.5f, 2f, 2.5f, 3f)

/** The printed field guide, shown in the app: scroll, make it bigger, or print it. */
@Composable
fun GuideScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    // Where to scroll once the pages are laid out at a new size, so the point being zoomed on stays put.
    var anchor by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }

    /** Zooms to [to], keeping the point ([x], [y]) on screen where it is. */
    fun zoomTo(to: Float, x: Float = viewport.width / 2f, y: Float = viewport.height / 2f) {
        val new = to.coerceIn(ZOOMS.first(), ZOOMS.last())
        val ratio = new / zoom
        if (ratio == 1f) return
        anchor = ((hScroll.value + x) * ratio - x) to ((vScroll.value + y) * ratio - y)
        zoom = new
    }
    LaunchedEffect(zoom) {
        val (x, y) = anchor ?: return@LaunchedEffect
        withFrameNanos {} // after the pages have grown or shrunk
        hScroll.scrollTo(x.roundToInt())
        vScroll.scrollTo(y.roundToInt())
        anchor = null
    }
    val pages by produceState<List<ImageBitmap>?>(null) {
        value = runCatching { withContext(Dispatchers.IO) { renderGuide(context) } }.getOrDefault(emptyList())
    }

    Column(modifier.fillMaxSize()) {
        ScreenHeader("Field guide", onBack)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (val p = pages) {
                null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                emptyList<ImageBitmap>() -> Text(
                    "The guide wouldn't open on this phone.",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(24.dp),
                )
                else -> BoxWithConstraints(
                    Modifier.fillMaxSize()
                        // Two fingers: pinch to zoom. One finger is left alone to scroll.
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                var last = 0f
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val down = event.changes.filter { it.pressed }
                                    if (down.size >= 2) {
                                        val span = (down[0].position - down[1].position).getDistance()
                                        val middle = (down[0].position + down[1].position) / 2f
                                        if (last > 0f) zoomTo(zoom * span / last, middle.x, middle.y)
                                        last = span
                                        event.changes.forEach { it.consume() }
                                    } else {
                                        last = 0f
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                        .onSizeChanged { viewport = it }
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    val pageWidth = maxWidth * zoom
                    Column(
                        Modifier.fillMaxSize().verticalScroll(vScroll).horizontalScroll(hScroll)
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        p.forEachIndexed { i, page ->
                            Image(
                                page,
                                contentDescription = "Field guide, page ${i + 1} of ${p.size}",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier.width(pageWidth),
                            )
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { zoomTo(ZOOMS.lastOrNull { it < zoom - 0.01f } ?: ZOOMS.first()) },
                enabled = zoom > ZOOMS.first() + 0.01f,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) { Text("Smaller") }
            OutlinedButton(
                onClick = { zoomTo(ZOOMS.firstOrNull { it > zoom + 0.01f } ?: ZOOMS.last()) },
                enabled = zoom < ZOOMS.last() - 0.01f,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) { Text("Bigger") }
            OutlinedButton(onClick = { printGuide(context) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                Text("Print")
            }
        }
    }
}

/** A copy of the bundled PDF as a real file: the PDF renderer and printing both need one. */
private fun guideFile(context: Context): File {
    val file = File(context.cacheDir, ASSET)
    context.assets.open(ASSET).use { input -> FileOutputStream(file).use { input.copyTo(it) } }
    return file
}

/** Draws each page sharp enough to zoom in on (about 1500 pixels across). */
internal fun renderGuide(context: Context): List<ImageBitmap> =
    ParcelFileDescriptor.open(guideFile(context), ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
        PdfRenderer(fd).use { pdf ->
            (0 until pdf.pageCount).map { i ->
                pdf.openPage(i).use { page ->
                    val width = 1500
                    val height = width * page.height / page.width
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE) // pages are see-through otherwise
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap.asImageBitmap()
                }
            }
        }
    }

/** Hands the guide to the phone's printing (or "Save as PDF"). */
private fun printGuide(context: Context) {
    val file = guideFile(context)
    val adapter = object : PrintDocumentAdapter() {
        override fun onLayout(
            old: PrintAttributes?, new: PrintAttributes, cancel: CancellationSignal?,
            callback: LayoutResultCallback, extras: Bundle?,
        ) {
            if (cancel?.isCanceled == true) return callback.onLayoutCancelled()
            callback.onLayoutFinished(
                PrintDocumentInfo.Builder("Mission-Log-field-guide.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(),
                true,
            )
        }

        override fun onWrite(
            pages: Array<out PageRange>, destination: ParcelFileDescriptor, cancel: CancellationSignal?,
            callback: WriteResultCallback,
        ) {
            try {
                file.inputStream().use { input -> FileOutputStream(destination.fileDescriptor).use { input.copyTo(it) } }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message)
            }
        }
    }
    context.getSystemService(PrintManager::class.java)
        .print("Mission Log field guide", adapter, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
}

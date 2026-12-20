package app.dadsdiary.photos

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Where the camera saves a new photo. On Android 10 and later that's the phone's own Pictures,
 * in a "Mission Log" album, so the full-size original is kept (and backed up with his other
 * photos); older phones use a temporary file. Either way the app keeps its own copy.
 */
private object CameraFile {
    private val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    fun create(context: Context): Uri? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "Mission Log ${LocalDateTime.now().format(stamp)}.jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Mission Log")
            }
            runCatching {
                context.contentResolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
            }.getOrNull()?.let { return it }
        }
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        return FileProvider.getUriForFile(context, "${context.packageName}.files", File(dir, "shot-${System.currentTimeMillis()}.jpg"))
    }

    /** A temporary file, as opposed to a photo kept in the phone's Pictures. */
    fun isTemporary(context: Context, uri: Uri) = uri.authority == "${context.packageName}.files"

    fun delete(context: Context, uri: Uri) {
        runCatching { context.contentResolver.delete(uri, null, null) }
    }

    /** True if the camera wrote a picture there, whatever it said when it finished. */
    fun hasPicture(context: Context, uri: Uri): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)?.use { it.read() != -1 } == true
    }.getOrDefault(false)
}

/** What the "Add a photo" box can do: take one with the camera, or choose from the phone. */
class PhotoActions(val takePhoto: () -> Unit, val choosePhotos: () -> Unit)

/**
 * Launchers for the camera and the phone's photo picker (which needs no permission). [onPhotos]
 * gets the pictures, and a tidy-up to run once they've been copied in.
 */
@Composable
fun rememberPhotoActions(
    onPhotos: (List<Uri>, afterwards: () -> Unit) -> Unit,
    onProblem: (String) -> Unit,
    /** Choose just one photo, not up to ten. */
    single: Boolean = false,
): PhotoActions {
    val context = LocalContext.current
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val uri = pending?.let(Uri::parse)
        pending = null
        if (uri != null) {
            // Some camera apps say "cancelled" even after saving the photo: look for it anyway.
            if (taken || CameraFile.hasPicture(context, uri)) {
                onPhotos(listOf(uri)) { if (CameraFile.isTemporary(context, uri)) CameraFile.delete(context, uri) }
            } else {
                CameraFile.delete(context, uri)
            }
        }
    }
    val pickMany = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        onPhotos(uris) {}
    }
    val pickOne = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPhotos(listOf(uri)) {}
    }
    return PhotoActions(
        takePhoto = {
            val uri = CameraFile.create(context)
            if (uri == null) {
                onProblem("The camera couldn't be opened.")
            } else {
                pending = uri.toString()
                try {
                    camera.launch(uri)
                } catch (e: ActivityNotFoundException) {
                    pending = null
                    CameraFile.delete(context, uri)
                    onProblem("There's no camera app on this phone.")
                }
            }
        },
        choosePhotos = {
            try {
                val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                if (single) pickOne.launch(request) else pickMany.launch(request)
            } catch (e: ActivityNotFoundException) {
                onProblem("The phone's photos couldn't be opened.")
            }
        },
    )
}

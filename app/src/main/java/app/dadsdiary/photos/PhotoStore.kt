package app.dadsdiary.photos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import app.dadsdiary.data.AppDatabase
import app.dadsdiary.data.Photo
import app.dadsdiary.data.PhotoDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/** Sizes for shrinking photos: worked out apart from Android so they can be tested. */
object PhotoSizes {
    /** The longest side a stored photo keeps: plenty for a phone screen, and small on disk. */
    const val MAX_SIDE = 2048

    /** The biggest power-of-two step down that still leaves the longest side at least [target]. */
    fun sampleSize(width: Int, height: Int, target: Int): Int {
        var n = 1
        while (max(width, height) / (n * 2) >= target) n *= 2
        return n
    }

    /** [width] × [height] scaled down so the longest side is at most [maxSide] (never up). */
    fun fit(width: Int, height: Int, maxSide: Int): Pair<Int, Int> {
        val longest = max(width, height)
        if (longest <= maxSide) return width to height
        val f = maxSide.toDouble() / longest
        return max(1, (width * f).roundToInt()) to max(1, (height * f).roundToInt())
    }

    /** Degrees to turn a photo upright, from its EXIF orientation (mirrored ones are rare: just turned). */
    fun rotation(exifOrientation: Int): Int = when (exifOrientation) {
        ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_TRANSPOSE -> 90
        ExifInterface.ORIENTATION_ROTATE_180, ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180
        ExifInterface.ORIENTATION_ROTATE_270, ExifInterface.ORIENTATION_TRANSVERSE -> 270
        else -> 0
    }
}

/**
 * Photos on reports. Each picture is copied into the app's own storage, shrunk and turned the
 * right way up, so it stays even if the original is deleted from the phone's gallery.
 */
class PhotoStore(
    context: Context,
    private val dao: PhotoDao = AppDatabase.get(context.applicationContext).photoDao(),
) {
    private val app = context.applicationContext
    private val dir = File(app.filesDir, "photos")

    fun file(photo: Photo) = File(dir, photo.file)

    /** Copies the picture at [uri] onto [date]'s report. False if it couldn't be read. */
    suspend fun add(date: LocalDate, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val name = UUID.randomUUID().toString() + ".jpg"
        val out = File(dir, name)
        if (!saveUpright(uri, out)) return@withContext false
        try {
            dao.insert(Photo(date = date.toString(), file = name, addedAt = System.currentTimeMillis()))
            true
        } catch (e: Exception) {
            out.delete()
            false
        }
    }

    /** Saves the picture at [uri] to [dest] as a JPEG, upright and at most [maxSide] across. */
    suspend fun saveUpright(uri: Uri, dest: File, maxSide: Int = PhotoSizes.MAX_SIDE): Boolean = withContext(Dispatchers.IO) {
        val bitmap = runCatching { readUpright(uri, maxSide) }.getOrNull() ?: return@withContext false
        dest.parentFile?.mkdirs()
        try {
            dest.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            forget(dest)
            true
        } catch (e: Exception) {
            dest.delete()
            false
        } finally {
            bitmap.recycle()
        }
    }

    suspend fun delete(photo: Photo) = withContext(Dispatchers.IO) {
        dao.delete(photo.id)
        file(photo).delete()
        forget(file(photo))
    }

    private fun readUpright(uri: Uri, maxSide: Int): Bitmap? {
        val resolver = app.contentResolver
        // Measure it first. (Measuring always gives back no bitmap, so only a missing stream means failure.)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val measure = resolver.openInputStream(uri) ?: return null
        measure.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = PhotoSizes.sampleSize(bounds.outWidth, bounds.outHeight, maxSide)
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val turn = runCatching {
            resolver.openInputStream(uri)?.use {
                PhotoSizes.rotation(ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL))
            }
        }.getOrNull() ?: 0
        val (w, h) = PhotoSizes.fit(decoded.width, decoded.height, maxSide)
        if (turn == 0 && w == decoded.width && h == decoded.height) return decoded
        val m = Matrix().apply {
            postScale(w.toFloat() / decoded.width, h.toFloat() / decoded.height)
            postRotate(turn.toFloat())
        }
        return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true).also {
            if (it !== decoded) decoded.recycle()
        }
    }

    companion object {
        /** Drops any cached copies of [file], after it's been replaced or removed. */
        fun forget(file: File) {
            cache.snapshot().keys.filter { it.startsWith(file.name + "@") }.forEach { cache.remove(it) }
        }

        // Recently shown pictures, by file and size, so scrolling back and forth doesn't reload them.
        private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
            override fun sizeOf(key: String, value: Bitmap) = value.byteCount
        }

        /** The photo at [file], decoded about [maxSide] pixels across: small for thumbnails, full for viewing. */
        suspend fun load(file: File, maxSide: Int): Bitmap? = withContext(Dispatchers.IO) {
            val key = "${file.name}@$maxSide"
            cache.get(key)?.let { return@withContext it }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            if (bounds.outWidth <= 0) return@withContext null
            val opts = BitmapFactory.Options().apply { inSampleSize = PhotoSizes.sampleSize(bounds.outWidth, bounds.outHeight, maxSide) }
            BitmapFactory.decodeFile(file.path, opts)?.also { cache.put(key, it) }
        }
    }
}

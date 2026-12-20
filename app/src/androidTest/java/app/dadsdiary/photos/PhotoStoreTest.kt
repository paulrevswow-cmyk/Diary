package app.dadsdiary.photos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsdiary.data.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/** Adding a photo the way the phone hands it over: a content:// link to a JPEG. */
@RunWith(AndroidJUnit4::class)
class PhotoStoreTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private lateinit var store: PhotoStore
    private val made = mutableListOf<File>()

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        store = PhotoStore(context, db.photoDao())
    }

    @After
    fun tearDown() {
        made.forEach { it.delete() }
        db.close()
    }

    /** A landscape JPEG in the camera folder, shared through the app's FileProvider like a camera shot. */
    private fun picture(width: Int, height: Int, exifOrientation: Int? = null): Uri {
        val file = File(context.cacheDir, "camera").apply { mkdirs() }.resolve("test-${System.nanoTime()}.jpg")
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawColor(Color.rgb(212, 175, 55))
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bmp.recycle()
        if (exifOrientation != null) {
            ExifInterface(file).apply { setAttribute(ExifInterface.TAG_ORIENTATION, exifOrientation.toString()) }.saveAttributes()
        }
        made += file
        return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    private fun size(file: File) = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        .also { BitmapFactory.decodeFile(file.path, it) }.let { it.outWidth to it.outHeight }

    @Test
    fun addsAPhotoToTheDay() = runTest {
        val day = LocalDate.of(2026, 12, 21)
        assertTrue(store.add(day, picture(1200, 900)))
        val photos = db.photoDao().observeOn(day.toString()).first()
        assertEquals(1, photos.size)
        val file = store.file(photos.single()).also { made += it }
        assertTrue(file.exists())
        assertEquals(1200 to 900, size(file))
    }

    @Test
    fun shrinksBigPhotosAndTurnsThemUpright() = runTest {
        val day = LocalDate.of(2026, 12, 22)
        // A sideways camera shot: stored landscape, marked "turn 90°".
        assertTrue(store.add(day, picture(4000, 3000, ExifInterface.ORIENTATION_ROTATE_90)))
        val file = store.file(db.photoDao().observeOn(day.toString()).first().single()).also { made += it }
        val (w, h) = size(file)
        assertEquals(PhotoSizes.MAX_SIDE, h)
        assertTrue("upright: taller than wide", h > w)
    }

    @Test
    fun theIdCardPhoto() = runTest {
        val dest = File(context.cacheDir, "agent-test.jpg").also { made += it }
        assertTrue(store.saveUpright(picture(2000, 1500), dest, maxSide = 900))
        assertEquals(900 to 675, size(dest))
    }

    @Test
    fun somethingThatIsNotAPictureIsRefused() = runTest {
        val file = File(context.cacheDir, "camera").apply { mkdirs() }.resolve("not-a-picture.jpg").also { made += it }
        file.writeText("hello")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        assertFalse(store.add(LocalDate.of(2026, 12, 23), uri))
        assertTrue(db.photoDao().all().isEmpty())
    }
}

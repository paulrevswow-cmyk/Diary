package app.dadsdiary.photos

import androidx.exifinterface.media.ExifInterface
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoSizesTest {
    @Test
    fun sampleSizeKeepsAtLeastTheTarget() {
        assertEquals(1, PhotoSizes.sampleSize(1000, 800, 2048))
        assertEquals(1, PhotoSizes.sampleSize(4000, 3000, 2048)) // halving would give 2000, under 2048
        assertEquals(2, PhotoSizes.sampleSize(4096, 3072, 2048))
        assertEquals(8, PhotoSizes.sampleSize(4000, 3000, 300))
    }

    @Test
    fun fitShrinksTheLongestSideOnly() {
        assertEquals(2048 to 1536, PhotoSizes.fit(4000, 3000, 2048))
        assertEquals(1536 to 2048, PhotoSizes.fit(3000, 4000, 2048))
        assertEquals(800 to 600, PhotoSizes.fit(800, 600, 2048))
    }

    @Test
    fun turnsUpright() {
        assertEquals(90, PhotoSizes.rotation(ExifInterface.ORIENTATION_ROTATE_90))
        assertEquals(270, PhotoSizes.rotation(ExifInterface.ORIENTATION_ROTATE_270))
        assertEquals(0, PhotoSizes.rotation(ExifInterface.ORIENTATION_NORMAL))
        assertEquals(0, PhotoSizes.rotation(ExifInterface.ORIENTATION_UNDEFINED))
    }
}

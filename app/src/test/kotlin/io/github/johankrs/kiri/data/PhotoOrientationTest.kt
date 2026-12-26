package io.github.johankrs.kiri.data

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoOrientationTest {
    @Test fun allEightCameraOrientationsMatchPreviewAndKeepEveryPixel() {
        val sample = createBitmap(3, 2)
        val bytes = ByteArrayOutputStream().use {
            sample.compress(Bitmap.CompressFormat.JPEG, 95, it)
            it.toByteArray()
        }
        sample.recycle()
        // Read pixels left-to-right, top-to-bottom. 5 and 7 reflect across a diagonal.
        val expected = listOf("123456", "321654", "654321", "456123", "142536", "415263", "635241", "362514")
        for ((index, order) in expected.withIndex()) {
            val orientation = PhotoOrientation.read {
                ExifInterface(ByteArrayInputStream(bytes)).apply {
                    setAttribute(ExifInterface.TAG_ORIENTATION, (index + 1).toString())
                }
            }
            assertEquals(index >= 4, orientation.sideways)
            val input = createBitmap(3, 2)
            repeat(6) { input.setPixel(it % 3, it / 3, 0xff306000.toInt() + it + 1) }
            val result = orientation.upright(input)
            if (index == 0) assertSame(input, result) else assertTrue(input.isRecycled)
            assertEquals(if (orientation.sideways) 2 else 3, result.width)
            assertEquals(if (orientation.sideways) 3 else 2, result.height)
            assertEquals(order, (0 until 6).joinToString("") {
                (result.getPixel(it % result.width, it / result.width) and 255).toString()
            }, "EXIF ${index + 1}")
            result.recycle()
        }
    }

    @Test fun unreadableMetadataKeepsTheOriginal() {
        val orientation = PhotoOrientation.read { throw java.io.IOException() }
        val input = createBitmap(1, 1)
        assertSame(input, orientation.upright(input))
        input.recycle()
    }
}

package io.github.johankrs.kiri.review

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import io.github.johankrs.kiri.data.AppIconColor
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "sw540dp-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TvBannerSizeTest {
    @Test fun allSixColorsKeepTheTvAspectAndScaleToLargerBounds() {
        val folder = File(checkNotNull(System.getProperty("kiri.capturas")), "banners").apply { mkdirs() }
        val context: Context = ApplicationProvider.getApplicationContext()
        for (color in AppIconColor.entries) {
            val art = checkNotNull(context.getDrawable(color.banner))
            // Android TV requests a 320 × 180 px banner at xhdpi. Keep the source vector.
            assertEquals(320, art.intrinsicWidth)
            assertEquals(180, art.intrinsicHeight)
            for (width in listOf(320, 640)) {
                val height = width * 9 / 16
                val bitmap = createBitmap(width, height)
                art.setBounds(0, 0, width, height)
                art.draw(Canvas(bitmap))
                assertTrue(bitmap.getPixel(0, 0) != bitmap.getPixel(width / 2, height / 2))
                File(folder, "${color.name}-$width.png").outputStream().use {
                    assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
                bitmap.recycle()
            }
        }
    }
}

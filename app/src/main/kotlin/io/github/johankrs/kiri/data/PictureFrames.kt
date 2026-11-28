package io.github.johankrs.kiri.data

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.unit.IntSize
import io.github.johankrs.kiri.core.look.WallpaperFraming
import io.github.johankrs.kiri.core.look.WallpaperSetup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The person's pictures ([PictureAlbum]) made into the wallpaper of a phone or tablet, the way
 * Kiri's live wallpaper shows them: each fills the screen from its middle, darkened, blurred
 * and wider than the screen to travel with the pages, as a [WallpaperSetup] says (its zoom and
 * pan are not used).
 */
object PictureFrames {
    /**
     * Picture [id] as the wallpaper of a screen of [screen] pixels, [shrink] times smaller: as
     * tall as the screen and, when it [travels], as much wider as it moves with the pages. Null
     * when the picture cannot be read.
     */
    suspend fun make(
        context: Context,
        id: String,
        screen: IntSize,
        setup: WallpaperSetup,
        density: Float,
        travels: Boolean = true,
        shrink: Int = 1,
    ): Bitmap? = withContext(Dispatchers.Default) {
        if (screen.width <= 0 || screen.height <= 0) return@withContext null
        val wide = if (travels) WallpaperFraming.wallpaperWidth(screen.width, setup.scrollPercent) else screen.width
        val width = (wide / shrink).coerceAtLeast(1)
        val height = (screen.height / shrink).coerceAtLeast(1)
        val source = PictureAlbum.of(context).load(id, width, height) ?: return@withContext null
        runCatching {
            try {
                drawWallpaper(setup.copy(zoomPercent = 100, panX = 0, panY = 0), source, width, height, setup.blurDp * density / shrink)
            } finally {
                source.recycle()
            }
        }.getOrNull()
    }
}

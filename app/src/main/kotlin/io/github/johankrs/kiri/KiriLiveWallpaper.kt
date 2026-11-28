package io.github.johankrs.kiri

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.compose.ui.unit.IntSize
import io.github.johankrs.kiri.core.look.LiveLook
import io.github.johankrs.kiri.data.PictureFrames
import io.github.johankrs.kiri.data.PictureLook
import io.github.johankrs.kiri.data.SettingsStore
import io.github.johankrs.kiri.data.WallpaperRotation
import io.github.johankrs.kiri.data.WallpaperSource
import io.github.johankrs.kiri.ui.live.LiveRenderer
import io.github.johankrs.kiri.ui.live.PictureRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Kiri's live wallpaper on a phone or tablet: the scene chosen in Kiri's settings, drawn small
 * and stretched (see [LiveRenderer]), following the home pages a little; or the person's own
 * pictures, taking turns (see [WallpaperRotation] and [PictureRenderer]). It draws only while
 * it is seen, and changes as soon as the settings do.
 */
class KiriLiveWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = LiveEngine()

    private inner class LiveEngine : Engine() {
        private val scene = LiveRenderer("wallpaper", stretched = true)
        private val pictures = PictureRenderer("wallpaper")
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val rotation = WallpaperRotation.of(applicationContext)
        private var look = LiveLook()
        private var pictureLook = PictureLook()
        private var showsPictures = false
        private var visible = false
        private var holder: SurfaceHolder? = null
        private var surface = IntSize.Zero

        // The person's picture on screen now: which one, and what it was made for.
        private var madeId: String? = null
        private var madeFor = ""
        private var making: Job? = null
        private var turning: Job? = null
        private var pictureColors: WallpaperColors? = null

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setOffsetNotificationsEnabled(true)
            val store = SettingsStore.of(applicationContext)
            scope.launch {
                store.liveLook().collect { next ->
                    val recolored = next.color != look.color
                    look = next
                    scene.setLook(next)
                    // Android follows the wallpaper's colors. Kiri's glass is told by its settings.
                    if (recolored && !showsPictures) notifyColorsChanged()
                }
            }
            scope.launch {
                store.pictureLook().collect { next ->
                    pictureLook = next
                    showPictures(next.on)
                    refresh()
                    keepTurning()
                }
            }
            scope.launch { rotation.current.collect { refresh() } }
        }

        /** Between the scene and the person's pictures: only one of them has the surface. */
        private fun showPictures(on: Boolean) {
            if (on == showsPictures) return
            showsPictures = on
            val target = holder
            if (on) {
                scene.detach()
                scene.setSeen(false)
                if (target != null) pictures.attach(target, surface.width, surface.height)
                pictures.setSeen(visible)
            } else {
                pictures.detach()
                pictures.setSeen(false)
                madeFor = ""
                madeId = null
                if (target != null) scene.attach(target, surface.width, surface.height)
                scene.setSeen(visible)
            }
            notifyColorsChanged()
        }

        /** Makes the picture of now for the screen, when it is not the one shown already. */
        private fun refresh() {
            if (!showsPictures || surface.width <= 0 || surface.height <= 0) return
            val id = rotation.now() ?: return
            val setup = pictureLook.setup
            val key = "$id/${setup.stored}/${surface.width}x${surface.height}"
            if (key == madeFor) return
            // Another picture comes through the one before; the same one made again does not.
            val fade = if (madeId != null && madeId != id) pictureLook.rotation.fade.millis else 0
            val screen = surface
            val density = resources.displayMetrics.density
            making?.cancel()
            making = scope.launch {
                val made = PictureFrames.make(applicationContext, id, screen, setup, density) ?: return@launch
                val colors = withContext(Dispatchers.Default) { runCatching { WallpaperColors.fromBitmap(made) }.getOrNull() }
                madeFor = key
                madeId = id
                pictures.show(made, fade)
                pictureColors = colors
                notifyColorsChanged()
                // The glass of the home screen shows the new one from now on.
                WallpaperSource.of(applicationContext).changed()
                followOnLock(id)
            }
        }

        /**
         * When the person wants it, the lock screen gets the same picture, as a still one: a
         * live wallpaper does not reach it on every device. Only once for each picture.
         */
        private suspend fun followOnLock(id: String) {
            if (isPreview || !pictureLook.setup.target.onLock || rotation.lockShown == id) return
            val screen = surface
            val density = resources.displayMetrics.density
            val still: Bitmap = PictureFrames.make(applicationContext, id, screen, pictureLook.setup, density, travels = false) ?: return
            val set = withContext(Dispatchers.IO) {
                runCatching {
                    WallpaperManager.getInstance(applicationContext).setBitmap(still, null, true, WallpaperManager.FLAG_LOCK)
                }.isSuccess.also { still.recycle() }
            }
            if (set) rotation.lockShown = id
        }

        /** The pictures take turns only while they are seen, and never in Android's preview. */
        private fun keepTurning() {
            val wanted = visible && showsPictures && !isPreview
            if (wanted && turning?.isActive != true) {
                turning = scope.launch { rotation.turn({ pictureLook.rotation }) }
            } else if (!wanted) {
                turning?.cancel()
                turning = null
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            this.holder = holder
            surface = IntSize(width, height)
            if (showsPictures) pictures.attach(holder, width, height) else scene.attach(holder, width, height)
            refresh()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            this.holder = null
            scene.detach()
            pictures.detach()
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            scene.setSeen(visible && !showsPictures)
            pictures.setSeen(visible && showsPictures)
            keepTurning()
        }

        override fun onOffsetsChanged(xOffset: Float, yOffset: Float, xOffsetStep: Float, yOffsetStep: Float, xPixelOffset: Int, yPixelOffset: Int) {
            scene.setOffset(xOffset)
            pictures.setOffset(xOffset)
        }

        override fun onComputeColors(): WallpaperColors =
            pictureColors?.takeIf { showsPictures } ?: WallpaperColors(
                Color.valueOf(look.color.top),
                Color.valueOf(look.color.ground),
                Color.valueOf(look.color.deep),
            )

        override fun onDestroy() {
            scope.cancel()
            scene.release()
            pictures.release()
            super.onDestroy()
        }
    }

    companion object {
        fun component(context: Context): ComponentName = ComponentName(context, KiriLiveWallpaper::class.java)

        /** Whether Kiri's live wallpaper is the one on the home screen now. */
        fun isOn(context: Context): Boolean =
            runCatching { WallpaperManager.getInstance(context).wallpaperInfo?.component == component(context) }.getOrDefault(false)
    }
}

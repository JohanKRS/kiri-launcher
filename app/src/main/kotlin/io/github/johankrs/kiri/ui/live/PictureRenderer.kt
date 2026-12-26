package io.github.johankrs.kiri.ui.live

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.view.Choreographer
import android.view.SurfaceHolder
import androidx.core.graphics.withTranslation

/**
 * Draws the person's pictures as Kiri's live wallpaper on a phone or tablet, on a thread of its
 * own: the home screen draws without waiting for it, and it without waiting for the home
 * screen. Each picture comes made already (framed, darkened, blurred: see `PictureFrames`), so
 * a frame is only that picture laid down where the pages are.
 *
 * It draws only when something changes: when the pages move, and while a new picture comes
 * through the one before, for as long as the fade lasts. Otherwise it draws nothing at all.
 */
class PictureRenderer(name: String) {
    private val thread = HandlerThread("kiri-pictures-$name", Process.THREAD_PRIORITY_DEFAULT).apply { start() }
    private val handler = Handler(thread.looper)
    private val lock = Any()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var choreographer: Choreographer? = null

    // Read on the drawing thread, written from anywhere.
    @Volatile private var holder: SurfaceHolder? = null
    @Volatile private var width = 0
    @Volatile private var height = 0
    @Volatile private var seen = false
    @Volatile private var offset = 0.5f
    @Volatile private var released = false

    // Only on the drawing thread.
    private var shown: Bitmap? = null
    private var incoming: Bitmap? = null
    private var fadeMillis = 0
    private var fadeFrom = 0L
    private var waiting = false

    private val frame = Choreographer.FrameCallback {
        waiting = false
        draw()
    }

    init {
        handler.post { choreographer = Choreographer.getInstance() }
    }

    fun attach(holder: SurfaceHolder, width: Int, height: Int) {
        synchronized(lock) {
            this.holder = holder
            this.width = width
            this.height = height
        }
        redraw()
    }

    /** The surface is going away: once this returns, nothing is drawn on it. */
    fun detach() {
        synchronized(lock) { holder = null }
    }

    fun setSeen(next: Boolean) {
        if (next == seen) return
        seen = next
        if (next) redraw()
    }

    /** How far along the home pages are, from 0 to 1, for the picture to follow them. */
    fun setOffset(next: Float) {
        if (next == offset) return
        offset = next
        redraw()
    }

    /**
     * Shows [picture] from now on, coming through the one before over [fadeMillis] (at once for
     * the first one, or with no fade). The renderer owns it from then on.
     */
    fun show(picture: Bitmap, fadeMillis: Int) {
        handler.post {
            if (released) {
                picture.recycle()
                return@post
            }
            val before = shown
            // One that was still coming through is let through at once.
            incoming?.let { half ->
                before?.recycle()
                shown = half
                incoming = null
            }
            if (shown == null || fadeMillis <= 0 || !seen) {
                shown?.recycle()
                shown = picture
            } else {
                incoming = picture
                this.fadeMillis = fadeMillis
                fadeFrom = 0L
            }
            again()
        }
    }

    /** Stops for good and gives back what it holds. */
    fun release() {
        released = true
        detach()
        handler.post {
            choreographer?.removeFrameCallback(frame)
            shown?.recycle()
            incoming?.recycle()
            shown = null
            incoming = null
            thread.quitSafely()
        }
    }

    private fun redraw() {
        handler.post { again() }
    }

    private fun again() {
        if (released || waiting) return
        val next = choreographer ?: return
        waiting = true
        next.postFrameCallback(frame)
    }

    private fun draw() {
        val coming = incoming
        var share = 1f
        if (coming != null) {
            val now = SystemClock.uptimeMillis()
            if (fadeFrom == 0L) fadeFrom = now
            share = ((now - fadeFrom) / fadeMillis.toFloat()).coerceIn(0f, 1f)
            if (share >= 1f) {
                shown?.recycle()
                shown = coming
                incoming = null
            }
        }
        synchronized(lock) {
            val target = holder ?: return
            if (!seen || released || width <= 0 || height <= 0) return
            val canvas = runCatching { target.lockHardwareCanvas() }.getOrNull()
                ?: runCatching { target.lockCanvas() }.getOrNull()
                ?: return
            try {
                paint(canvas, share)
            } finally {
                runCatching { target.unlockCanvasAndPost(canvas) }
            }
        }
        if (incoming != null) again()
    }

    private fun paint(canvas: Canvas, share: Float) {
        canvas.drawColor(Color.BLACK)
        shown?.let { lay(canvas, it, 255) }
        incoming?.let { lay(canvas, it, (share * 255).toInt()) }
    }

    /** [picture] as tall as the screen, the part of it where the pages are now. */
    private fun lay(canvas: Canvas, picture: Bitmap, alpha: Int) {
        val scale = height / picture.height.toFloat()
        val spare = (picture.width * scale - width).coerceAtLeast(0f)
        paint.alpha = alpha
        canvas.withTranslation(-spare * offset.coerceIn(0f, 1f), 0f) {
            canvas.scale(scale, scale)
            canvas.drawBitmap(picture, 0f, 0f, paint)
        }
    }
}

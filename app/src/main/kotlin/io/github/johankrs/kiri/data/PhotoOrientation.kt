package io.github.johankrs.kiri.data

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface

/** EXIF describes a horizontal flip followed by a clockwise rotation. Never decode twice. */
internal data class PhotoOrientation(val degrees: Int = 0, val mirrored: Boolean = false) {
    val sideways get() = degrees == 90 || degrees == 270

    /** Takes ownership of the sampled original and only allocates if a transform is necessary. */
    fun upright(raw: Bitmap): Bitmap {
        if (!mirrored && degrees == 0) return raw
        val transform = Matrix().apply {
            if (mirrored) setScale(-1f, 1f)
            postRotate(degrees.toFloat())
        }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, transform, true)
            .also { if (it !== raw) raw.recycle() }
    }

    companion object {
        fun read(exif: () -> ExifInterface): PhotoOrientation = runCatching {
            exif().let { PhotoOrientation(it.rotationDegrees, it.isFlipped) }
        }.getOrDefault(PhotoOrientation())
    }
}

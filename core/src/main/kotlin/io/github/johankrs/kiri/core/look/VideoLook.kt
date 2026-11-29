package io.github.johankrs.kiri.core.look

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * What Kiri knows of the person's video for the wallpaper ("Your video"): its size, how it is
 * turned, how long and how heavy it is. Kept beside the video as a line of text.
 */
data class VideoInfo(
    /** The id of the copy Kiri keeps: a new video, a new id. */
    val id: String,
    /** The size of its frames as stored, before [rotation]. */
    val width: Int,
    val height: Int,
    /** How far it is turned to be seen upright, in degrees: 0, 90, 180 or 270. */
    val rotation: Int = 0,
    val durationMillis: Long,
    val bytes: Long,
    /** Its kind of video, like "video/hevc". */
    val mime: String,
) {
    /** How wide it is seen, once turned upright. */
    val shownWidth: Int get() = if (rotation == 90 || rotation == 270) height else width

    /** How tall it is seen, once turned upright. */
    val shownHeight: Int get() = if (rotation == 90 || rotation == 270) width else height

    /** How sharp it is, in the words TVs use: "4K", "1080p", "720p"... */
    val sharpness: String get() {
        // By its shorter side, so a video held upright is named as it would be lying down.
        val short = minOf(shownWidth, shownHeight)
        val long = maxOf(shownWidth, shownHeight)
        return when {
            long >= 3800 || short >= 2100 -> "4K"
            short >= 1400 -> "1440p"
            short >= 1000 -> "1080p"
            short >= 700 -> "720p"
            else -> "${short}p"
        }
    }

    /** How many whole seconds it lasts; at least one. */
    val seconds: Int get() = max(1, ceil(durationMillis / 1000.0).toInt())

    /**
     * How large it is laid on a screen of [screenWidth] by [screenHeight] to cover all of it
     * from its middle, as a picture is: as large as the screen where it has the screen's shape,
     * larger on one side otherwise (what goes past the edges is not seen).
     */
    fun cover(screenWidth: Int, screenHeight: Int): Pair<Int, Int> {
        if (shownWidth <= 0 || shownHeight <= 0 || screenWidth <= 0 || screenHeight <= 0) return screenWidth to screenHeight
        val scale = maxOf(screenWidth / shownWidth.toFloat(), screenHeight / shownHeight.toFloat())
        val w = (shownWidth * scale).roundToInt()
        val h = (shownHeight * scale).roundToInt()
        // Within a pixel of the screen is the screen: no sliver of black at an edge.
        return (if (w - screenWidth <= 1) screenWidth else w) to (if (h - screenHeight <= 1) screenHeight else h)
    }

    /** As kept beside the video. */
    fun encode(): String = listOf(id, width, height, rotation, durationMillis, bytes, mime).joinToString(SEPARATOR)

    companion object {
        /** The largest video Kiri keeps: a short loop is far smaller, even in 4K. */
        const val MAX_BYTES = 300L * 1024 * 1024

        private const val SEPARATOR = ";"

        fun decode(text: String?): VideoInfo? {
            val parts = text?.trim()?.split(SEPARATOR) ?: return null
            if (parts.size != 7) return null
            return runCatching {
                VideoInfo(
                    id = parts[0].takeIf { it.isNotBlank() && it.all { c -> c.isLetterOrDigit() || c == '-' } }!!,
                    width = parts[1].toInt(),
                    height = parts[2].toInt(),
                    rotation = parts[3].toInt().let { Math.floorMod(it, 360) },
                    durationMillis = parts[4].toLong(),
                    bytes = parts[5].toLong(),
                    mime = parts[6],
                )
            }.getOrNull()?.takeIf { it.width > 0 && it.height > 0 }
        }
    }
}

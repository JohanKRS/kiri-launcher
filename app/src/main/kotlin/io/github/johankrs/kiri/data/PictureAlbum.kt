package io.github.johankrs.kiri.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import android.view.WindowManager
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.johankrs.kiri.isTelevision
import java.io.File
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The person's own pictures for the wallpaper ("Your pictures"). Kiri keeps a copy of each, no
 * larger than the screen needs, so a picture stays when the USB drive or the phone it came from
 * is gone. On a TV they are what the home screen shows behind the banners; on a phone or tablet,
 * what Kiri's live wallpaper turns through. With more than one they take turns (see
 * [WallpaperRotation]).
 *
 * There is one for the whole app.
 */
@Stable
class PictureAlbum private constructor(private val appContext: Context) {
    private val folder = File(appContext.filesDir, "album")
    private val index = File(folder, "index.txt")
    private val lock = Mutex()
    private val thumbnails = object : LruCache<String, ImageBitmap>(THUMBNAIL_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    private val kept = MutableStateFlow(readIndex())

    /** The pictures, by their ids, in the order the person added them. */
    val pictures: StateFlow<List<String>> = kept.asStateFlow()

    /** How large a picture is kept: as small as still covers this, on any side. */
    private val cover: Pair<Int, Int> by lazy {
        if (appContext.isTelevision()) {
            TV_WIDTH to TV_HEIGHT
        } else {
            // Held either way up, and wider than the screen when it travels with the pages.
            val bounds = runCatching { appContext.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds }.getOrNull()
            val longest = bounds?.let { max(it.width(), it.height()) }?.takeIf { it > 0 } ?: PHONE_SIDE
            longest to longest
        }
    }

    /** The file a picture is kept in. */
    fun file(id: String): File = File(folder, "$id.jpg")

    /** Keeps the picture at [uri]; its id, or null when it is not a picture. */
    suspend fun add(uri: Uri): String? = keep { appContext.contentResolver.openInputStream(uri) }

    /** Keeps the picture in [file] (one that arrived over the network), which is then deleted. */
    suspend fun add(file: File): String? = try {
        keep { file.inputStream() }
    } finally {
        file.delete()
    }

    /** Keeps every picture of [uris]; how many of them were pictures. */
    suspend fun addAll(uris: List<Uri>): Int = uris.count { add(it) != null }

    /** Lets the picture [id] go. */
    suspend fun remove(id: String) = removeAll(setOf(id))

    /** Lets every picture of [ids] go at once. */
    suspend fun removeAll(ids: Set<String>) {
        if (ids.isEmpty()) return
        withContext(Dispatchers.IO) {
            lock.withLock {
                val left = kept.value - ids
                writeIndex(left)
                for (id in ids) file(id).delete()
                thumbnails.snapshot().keys.filter { it.substringBefore('@') in ids }.forEach { thumbnails.remove(it) }
                kept.value = left
            }
        }
    }

    /**
     * The picture [id], read as small as it can be while it still covers [width] by [height]
     * (it is cut to fit by whoever draws it). Null when it is gone or cannot be read.
     */
    suspend fun load(id: String, width: Int, height: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val path = file(id).path
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sampleToCover(bounds.outWidth, bounds.outHeight, width, height) })
        }.getOrNull()
    }

    /** A small picture of [id], as small as still covers [width] by [height]; kept once made. */
    suspend fun thumbnail(id: String, width: Int, height: Int): ImageBitmap? {
        // Kept for each size asked: a tile and a preview of the screen want different ones.
        val key = "$id@${width}x$height"
        thumbnails.get(key)?.let { return it }
        return load(id, width, height)?.let { full ->
            val scale = max(width / full.width.toFloat(), height / full.height.toFloat()).coerceAtMost(1f)
            val small = if (scale < 1f) {
                Bitmap.createScaledBitmap(full, (full.width * scale).roundToInt().coerceAtLeast(1), (full.height * scale).roundToInt().coerceAtLeast(1), true)
                    .also { if (it !== full) full.recycle() }
            } else {
                full
            }
            small.asImageBitmap().also { thumbnails.put(key, it) }
        }
    }

    /** Reads, turns upright, shrinks and keeps a picture opened by [open] (which may be called more than once). */
    private suspend fun keep(open: () -> InputStream?): String? {
        val id = withContext(Dispatchers.IO) {
            lock.withLock {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                    val turn = open()?.use { input ->
                        runCatching { ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
                            .getOrDefault(ExifInterface.ORIENTATION_NORMAL)
                    }
                    val degrees = when (turn) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                    val sideways = degrees == 90f || degrees == 270f
                    val (coverWidth, coverHeight) = cover
                    // Read only as much of it as covers the screen: photos are far larger.
                    val sample = if (sideways) {
                        sampleToCover(bounds.outWidth, bounds.outHeight, coverHeight, coverWidth)
                    } else {
                        sampleToCover(bounds.outWidth, bounds.outHeight, coverWidth, coverHeight)
                    }
                    val raw = open()?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
                        ?: return@runCatching null
                    val upright = if (degrees == 0f) {
                        raw
                    } else {
                        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(degrees) }, true)
                            .also { if (it !== raw) raw.recycle() }
                    }
                    val scale = max(coverWidth / upright.width.toFloat(), coverHeight / upright.height.toFloat()).coerceAtMost(1f)
                    val fitted = if (scale < 1f) {
                        Bitmap.createScaledBitmap(upright, (upright.width * scale).roundToInt().coerceAtLeast(1), (upright.height * scale).roundToInt().coerceAtLeast(1), true)
                            .also { if (it !== upright) upright.recycle() }
                    } else {
                        upright
                    }
                    folder.mkdirs()
                    val id = newId()
                    val incoming = File(folder, "$id.incoming")
                    incoming.outputStream().use { fitted.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
                    fitted.recycle()
                    if (!incoming.renameTo(file(id))) {
                        incoming.delete()
                        return@runCatching null
                    }
                    val now = kept.value + id
                    writeIndex(now)
                    kept.value = now
                    id
                }.getOrNull()
            }
        }
        return id
    }

    private fun newId(): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        return System.currentTimeMillis().toString(36) + (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    private fun readIndex(): List<String> {
        if (!index.exists()) adoptOldPicture()
        return runCatching { index.readLines().map { it.trim() }.filter { it.isNotEmpty() && file(it).exists() } }.getOrDefault(emptyList())
    }

    private fun writeIndex(ids: List<String>) {
        folder.mkdirs()
        val next = File(folder, "index.next")
        next.writeText(ids.joinToString("\n"))
        next.renameTo(index)
    }

    /** The one picture chosen for the TV before there were several becomes the first of them. */
    private fun adoptOldPicture() {
        runCatching {
            val old = File(appContext.filesDir, "tv/wallpaper.jpg")
            if (!old.exists()) return
            folder.mkdirs()
            val id = newId()
            if (old.renameTo(file(id))) writeIndex(listOf(id))
        }
    }

    companion object {
        /** A TV's screen at its largest that matters for a picture behind banners. */
        private const val TV_WIDTH = 1920
        private const val TV_HEIGHT = 1080
        private const val PHONE_SIDE = 2400
        private const val QUALITY = 90
        /** The small pictures kept at once, in bytes: some 90 tiles of a grid. */
        private const val THUMBNAIL_BYTES = 20 * 1024 * 1024

        /** The largest power of two a picture of [width] by [height] can be read smaller by and still cover [coverWidth] by [coverHeight]. */
        internal fun sampleToCover(width: Int, height: Int, coverWidth: Int, coverHeight: Int): Int {
            // Nothing to cover: read it whole rather than ever smaller.
            if (coverWidth <= 0 || coverHeight <= 0) return 1
            var sample = 1
            while (width / (sample * 2) >= coverWidth && height / (sample * 2) >= coverHeight) sample *= 2
            return sample
        }

        @Volatile
        private var instance: PictureAlbum? = null

        fun of(context: Context): PictureAlbum = instance ?: synchronized(this) {
            instance ?: PictureAlbum(context.applicationContext).also { instance = it }
        }
    }
}

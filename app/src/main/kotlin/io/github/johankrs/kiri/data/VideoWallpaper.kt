package io.github.johankrs.kiri.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.runtime.Stable
import io.github.johankrs.kiri.core.look.VideoInfo
import io.github.johankrs.kiri.ui.live.VideoSource
import java.io.File
import kotlin.math.max
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** How keeping a video went. */
enum class VideoAdded {
    ADDED,

    /** It is not a video, or it cannot be read. */
    NOT_VIDEO,

    /** It is a video, but this device has no decoder for it (often a 4K one on a 1080p TV). */
    UNPLAYABLE,

    /** Larger than [VideoInfo.MAX_BYTES]. */
    TOO_LARGE,
}

/**
 * The person's video for the TV's wallpaper ("Your video"): one at a time, kept in Kiri's own
 * files so it stays when the phone it came from is gone. A new one takes the old one's place.
 *
 * Beside it Kiri keeps its first frame as a picture ([poster]), for the previews and for the
 * moment before the video itself shows; and what it knows of it ([VideoInfo]).
 *
 * There is one for the whole app.
 */
@Stable
class VideoWallpaper private constructor(private val appContext: Context) {
    private val folder = File(appContext.filesDir, "video")
    private val infoFile = File(folder, "video.txt")
    private val lock = Mutex()
    private val kept = MutableStateFlow(readInfo())

    /** The video now, or null when there is none. */
    val video: StateFlow<VideoInfo?> = kept.asStateFlow()

    /** The file [info]'s video is kept in. */
    fun file(info: VideoInfo): File = File(folder, "${info.id}.mp4")

    /** Where [info]'s video is played from. */
    fun source(info: VideoInfo): VideoSource {
        val path = file(info).path
        return VideoSource { it.setDataSource(path) }
    }

    /** Keeps the video at [uri] in place of the one before. */
    suspend fun add(uri: Uri): VideoAdded = withContext(Dispatchers.IO) {
        val incoming = File(appContext.cacheDir, "video-${System.nanoTime()}")
        val copied = runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                incoming.outputStream().use { output -> copyAtMost(input, output, VideoInfo.MAX_BYTES + 1) }
            } ?: -1L
        }.getOrDefault(-1L)
        when {
            copied < 0 -> {
                incoming.delete()
                VideoAdded.NOT_VIDEO
            }
            copied > VideoInfo.MAX_BYTES -> {
                incoming.delete()
                VideoAdded.TOO_LARGE
            }
            else -> add(incoming)
        }
    }

    /** Keeps the video in [file] (one that arrived over the network) in place of the one before; [file] is then gone. */
    suspend fun add(file: File): VideoAdded = withContext(Dispatchers.IO) {
        try {
            lock.withLock { keep(file) }
        } finally {
            file.delete()
        }
    }

    /** Lets the video go. */
    suspend fun remove() {
        withContext(Dispatchers.IO) {
            lock.withLock {
                val old = kept.value ?: return@withLock
                infoFile.delete()
                kept.value = null
                file(old).delete()
                poster(old).delete()
            }
        }
    }

    /** The first frame of [info]'s video, as small as still covers [width] by [height]; null when it cannot be read. */
    suspend fun poster(info: VideoInfo, width: Int, height: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val path = poster(info).path
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            val sample = PictureAlbum.sampleToCover(bounds.outWidth, bounds.outHeight, width, height)
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    private fun poster(info: VideoInfo): File = File(folder, "${info.id}.jpg")

    private fun keep(file: File): VideoAdded {
        val bytes = file.length()
        if (bytes <= 0) return VideoAdded.NOT_VIDEO
        if (bytes > VideoInfo.MAX_BYTES) return VideoAdded.TOO_LARGE
        val read = read(file) ?: return VideoAdded.NOT_VIDEO
        val (format, info) = read
        // A video this device cannot decode would be a black screen: refused now, not later.
        val decodable = runCatching { MediaCodecList(MediaCodecList.REGULAR_CODECS).findDecoderForFormat(format) != null }.getOrDefault(false)
        if (!decodable) return VideoAdded.UNPLAYABLE
        val id = newId()
        val sized = info.copy(id = id, bytes = bytes)
        folder.mkdirs()
        val posterMade = makePoster(file, poster(sized))
        if (!posterMade) return VideoAdded.NOT_VIDEO
        if (!file.renameTo(file(sized))) {
            runCatching { file.copyTo(file(sized), overwrite = true) }.onFailure {
                poster(sized).delete()
                return VideoAdded.NOT_VIDEO
            }
        }
        val old = kept.value
        val next = File(folder, "video.next")
        next.writeText(sized.encode())
        next.renameTo(infoFile)
        kept.value = sized
        if (old != null) {
            file(old).delete()
            poster(old).delete()
        }
        return VideoAdded.ADDED
    }

    /** The format of [file]'s video and what Kiri keeps of it; null when it has no video. */
    private fun read(file: File): Pair<MediaFormat, VideoInfo>? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(file.path)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: return null
            val format = extractor.getTrackFormat(track)
            val width = format.getInteger(MediaFormat.KEY_WIDTH)
            val height = format.getInteger(MediaFormat.KEY_HEIGHT)
            if (width <= 0 || height <= 0) return null
            val rotation = if (format.containsKey(MediaFormat.KEY_ROTATION)) format.getInteger(MediaFormat.KEY_ROTATION) else 0
            val duration = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) / 1000 else 0L
            format to VideoInfo(
                id = "new",
                width = width,
                height = height,
                rotation = Math.floorMod(rotation, 360),
                durationMillis = duration,
                bytes = file.length(),
                mime = format.getString(MediaFormat.KEY_MIME).orEmpty(),
            )
        } catch (_: Exception) {
            null
        } finally {
            extractor.release()
        }
    }

    /** Keeps the video's first frame, upright and no larger than a 1080p screen. */
    private fun makePoster(video: File, into: File): Boolean = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(video.path)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val frame = if (max(width, height) > POSTER_SIDE) {
                // Within a square, whichever way it is turned: the frame keeps its shape.
                retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, POSTER_SIDE, POSTER_SIDE)
            } else {
                retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } ?: return@runCatching false
            val next = File(into.parentFile, into.name + ".next")
            next.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, POSTER_QUALITY, it) }
            frame.recycle()
            next.renameTo(into)
        } finally {
            retriever.release()
        }
    }.getOrDefault(false)

    private fun readInfo(): VideoInfo? = runCatching {
        VideoInfo.decode(infoFile.takeIf { it.exists() }?.readText())?.takeIf { file(it).exists() }
    }.getOrNull()

    private fun newId(): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        return System.currentTimeMillis().toString(36) + (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    companion object {
        /** The longest side of the first frame kept: as sharp as the TV's screen is drawn. */
        private const val POSTER_SIDE = 1920
        private const val POSTER_QUALITY = 88

        /** Copies up to [limit] bytes; how many there were, up to that. */
        private fun copyAtMost(input: java.io.InputStream, output: java.io.OutputStream, limit: Long): Long {
            val buffer = ByteArray(256 * 1024)
            var total = 0L
            while (total < limit) {
                val read = input.read(buffer, 0, minOf(buffer.size.toLong(), limit - total).toInt())
                if (read < 0) break
                output.write(buffer, 0, read)
                total += read
            }
            return total
        }

        @Volatile
        private var instance: VideoWallpaper? = null

        fun of(context: Context): VideoWallpaper = instance ?: synchronized(this) {
            instance ?: VideoWallpaper(context.applicationContext).also { instance = it }
        }
    }
}

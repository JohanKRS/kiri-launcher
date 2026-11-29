package io.github.johankrs.kiri.ui.live

import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.view.Choreographer
import android.view.Surface
import kotlin.math.max
import kotlin.math.roundToLong

/** Where a video is read from: opens it into a [MediaExtractor]. */
fun interface VideoSource {
    fun open(extractor: MediaExtractor)
}

/** What a [VideoLoop] found out about the video it plays, for whoever shows it. */
data class VideoFacts(
    val width: Int,
    val height: Int,
    val mime: String,
    val decoder: String,
    val hardware: Boolean,
)

/**
 * Plays a short video over and over on a surface, with no sound and no seam: when the clip
 * ends, it is read again from its start while the decoder carries on, each pass a little later
 * in time than the one before, so the last frame is followed by the first as by any other. The
 * decoder is never stopped or flushed for it, which is what makes other players pause there.
 *
 * Decoded by the device's own video decoder, which on a TV is a part of the chip made for it:
 * the processor only reads the file and says when each frame is due. Each frame is handed to
 * the screen ahead of time, with the moment it is due snapped to the screen's own beat (see
 * [VsyncClock]), so a 30 frames a second clip on a 60 Hz screen shows each frame for exactly
 * two refreshes.
 *
 * [play] starts on a thread of its own; [stop] ends it and gives the decoder back at once, so
 * an app opened next (a video app above all) finds it free. Nothing is kept between the two.
 */
class VideoLoop(private val name: String) {
    private val lock = Object()
    private var session: Session? = null

    /** Told on the main thread once the first frame is on the surface, with what the video is. */
    @Volatile var onShowing: ((VideoFacts) -> Unit)? = null

    /** Told on the main thread when the video cannot be played here. */
    @Volatile var onFailed: ((Throwable) -> Unit)? = null

    /** Counts kept for measuring: frames shown and frames that came too late and were let go. */
    @Volatile var shown = 0L
        private set

    @Volatile var dropped = 0L
        private set

    /** Plays [source] on [surface] until [stop], from its start. One already playing stops first. */
    fun play(source: VideoSource, surface: Surface) {
        synchronized(lock) {
            session?.end()
            session = Session(source, surface).also { it.start() }
        }
    }

    /** Stops and lets the decoder go, before returning: the surface can go right after. */
    fun stop() {
        synchronized(lock) {
            session?.end()
            session = null
        }
    }

    private inner class Session(private val source: VideoSource, private val surface: Surface) : Thread("kiri-video-$name") {
        @Volatile private var running = true

        fun end() {
            running = false
            interrupt()
            // The decoder lets go of the surface within a few milliseconds of hearing it.
            runCatching { join(JOIN_MILLIS) }
        }

        override fun run() {
            Process.setThreadPriority(Process.THREAD_PRIORITY_DISPLAY)
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            try {
                source.open(extractor)
                val track = (0 until extractor.trackCount).firstOrNull {
                    extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
                } ?: error("no video in it")
                extractor.selectTrack(track)
                val format = extractor.getTrackFormat(track)
                val mime = format.getString(MediaFormat.KEY_MIME)!!
                val named = runCatching { MediaCodecList(MediaCodecList.REGULAR_CODECS).findDecoderForFormat(format) }.getOrNull()
                val decoder = if (named != null) MediaCodec.createByCodecName(named) else MediaCodec.createDecoderByType(mime)
                codec = decoder
                decoder.configure(format, surface, null, 0)
                decoder.start()
                val facts = VideoFacts(
                    width = format.getInteger(MediaFormat.KEY_WIDTH),
                    height = format.getInteger(MediaFormat.KEY_HEIGHT),
                    mime = mime,
                    decoder = decoder.name,
                    hardware = runCatching { decoder.codecInfo.isHardwareAccelerated }.getOrDefault(false),
                )
                loop(extractor, decoder, facts, format)
            } catch (_: InterruptedException) {
                // Stopped while waiting for a frame's moment.
            } catch (failure: Throwable) {
                if (running) main.post { onFailed?.invoke(failure) }
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }
        }

        private fun loop(extractor: MediaExtractor, codec: MediaCodec, facts: VideoFacts, format: MediaFormat) {
            val clock = VsyncClock.get()
            clock.hold()
            try {
                feed(extractor, codec, facts, format, clock)
            } finally {
                clock.letGo()
            }
        }

        private fun feed(extractor: MediaExtractor, codec: MediaCodec, facts: VideoFacts, format: MediaFormat, clock: VsyncClock) {
            val info = MediaCodec.BufferInfo()
            val stated = if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE) }.getOrNull()
            } else {
                null
            }
            // How much later each pass is than the one before: the clip's length, from its first
            // frame to just after its last. Known once the first pass has been read through.
            var passLength = -1L
            var offset = 0L
            var first = Long.MAX_VALUE
            var last = Long.MIN_VALUE
            var samples = 0
            var basePts = -1L
            var baseNanos = 0L
            var late = 0
            var told = false
            while (running) {
                val input = codec.dequeueInputBuffer(WAIT_US)
                if (input >= 0) {
                    val buffer = codec.getInputBuffer(input)!!
                    var size = extractor.readSampleData(buffer, 0)
                    if (size < 0) {
                        // The end: from the start again, carrying on in time.
                        if (passLength < 0) {
                            val frame = when {
                                stated != null && stated > 0 -> 1_000_000L / stated
                                samples > 1 -> (last - first) / (samples - 1)
                                else -> DEFAULT_FRAME_US
                            }
                            passLength = max(1L, last - first + frame)
                        }
                        offset += passLength
                        extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                        size = extractor.readSampleData(buffer, 0)
                    }
                    if (size < 0) {
                        // Nothing to read even from the start.
                        codec.queueInputBuffer(input, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        return
                    }
                    val time = extractor.sampleTime
                    if (passLength < 0) {
                        first = minOf(first, time)
                        last = maxOf(last, time)
                        samples++
                    }
                    codec.queueInputBuffer(input, 0, size, time + offset, 0)
                    extractor.advance()
                }
                val output = codec.dequeueOutputBuffer(info, WAIT_US)
                if (output < 0) continue
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                val now = System.nanoTime()
                if (basePts < 0) {
                    basePts = info.presentationTimeUs
                    // From a refresh of the screen: each frame then falls on one, and not
                    // between two, where the smallest delay would make it slip to the next.
                    baseNanos = clock.nearest(now + START_LEAD_NANOS)
                }
                // When it should be seen, and when to hand it over for that.
                val target = baseNanos + (info.presentationTimeUs - basePts) * 1000
                var due = clock.snap(target)
                if (target < now - LATE_NANOS) {
                    codec.releaseOutputBuffer(output, false)
                    dropped++
                    // Far behind (the device was busy for a moment): carry on from now instead
                    // of rushing through the frames it missed.
                    if (++late >= LATE_IN_A_ROW) {
                        basePts = -1L
                        late = 0
                    }
                    continue
                }
                late = 0
                // Handed over a little ahead of its moment, not long before: the screen keeps
                // only a few frames, and the newest decoded one waits here meanwhile.
                val wait = due - now - AHEAD_NANOS
                if (wait > 0) {
                    sleep(wait / 1_000_000, (wait % 1_000_000).toInt())
                    due = clock.snap(target)
                }
                codec.releaseOutputBuffer(output, due)
                shown++
                if (!told) {
                    told = true
                    main.postDelayed({ if (running) onShowing?.invoke(facts) }, max(0L, (due - System.nanoTime()) / 1_000_000))
                }
            }
        }
    }

    private companion object {
        val main = Handler(Looper.getMainLooper())
        const val WAIT_US = 5_000L
        const val JOIN_MILLIS = 500L
        const val DEFAULT_FRAME_US = 33_333L
        const val START_LEAD_NANOS = 60_000_000L
        const val AHEAD_NANOS = 40_000_000L
        const val LATE_NANOS = 12_000_000L
        const val LATE_IN_A_ROW = 4
    }
}

/**
 * The screen's beat, as Android's frame clock tells it: when a refresh came and how long one
 * lasts. Asked again about twice a second on a thread of its own while a video plays, which is
 * all it takes to stay in step, so following it costs next to nothing; nothing at all otherwise.
 */
class VsyncClock private constructor() {
    @Volatile private var lastVsync = 0L
    @Volatile private var period = 16_666_667L
    private val thread = HandlerThread("kiri-vsync", Process.THREAD_PRIORITY_DEFAULT).apply { start() }
    private val handler = Handler(thread.looper)
    private val choreographer: Choreographer by lazy { Choreographer.getInstance() }

    // Only on the clock's thread.
    private var previous = 0L
    private var measured = false
    private var users = 0

    private val again: Runnable = Runnable { if (users > 0) choreographer.postFrameCallback(sample) }

    private val sample: Choreographer.FrameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(nanos: Long) {
            if (previous != 0L) {
                val gap = nanos - previous
                // Two refreshes in a row tell how long one lasts; a refresh missed between
                // them makes it look twice as long, and is let go once a true one is seen.
                if (gap in 4_000_000L..50_000_000L && (!measured || gap < period * 3 / 2)) {
                    period = gap
                    measured = true
                }
            }
            lastVsync = nanos
            if (previous == 0L) {
                previous = nanos
                if (users > 0) choreographer.postFrameCallback(this)
            } else {
                previous = 0L
                handler.postDelayed(again, SAMPLE_MILLIS)
            }
        }
    }

    /** Starts following the beat, for one more video. */
    fun hold() {
        handler.post {
            users++
            if (users == 1) {
                previous = 0L
                handler.removeCallbacks(again)
                choreographer.postFrameCallback(sample)
            }
        }
    }

    /** One video less; with none, the clock stops asking. */
    fun letGo() {
        handler.post {
            users = max(0, users - 1)
            if (users == 0) {
                handler.removeCallbacks(again)
                choreographer.removeFrameCallback(sample)
            }
        }
    }

    /**
     * The moment to hand over a frame due at [nanos] so that it shows at the refresh nearest to
     * it: a little before that refresh, so the screen surely takes it then.
     */
    fun snap(nanos: Long): Long {
        if (lastVsync == 0L) return nanos
        return nearest(nanos) - period * 8 / 10
    }

    /** The refresh of the screen nearest to [nanos]. */
    fun nearest(nanos: Long): Long {
        val beat = period
        val from = lastVsync
        if (from == 0L) return nanos
        val count = ((nanos - from).toDouble() / beat).roundToLong()
        return from + count * beat
    }

    companion object {
        private const val SAMPLE_MILLIS = 500L

        @Volatile private var instance: VsyncClock? = null

        fun get(): VsyncClock = instance ?: synchronized(this) { instance ?: VsyncClock().also { instance = it } }
    }
}

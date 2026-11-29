package io.github.johankrs.kiri.ui.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.johankrs.kiri.data.VideoWallpaper
import io.github.johankrs.kiri.ui.live.VideoSurface

/**
 * The person's video behind the TV's home screen ([VideoWallpaper]), over and over and without
 * sound, while the home screen is [running] and seen. A [small] one (the preview in the
 * settings) shows its first frame, still.
 *
 * Light on purpose: the video goes to the TV's own video path on a surface of its own (see
 * [VideoSurface]), and the window over it is not drawn again while it plays. The glass is only
 * tinted over it, as over a live wallpaper, since blurring it would mean blurring every frame.
 *
 * Its first frame, kept as a picture, shows wherever the video does not: in the preview, while
 * the video starts (it starts from that frame, so nothing jumps when it takes over), and after
 * an app was open.
 */
@Composable
internal fun TvVideo(running: Boolean, small: Boolean) {
    val context = LocalContext.current
    val videos = remember(context) { VideoWallpaper.of(context) }
    val video by videos.video.collectAsState()
    var size by remember { mutableStateOf(IntSize.Zero) }
    var showing by remember { mutableStateOf(false) }
    val now = video
    val poster by produceState<ImageBitmap?>(null, now?.id, size) {
        value = if (now == null || size.width <= 0 || size.height <= 0) {
            null
        } else {
            videos.poster(now, size.width, size.height)?.asImageBitmap()?.also { it.prepareToDraw() }
        }
    }
    // Gone at once when the video stops (an app opens over it), slowly when it starts.
    val cover by animateFloatAsState(
        targetValue = if (showing && !small) 0f else 1f,
        animationSpec = tween(if (showing) POSTER_FADE_MILLIS else 0),
        label = "videoPoster",
    )
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it },
    ) {
        if (now != null && !small) {
            VideoSurface(
                info = now,
                source = videos.source(now),
                running = running,
                onShowing = { showing = it },
            )
        }
        if (cover > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    // Drawn once into its own layer; while it fades, only that layer's opacity changes.
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        alpha = cover
                    }
                    .drawBehind {
                        val picture = poster
                        if (picture == null) ownFallback() else posterCover(picture)
                    },
            )
        }
        // The shade that keeps the writing readable, along the top and the bottom only.
        Box(
            Modifier
                .fillMaxSize()
                .kept()
                .drawBehind { wallpaperShade() },
        )
    }
}

/** [image] over the whole screen from its middle, as the video lays itself. */
private fun DrawScope.posterCover(image: ImageBitmap) {
    val w = size.width
    val h = size.height
    val scale = maxOf(w / image.width, h / image.height)
    val sw = (w / scale).toInt().coerceIn(1, image.width)
    val sh = (h / scale).toInt().coerceIn(1, image.height)
    drawImage(
        image,
        srcOffset = IntOffset((image.width - sw) / 2, (image.height - sh) / 2),
        srcSize = IntSize(sw, sh),
        dstSize = IntSize(w.toInt(), h.toInt()),
        filterQuality = FilterQuality.Medium,
    )
}

/** How long the first frame takes to give way to the video once it plays. */
private const val POSTER_FADE_MILLIS = 250

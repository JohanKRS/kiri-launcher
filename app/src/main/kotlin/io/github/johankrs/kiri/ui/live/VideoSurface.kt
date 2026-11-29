package io.github.johankrs.kiri.ui.live

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.johankrs.kiri.core.look.VideoInfo

/**
 * The person's video filling the screen behind everything, over and over, on a surface of its
 * own (see [VideoLoop]): the screen lays it under the window as it does any video, and on a TV
 * that is the chip's own video path, at the screen's own sharpness. Nothing of the window is
 * drawn again while it plays.
 *
 * It plays only while [running] and the screen is in front. The rest of the time the decoder is
 * let go, for whatever app opens next; [onShowing] says when frames are on screen and when they
 * are not, for the picture of its first frame to be shown in the meantime.
 *
 * It covers the screen from its middle, as a picture does: one of another shape goes past two
 * edges ([VideoInfo.cover]).
 */
@Composable
fun VideoSurface(
    info: VideoInfo,
    source: VideoSource,
    running: Boolean,
    onShowing: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val loop = remember { VideoLoop("tv") }
    val told by rememberUpdatedState(onShowing)
    DisposableEffect(loop) {
        loop.onShowing = { told(true) }
        loop.onFailed = { told(false) }
        onDispose {
            loop.onShowing = null
            loop.onFailed = null
            loop.stop()
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumed by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ -> resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val player = remember { Player(loop) { told(false) } }
    AndroidView(
        factory = { context ->
            SurfaceView(context).apply {
                holder.addCallback(
                    object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            player.holder = holder
                        }

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            player.holder = null
                        }
                    },
                )
            }
        },
        update = { player.want(if (running && resumed) info.id to source else null) },
        modifier = modifier.layout { measurable, constraints ->
            val screenWidth = constraints.maxWidth
            val screenHeight = constraints.maxHeight
            val (width, height) = info.cover(screenWidth, screenHeight)
            val placeable = measurable.measure(Constraints.fixed(width, height))
            layout(screenWidth, screenHeight) {
                placeable.place((screenWidth - width) / 2, (screenHeight - height) / 2)
            }
        },
    )
}

/**
 * Plays what is wanted on the surface, when there is one: the two come and go apart (the
 * surface goes with the window when an app opens, and comes back with it), and the video plays
 * only while both are there.
 */
private class Player(private val loop: VideoLoop, private val stopped: () -> Unit) {
    private var wanted: Pair<String, VideoSource>? = null
    private var playing: String? = null

    var holder: SurfaceHolder? = null
        set(value) {
            field = value
            settle()
        }

    fun want(next: Pair<String, VideoSource>?) {
        if (next?.first == wanted?.first) return
        wanted = next
        settle()
    }

    private fun settle() {
        val target = holder
        val next = wanted
        val id = if (target != null && next != null) next.first else null
        if (id == playing) return
        if (playing != null) {
            loop.stop()
            stopped()
        }
        playing = id
        if (target != null && next != null) loop.play(next.second, target.surface)
    }
}

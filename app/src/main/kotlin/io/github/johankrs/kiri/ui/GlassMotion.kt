package io.github.johankrs.kiri.ui

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import io.github.johankrs.kiri.core.look.GlassBevel
import io.github.johankrs.kiri.core.look.GlassShine
import io.github.johankrs.kiri.core.look.IconShape
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * How the icons of one surface are being moved, for them to answer as tiles of glass would:
 * they lean a little with the movement and catch the light, and come to rest when it stops.
 *
 * Whatever scrolls the icons tells [moved] how far. [lean] follows the speed of that, softly,
 * and is only ever read while drawing: nothing is composed or measured again because of it.
 * While nothing moves, nothing runs.
 */
@Stable
class GlassMotion internal constructor(
    /** The icons move sideways (the pages of the home screen) and not up and down (the drawer). */
    val horizontal: Boolean,
    private val scope: CoroutineScope,
    /** The speed, in pixels a millisecond, at which the icons lean all the way. */
    private val fullSpeed: Float,
) {
    /** From -1 to 1: how far the icons lean, and to which side. 0 at rest. */
    var lean by mutableFloatStateOf(0f)
        private set

    // How far the icons were moved since the last frame, in pixels.
    private var pending = 0f
    private var settling: Job? = null

    /** The icons were moved by [deltaPx] along the way they scroll. */
    fun moved(deltaPx: Float) {
        if (deltaPx == 0f || fullSpeed <= 0f) return
        pending += deltaPx
        if (settling?.isActive != true) settling = scope.launch { settle() }
    }

    /** Leans with the movement frame by frame, and ends once the icons are back at rest. */
    private suspend fun settle() {
        var value = lean
        var speed = 0f
        var frame = withFrameNanos { it }
        // What moved before the first frame has no time to be measured against.
        pending = 0f
        while (true) {
            val now = withFrameNanos { it }
            val seconds = ((now - frame) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
            frame = now
            val target = (pending / (seconds * 1000f) / fullSpeed).coerceIn(-1f, 1f)
            pending = 0f
            // A spring pulls the lean towards the speed: it lags a little and settles softly.
            speed += ((target - value) * STIFFNESS - speed * DAMPING) * seconds
            value += speed * seconds
            if (target == 0f && abs(value) < AT_REST && abs(speed) < AT_REST * 10f) {
                lean = 0f
                return
            }
            lean = value.coerceIn(-1.2f, 1.2f)
        }
    }

    private companion object {
        const val STIFFNESS = 400f
        const val DAMPING = 24f
        const val AT_REST = 0.004f
    }
}

/** The movement the icons below this point answer to, or null where they stay still. */
val LocalGlassMotion = staticCompositionLocalOf<GlassMotion?> { null }

/** A [GlassMotion] for icons that scroll sideways ([horizontal]) or up and down. */
@Composable
internal fun rememberGlassMotion(horizontal: Boolean): GlassMotion {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    return remember(horizontal, scope, density) { GlassMotion(horizontal, scope, FULL_SPEED_DP_PER_MS * density) }
}

/** A quick but ordinary scroll: about a screen and a half in a second. */
private const val FULL_SPEED_DP_PER_MS = 1.5f

/**
 * Leans this icon with [motion], as far as [shine] says: its face turns a little the way it
 * moves, up while a list moves up, left while pages move left. A positive rotation about X
 * takes the top edge away, about Y the right edge away.
 */
internal fun Modifier.glassTilt(motion: GlassMotion, shine: GlassShine): Modifier = graphicsLayer {
    val lean = motion.lean
    if (lean != 0f) {
        if (motion.horizontal) rotationY = -lean * shine.tiltDegrees else rotationX = lean * shine.tiltDegrees
    }
}

private data class TiltKey(
    val size: Int,
    val shape: IconShape,
    val tile: GlassBevel.Tile,
    val horizontal: Boolean,
    val shine: GlassShine,
)

/**
 * The light icons catch as they lean (see [GlassBevel.tiltLight]), one pair of pictures for
 * every size, shape and tile, made away from the main thread the first time they are wanted.
 * Until one is ready the icons lean without it.
 */
private object TiltLights {
    private class Pair(val forward: ImageBitmap, val backward: ImageBitmap)

    private val made = LruCache<TiltKey, Pair>(6)
    private val asked = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<TiltKey, Boolean>())
    private val maker = Executors.newSingleThreadExecutor { Thread(it, "kiri-tilt-light").apply { isDaemon = true } }

    fun forward(key: TiltKey, forward: Boolean): ImageBitmap? {
        val pair = made.get(key)
        if (pair == null) {
            if (asked.add(key)) {
                maker.execute {
                    val light = GlassBevel.tiltLight(key.size, key.shape, key.tile, key.horizontal, key.shine.tiltDegrees, key.shine.glow)
                    fun picture(pixels: IntArray) =
                        Bitmap.createBitmap(pixels, light.size, light.size, Bitmap.Config.ARGB_8888).asImageBitmap()
                    made.put(key, Pair(picture(light.forward), picture(light.backward)))
                    asked.remove(key)
                }
            }
            return null
        }
        return if (forward) pair.forward else pair.backward
    }
}

/**
 * The light that an icon of [shape], a tile of glass as [tile] says, catches while it leans
 * with [motion]: the edge that turns to the light shines and the other dims, and a soft window
 * shows on the face, as bright as [shine] says at full lean and gone at rest. It is the same
 * light the tile has at rest, only met at another angle, not a band passing over it.
 */
internal fun Modifier.glassLight(motion: GlassMotion, shine: GlassShine, shape: IconShape, tile: GlassBevel.Tile): Modifier =
    if (shine.glow <= 0f || shine.tiltDegrees <= 0f) this else drawWithCache {
        val side = size.width.roundToInt()
        val key = TiltKey(side, shape, tile, motion.horizontal, shine)
        val whole = IntSize(side, size.height.roundToInt())
        onDrawWithContent {
            drawContent()
            val lean = motion.lean
            val amount = min(1f, abs(lean))
            if (amount > 0.004f && side > 0) {
                val light = TiltLights.forward(key, lean > 0f) ?: return@onDrawWithContent
                drawImage(image = light, dstSize = whole, alpha = amount, filterQuality = FilterQuality.Low)
            }
        }
    }

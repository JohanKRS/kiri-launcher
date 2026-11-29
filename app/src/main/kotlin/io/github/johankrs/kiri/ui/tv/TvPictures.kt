package io.github.johankrs.kiri.ui.tv

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.johankrs.kiri.core.look.BoxBlur
import io.github.johankrs.kiri.core.look.RotationLook
import io.github.johankrs.kiri.data.PictureAlbum
import io.github.johankrs.kiri.data.SettingsStore
import io.github.johankrs.kiri.data.WallpaperRotation
import io.github.johankrs.kiri.ui.theme.Backdrop
import io.github.johankrs.kiri.ui.theme.BackdropTurn
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * One of the person's pictures on screen, and how far it has come through the one before;
 * [frosted] is the same blurred, for the glass over it, when there is glass to show it.
 */
@Stable
private class ShownPicture(
    val id: String,
    val image: ImageBitmap,
    val frosted: ImageBitmap?,
    val fade: Animatable<Float, AnimationVector1D>,
)

/**
 * The person's pictures behind the TV's home screen, taking turns as [WallpaperRotation] says
 * while the home screen is [running] and seen. A [small] one (the preview in the settings)
 * shows the picture of now and never turns.
 *
 * Light on purpose: each picture is drawn once into a layer of its own and only laid down at
 * every frame, as a still wallpaper is (see `kept`). While one turns into the next, two layers
 * are on screen and only the new one's opacity changes; once it is through, the old one goes.
 *
 * With [frost], the glass over the pictures shows them blurred. Each is blurred once, small
 * and away from the screen's thread, as soon as it is read and before it starts to come in;
 * while it comes in, the glass lays its blurred copy over the one before as far as the picture
 * has come, and nothing is blurred while it moves.
 */
@Composable
internal fun TvPictures(running: Boolean, small: Boolean, frost: Backdrop? = null) {
    val context = LocalContext.current
    val album = remember(context) { PictureAlbum.of(context) }
    val rotation = remember(context) { WallpaperRotation.of(context) }
    val store = remember(context) { SettingsStore.of(context) }
    val look by remember(store) { store.pictureLook().map { it.rotation }.distinctUntilChanged() }
        .collectAsState(RotationLook())
    val lookNow by rememberUpdatedState(look)
    val now by rotation.current.collectAsState(rotation.now())

    if (running && !small) {
        // The pictures take turns only while the home screen is seen: never with the screen
        // off or an app open, and a picture whose time came meanwhile makes way on coming back.
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(rotation, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { rotation.turn({ lookNow }) }
        }
    }

    val blur = LocalTvUnits.current.px(TV_FROST_BLUR)
    var size by remember { mutableStateOf(IntSize.Zero) }
    var layers by remember { mutableStateOf(emptyList<ShownPicture>()) }
    LaunchedEffect(now, size, frost) {
        val id = now
        if (id == null) {
            layers = emptyList()
            frost?.turning = null
            frost?.image = null
            return@LaunchedEffect
        }
        if (layers.isEmpty()) frost?.image = null
        val shown = layers.lastOrNull()
        if (size.width <= 0 || size.height <= 0 || shown?.id == id) return@LaunchedEffect
        val image = if (small) {
            album.thumbnail(id, size.width, size.height)
        } else {
            album.load(id, size.width, size.height)?.asImageBitmap()
        } ?: return@LaunchedEffect
        val screen = size
        val frosted = if (frost == null) null else withContext(Dispatchers.Default) { frostedCopy(image, screen, blur) }
        // One turning into the next when a new one comes meanwhile is let through at once.
        shown?.fade?.snapTo(1f)
        val millis = lookNow.fade.millis
        val incoming = ShownPicture(id, image, frosted, Animatable(if (shown == null || millis == 0 || small) 1f else 0f))
        layers = layers.takeLast(1) + incoming
        if (incoming.fade.value < 1f) {
            if (frost != null && frosted != null) {
                frost.image = shown?.frosted
                frost.turning = BackdropTurn(frosted) { incoming.fade.value }
            }
            incoming.fade.animateTo(1f, tween(millis, easing = LinearEasing))
        }
        if (frost != null) {
            frost.image = frosted
            frost.turning = null
        }
        layers = listOf(incoming)
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it },
    ) {
        if (layers.isEmpty()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .kept()
                    .drawBehind {
                        ownFallback()
                        drawRect(STILL_SHADE)
                    },
            )
        }
        for (layer in layers) {
            key(layer.id) {
                Box(
                    Modifier
                        .fillMaxSize()
                        // Drawn once into its own layer; while it fades in, only that layer's
                        // opacity changes from frame to frame.
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            alpha = layer.fade.value
                        }
                        .drawBehind { cover(layer.image) },
                )
            }
        }
    }
}

/**
 * [image] as [cover] lays it on a screen of [screen] px, small and blurred by about [blurPx],
 * for the glass over it: the same picture under it, the same shade. Takes a few milliseconds;
 * call it away from the screen's thread.
 */
private fun frostedCopy(image: ImageBitmap, screen: IntSize, blurPx: Float): ImageBitmap {
    // The more it is blurred, the less of it is needed: as the phone's glass, at most an eighth.
    val shrink = (blurPx / 4f).coerceIn(2f, 8f)
    val width = (screen.width / shrink).roundToInt().coerceAtLeast(1)
    val height = (screen.height / shrink).roundToInt().coerceAtLeast(1)
    val small = ImageBitmap(width, height)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(small), Size(width.toFloat(), height.toFloat())) {
        cover(image)
    }
    val pixels = IntArray(width * height)
    small.readPixels(pixels)
    // Three passes of this reach look like a lens blur of about twice the reach.
    BoxBlur.blur(pixels, width, height, radius = (blurPx / shrink / 2f).roundToInt().coerceAtLeast(1))
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap().also { it.prepareToDraw() }
}

/** [image] over the whole screen from its middle, a little darker, with the shade of a still wallpaper. */
private fun DrawScope.cover(image: ImageBitmap) {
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
    drawRect(Color(0x1F000000))
    drawRect(STILL_SHADE)
}

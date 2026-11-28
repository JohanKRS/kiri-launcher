package io.github.johankrs.kiri.ui.tv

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
import androidx.compose.ui.graphics.Color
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.johankrs.kiri.core.look.RotationLook
import io.github.johankrs.kiri.data.PictureAlbum
import io.github.johankrs.kiri.data.SettingsStore
import io.github.johankrs.kiri.data.WallpaperRotation
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** One of the person's pictures on screen, and how far it has come through the one before. */
@Stable
private class ShownPicture(val id: String, val image: ImageBitmap, val fade: Animatable<Float, AnimationVector1D>)

/**
 * The person's pictures behind the TV's home screen, taking turns as [WallpaperRotation] says
 * while the home screen is [running] and seen. A [small] one (the preview in the settings)
 * shows the picture of now and never turns.
 *
 * Light on purpose: each picture is drawn once into a layer of its own and only laid down at
 * every frame, as a still wallpaper is (see `kept`). While one turns into the next, two layers
 * are on screen and only the new one's opacity changes; once it is through, the old one goes.
 */
@Composable
internal fun TvPictures(running: Boolean, small: Boolean) {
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

    var size by remember { mutableStateOf(IntSize.Zero) }
    var layers by remember { mutableStateOf(emptyList<ShownPicture>()) }
    LaunchedEffect(now, size) {
        val id = now
        if (id == null) {
            layers = emptyList()
            return@LaunchedEffect
        }
        if (size.width <= 0 || size.height <= 0 || layers.lastOrNull()?.id == id) return@LaunchedEffect
        val image = if (small) {
            album.thumbnail(id, size.width, size.height)
        } else {
            album.load(id, size.width, size.height)?.asImageBitmap()
        } ?: return@LaunchedEffect
        // One turning into the next when a new one comes meanwhile is let through at once.
        layers.lastOrNull()?.fade?.snapTo(1f)
        val millis = lookNow.fade.millis
        val first = layers.isEmpty()
        val incoming = ShownPicture(id, image, Animatable(if (first || millis == 0 || small) 1f else 0f))
        layers = layers.takeLast(1) + incoming
        if (incoming.fade.value < 1f) incoming.fade.animateTo(1f, tween(millis, easing = LinearEasing))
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

package io.github.johankrs.kiri.ui.settings

import android.app.WallpaperManager
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.johankrs.kiri.KiriLiveWallpaper
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.core.look.WallpaperSetup
import io.github.johankrs.kiri.core.look.WallpaperTarget
import io.github.johankrs.kiri.data.PictureAlbum
import io.github.johankrs.kiri.data.PictureFrames
import io.github.johankrs.kiri.data.PictureLook
import io.github.johankrs.kiri.data.WallpaperRotation
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.KiriType
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val PreviewHeight = 260.dp

/**
 * The person's pictures taking turns as Kiri's live wallpaper on a phone or tablet: which ones
 * ([PictureAlbum], added from the photos), how often and how, and how they are drawn. Changes
 * are saved at once and show on the wallpaper when it is already the rotation; "Use the
 * rotation" hands Kiri's live wallpaper to Android otherwise, which shows it and asks to confirm.
 * [screen] is the size of the screen in pixels, for the preview to have its shape.
 */
@Composable
fun RotationScreen(
    look: PictureLook,
    screen: IntSize,
    onChange: (PictureLook) -> Unit,
    onBack: () -> Unit,
) {
    val colors = KiriTheme.colors
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val album = remember(context) { PictureAlbum.of(context) }
    val rotation = remember(context) { WallpaperRotation.of(context) }
    val pictures by album.pictures.collectAsState()
    val now by rotation.current.collectAsState(rotation.now())
    var draft by remember { mutableStateOf(look) }
    val change: (PictureLook) -> Unit = { next ->
        if (next != draft) {
            draft = next
            onChange(next)
        }
    }
    val setup = draft.setup
    var chosen by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var startFailed by remember { mutableStateOf(false) }
    val add = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch { failed = album.addAll(uris) == 0 }
        }
    }
    var on by remember { mutableStateOf(KiriLiveWallpaper.isOn(context)) }
    // Back from Android's screen, it may be the wallpaper now.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) on = KiriLiveWallpaper.isOn(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    SettingsScaffold(title = stringResource(R.string.rotation_title), onBack = onBack) {
        // The wallpaper as it will look, made the way the wallpaper itself makes it.
        val aspect = screen.width.coerceAtLeast(1) / screen.height.coerceAtLeast(1).toFloat()
        val previewPx = with(density) { PreviewHeight.roundToPx() }
        val preview by produceState<ImageBitmap?>(null, now, setup, previewPx) {
            val id = now
            value = if (id == null) {
                null
            } else {
                val small = IntSize((previewPx * aspect).roundToInt().coerceAtLeast(1), previewPx)
                val scale = previewPx / screen.height.coerceAtLeast(1).toFloat()
                PictureFrames.make(context, id, small, setup, density.density * scale, travels = false)?.asImageBitmap()
            }
        }
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .width(PreviewHeight * aspect)
                    .height(PreviewHeight)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card),
            ) {
                Crossfade(targetState = preview, animationSpec = tween(draft.rotation.fade.millis.coerceAtLeast(150)), label = "rotationPreview") { image ->
                    if (image != null) {
                        Image(bitmap = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            BasicText(
                text = if (pictures.isEmpty()) {
                    stringResource(R.string.pictures_empty_phone)
                } else {
                    pluralStringResource(R.plurals.pictures_count, pictures.size, pictures.size) + ". " + stringResource(R.string.pictures_turns)
                },
                style = KiriType.caption.copy(color = colors.onSurfaceMuted),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            // The pictures, small: the first adds more, a tap on one offers what can be done with it.
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                item(key = "add") {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.card)
                            .clickable(role = Role.Button) {
                                failed = false
                                runCatching { add.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                            },
                    ) { GlyphIcon(Glyph.PLUS, colors.onSurface, Modifier.size(24.dp)) }
                }
                items(pictures, key = { it }) { id ->
                    val thumbnail by produceState<ImageBitmap?>(null, id) { value = album.thumbnail(id, 160, 160) }
                    val shape = RoundedCornerShape(14.dp)
                    Box(
                        Modifier
                            .size(72.dp)
                            .clip(shape)
                            .background(colors.card)
                            .then(
                                when (id) {
                                    chosen -> Modifier.border(3.dp, colors.onSurface, shape)
                                    now -> Modifier.border(3.dp, colors.accent, shape)
                                    else -> Modifier
                                },
                            )
                            .clickable(role = Role.Image) { chosen = if (chosen == id) null else id },
                    ) {
                        thumbnail?.let { Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                    }
                }
            }
            val picked = chosen?.takeIf { it in pictures }
            if (picked != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(
                        text = stringResource(R.string.pictures_show_now),
                        onClick = {
                            rotation.show(picked)
                            chosen = null
                        },
                    )
                    PillButton(
                        text = stringResource(R.string.pictures_remove),
                        strong = false,
                        onClick = {
                            chosen = null
                            scope.launch { album.remove(picked) }
                        },
                    )
                }
            }
            if (failed) {
                BasicText(
                    text = stringResource(R.string.rotation_failed),
                    style = KiriType.caption.copy(color = colors.onSurfaceMuted),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            SettingsGroup { RotationControls(draft.rotation) { change(draft.copy(rotation = it)) } }
            SettingsGroup {
                PictureSteppers(setup) { change(draft.copy(setup = it)) }
                Named(
                    label = stringResource(R.string.rotation_lock),
                    values = listOf(WallpaperTarget.BOTH, WallpaperTarget.HOME),
                    value = if (setup.target.onLock) WallpaperTarget.BOTH else WallpaperTarget.HOME,
                    name = {
                        stringResource(if (it == WallpaperTarget.BOTH) R.string.rotation_lock_follows else R.string.rotation_lock_stays)
                    },
                    onPick = { change(draft.copy(setup = setup.copy(target = it))) },
                )
            }

            val inUse = on && draft.on
            if (inUse) {
                BasicText(
                    text = stringResource(R.string.rotation_on),
                    style = KiriType.caption.copy(color = colors.onSurfaceMuted),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                PillButton(
                    text = stringResource(R.string.rotation_stop),
                    strong = false,
                    onClick = { change(draft.copy(on = false)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                PillButton(
                    text = stringResource(R.string.rotation_use),
                    enabled = pictures.isNotEmpty(),
                    onClick = {
                        change(draft.copy(on = true))
                        if (!KiriLiveWallpaper.isOn(context)) {
                            val chosenWallpaper = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                                .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, KiriLiveWallpaper.component(context))
                            // Some devices only have the list of every live wallpaper.
                            startFailed = runCatching { context.startActivity(chosenWallpaper) }.isFailure &&
                                runCatching { context.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)) }.isFailure
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (startFailed) {
                    BasicText(
                        text = stringResource(R.string.live_failed),
                        style = KiriType.caption.copy(color = colors.onSurfaceMuted),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            BasicText(
                text = stringResource(R.string.rotation_note),
                style = KiriType.caption.copy(color = colors.onSurfaceMuted),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** How the pictures are drawn: how far they follow the pages, how dark and how blurred, in levels. */
@Composable
private fun PictureSteppers(setup: WallpaperSetup, onChange: (WallpaperSetup) -> Unit) {
    fun levels(range: IntRange, step: Int) = (range step step).map { levelText(it, range, step) }
    StepperCard(
        label = stringResource(R.string.wallpaper_scroll),
        valueText = levelText(setup.scrollPercent, WallpaperSetup.SCROLL_PERCENT, WallpaperSetup.SCROLL_STEP),
        canDecrease = setup.scrollPercent > WallpaperSetup.SCROLL_PERCENT.first,
        canIncrease = setup.scrollPercent < WallpaperSetup.SCROLL_PERCENT.last,
        onDecrease = { onChange(setup.withScroll(setup.scrollPercent - WallpaperSetup.SCROLL_STEP)) },
        onIncrease = { onChange(setup.withScroll(setup.scrollPercent + WallpaperSetup.SCROLL_STEP)) },
        values = levels(WallpaperSetup.SCROLL_PERCENT, WallpaperSetup.SCROLL_STEP),
        modifier = Modifier.fillMaxWidth(),
    )
    StepperCard(
        label = stringResource(R.string.wallpaper_dim),
        valueText = levelText(setup.dimPercent, WallpaperSetup.DIM_PERCENT, WallpaperSetup.DIM_STEP),
        canDecrease = setup.dimPercent > WallpaperSetup.DIM_PERCENT.first,
        canIncrease = setup.dimPercent < WallpaperSetup.DIM_PERCENT.last,
        onDecrease = { onChange(setup.withDim(setup.dimPercent - WallpaperSetup.DIM_STEP)) },
        onIncrease = { onChange(setup.withDim(setup.dimPercent + WallpaperSetup.DIM_STEP)) },
        values = levels(WallpaperSetup.DIM_PERCENT, WallpaperSetup.DIM_STEP),
        modifier = Modifier.fillMaxWidth(),
    )
    StepperCard(
        label = stringResource(R.string.wallpaper_blur),
        valueText = levelText(setup.blurDp, WallpaperSetup.BLUR_DP, WallpaperSetup.BLUR_STEP),
        canDecrease = setup.blurDp > WallpaperSetup.BLUR_DP.first,
        canIncrease = setup.blurDp < WallpaperSetup.BLUR_DP.last,
        onDecrease = { onChange(setup.withBlur(setup.blurDp - WallpaperSetup.BLUR_STEP)) },
        onIncrease = { onChange(setup.withBlur(setup.blurDp + WallpaperSetup.BLUR_STEP)) },
        values = levels(WallpaperSetup.BLUR_DP, WallpaperSetup.BLUR_STEP),
        modifier = Modifier.fillMaxWidth(),
    )
}

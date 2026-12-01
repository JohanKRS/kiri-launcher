package io.github.johankrs.kiri.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.core.GridSpec
import io.github.johankrs.kiri.core.HomeGridGeometry
import io.github.johankrs.kiri.data.IconPicture
import io.github.johankrs.kiri.ui.settings.Glyph
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.KiriType
import io.github.johankrs.kiri.ui.theme.backdrop
import io.github.johankrs.kiri.ui.theme.kiriGlass
import io.github.johankrs.kiri.ui.theme.spec
import kotlin.math.max

/** The window onto the home screen at the top of a [PinSheet]. */
private val PreviewShape = RoundedCornerShape(16.dp)

/**
 * What Kiri shows when another app asks to put a shortcut on the home screen, such as a
 * website a browser adds there: a pane of the glass of the menus at the bottom of the screen,
 * over that app. At its top, a small window onto the home screen shows the shortcut as it will
 * look there, [icon] and [label], with the look of the icons and names of [spec]; under it,
 * which app it comes from ([source], when known), then adding or not.
 *
 * It rises when it appears. To close it, turn [visible] off: it sinks and fades, stops
 * answering touches meanwhile, and reports [onHidden] when it is gone.
 */
@Composable
fun PinSheet(
    label: String,
    source: String?,
    icon: IconPicture?,
    spec: GridSpec,
    visible: Boolean,
    onAdd: () -> Unit,
    onCancel: () -> Unit,
    onHidden: () -> Unit,
    speed: Float = 1f,
) {
    val glass = MenuGlass.spec(MENU_OPACITY_PERCENT)
    val cancel by rememberUpdatedState(onCancel)
    val hidden by rememberUpdatedState(onHidden)
    BackHandler(enabled = visible, onBack = onCancel)

    val appear = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        val stiffness = (if (visible) Spring.StiffnessMediumLow else Spring.StiffnessMedium) * speed
        appear.animateTo(if (visible) 1f else 0f, spring(stiffness = stiffness, visibilityThreshold = 0.001f))
        if (!visible) hidden()
    }
    val rise = with(LocalDensity.current) { 48.dp.toPx() }

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = appear.value }
            .background(Color.Black.copy(alpha = 0.32f))
            .then(if (visible) Modifier.pointerInput(Unit) { detectTapGestures { cancel() } } else Modifier)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val scale = 0.94f + 0.06f * appear.value
                    scaleX = scale
                    scaleY = scale
                    translationY = (1f - appear.value) * rise
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .kiriGlass(MenuGlass, MenuShape, MENU_OPACITY_PERCENT, vivid = true)
                // Taps on the pane itself must not reach the "close" area behind it.
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(8.dp),
        ) {
            HomePreview(label = label, icon = icon, spec = spec)
            Spacer(Modifier.height(10.dp))
            BasicText(
                text = source?.let { stringResource(R.string.pin_from, it) } ?: stringResource(R.string.pin_from_unknown),
                style = KiriType.caption.copy(color = glass.contentMuted, textAlign = TextAlign.Center),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            )
            MenuDivider(glass)
            MenuActionRow(MenuAction(stringResource(R.string.action_add_to_home), Glyph.PLUS, onAdd), glass, enabled = visible)
            MenuActionRow(MenuAction(stringResource(R.string.pin_cancel), Glyph.CLOSE, onCancel), glass, enabled = visible)
        }
    }
}

/**
 * The shortcut as the home screen will show it, on a piece of the blurred wallpaper: its icon
 * at the size of the home screen's, and under it, when names are shown there, its name, as wide
 * as a name gets there and in the same letters.
 */
@Composable
private fun HomePreview(label: String, icon: IconPicture?, spec: GridSpec) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.toFloat()
    val (iconDp, gapDp) = HomeGridGeometry.across(spec, (screenWidth - 2 * spec.marginHorizontalDp).coerceAtLeast(1f))
    val nameWidth = max(iconDp, iconDp + gapDp - HomeGridGeometry.LABEL_INSET_DP)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(PreviewShape)
            .background(KiriTheme.colors.previewBackdrop)
            // The blurred wallpaper, so the icon's glass looks as it will on the home screen.
            .backdrop()
            .padding(vertical = 22.dp)
            .semantics { contentDescription = label },
    ) {
        IconFace(picture = icon, modifier = Modifier.size(iconDp.dp))
        if (spec.showLabels) {
            Spacer(Modifier.height(6.dp))
            val style = homeLabelStyle().copy(textAlign = TextAlign.Center)
            val measurer = rememberTextMeasurer()
            var widthPx by remember { mutableIntStateOf(0) }
            val fitted = remember(label, style, widthPx) { measurer.fitLabel(label, style, widthPx) }
            BasicText(
                text = label,
                style = fitted,
                modifier = Modifier
                    .width(nameWidth.dp)
                    .onSizeChanged { widthPx = it.width },
            )
        }
    }
}

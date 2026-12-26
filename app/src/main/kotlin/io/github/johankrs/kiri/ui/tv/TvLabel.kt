package io.github.johankrs.kiri.ui.tv

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

internal val LocalReadLongNames = compositionLocalOf { false }

/** Keep the name and its bounds stable for the reader. Only a clipped, selected name moves. */
@Composable
internal fun TvLabel(text: String, style: TextStyle, focused: Boolean, modifier: Modifier) {
    val read = focused && LocalReadLongNames.current && LocalWindowInfo.current.isWindowFocused &&
        ValueAnimator.areAnimatorsEnabled()
    val clipped = if (read) remember(text, style) { mutableIntStateOf(0) } else null
    val width = clipped?.intValue ?: 0
    BasicText(
        text = text,
        style = style,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = if (clipped == null) null else { layout ->
            clipped.intValue = if (layout.isLineEllipsized(0)) layout.size.width else 0
        },
        modifier = if (width > 0) modifier.readOnce(text, style, width) else modifier,
    )
}

/**
 * Wait out remote repeats before measuring the complete line. Only drawing reads the
 * animation, and only inside this label. At rest the ordinary ellipsis stays intact.
 */
@Composable
private fun Modifier.readOnce(text: String, style: TextStyle, width: Int): Modifier {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val speed = LocalTvUnits.current.px(32f).coerceAtLeast(1f)
    var line by remember(text, style, width, measurer, speed) { mutableStateOf<TextLayoutResult?>(null) }
    val offset = remember { Animatable(0f) }
    LaunchedEffect(text, style, width, measurer, speed) {
        delay(1_500)
        val full = measurer.measure(text, style, softWrap = false, maxLines = 1)
        val distance = full.size.width.toFloat() - width
        if (distance <= 0f) return@LaunchedEffect
        val rtl = full.getParagraphDirection(0) == ResolvedTextDirection.Rtl
        offset.snapTo(if (rtl) -distance else 0f)
        line = full
        val duration = (distance * 1000 / speed).roundToInt().coerceAtLeast(1)
        offset.animateTo(if (rtl) 0f else -distance, tween(duration, easing = LinearEasing))
        delay(1_000)
        line = null
    }
    return drawWithContent {
        val full = line
        if (full == null) drawContent() else clipRect {
            drawText(full, topLeft = Offset(offset.value, 0f))
        }
    }
}

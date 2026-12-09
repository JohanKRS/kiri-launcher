package io.github.johankrs.kiri.ui

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The top of something that scrolls under the status bar. What is scrolled up there is not cut
 * off at the bar: it goes more and more out of focus as it rises, as if into mist, and fades a
 * little, but it is seen right up to the top of the screen. The mist is [depth] tall.
 *
 * The mist has no edge of its own. It is the content itself at a few steps of blur, each
 * passing into the next along the way, the shares of all of them adding up to the whole picture
 * at every height: so nothing shows that is not the content, no band, line or shadow.
 *
 * [amount] (0 to 1) is read while drawing. At 0 only the content is drawn, so the layers and
 * blur passes cost nothing while the list rests at its top. On the way to 1 the mist comes down
 * from above the screen, so whatever rests near the top meets it at its clear end and is never
 * blurred all at once.
 *
 * Android before 12 cannot blur here: there the content only fades.
 */
@Composable
internal fun Modifier.softTop(depth: Dp, amount: () -> Float): Modifier {
    val content = rememberGraphicsLayer()
    val mist = rememberGraphicsLayer()
    val clear = rememberGraphicsLayer()
    val blurred = listOf(rememberGraphicsLayer(), rememberGraphicsLayer(), rememberGraphicsLayer())
    return drawWithCache {
        val tall = ceil(depth.toPx()).toInt()
        val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val steps = if (canBlur) STEPS else STEPS.take(1)
        val masks = steps.indices.map { mask(steps, it, tall) }
        val clearMask = ShaderBrush(masks[0])

        mist.compositingStrategy = CompositingStrategy.Offscreen
        mist.clip = true
        clear.compositingStrategy = CompositingStrategy.Offscreen
        clear.clip = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            for (i in 1 until steps.size) {
                blurred[i - 1].apply {
                    clip = true
                    // Each step adds its share to the others: together they are the whole.
                    blendMode = BlendMode.Plus
                    renderEffect = blurredAndMasked(steps[i].blur.toPx(), masks[i])
                }
            }
        }

        onDrawWithContent {
            // How much of the mist is down on the screen: its clear end is this far from the top.
            val down = (amount().coerceIn(0f, 1f) * tall).roundToInt()
            val wide = ceil(size.width).toInt()
            if (tall <= 0 || down <= 0 || wide <= 0) {
                drawContent()
                return@onDrawWithContent
            }
            content.record { this@onDrawWithContent.drawContent() }
            clipRect(top = down.toFloat()) { drawLayer(content) }

            val top = down - tall
            val band = IntSize(wide, tall)
            fun GraphicsLayer.recordBand(after: DrawScope.() -> Unit = {}) =
                record(band) {
                    translate(top = -top.toFloat()) { drawLayer(content) }
                    after()
                }
            clear.recordBand { drawRect(brush = clearMask, blendMode = BlendMode.DstIn) }
            val used = steps.size - 1
            for (i in 0 until used) blurred[i].recordBand()
            mist.topLeft = IntOffset(0, top)
            mist.record(band) {
                drawLayer(clear)
                for (i in 0 until used) drawLayer(blurred[i])
            }
            drawLayer(mist)
        }
    }
}

/** One step of the mist: how blurred the content is, and where along the mist that is all there is (0 at the top of the screen, 1 at its clear end). */
private class Step(val blur: Dp, val at: Float)

/** From clear to most blurred, the steps the content goes through as it rises. */
private val STEPS = listOf(Step(0.dp, 1f), Step(2.dp, 0.7f), Step(6.dp, 0.38f), Step(12.dp, 0f))

/** How much of the content is still seen at the very top of the screen, behind the status bar. */
private const val SEEN_AT_TOP = 0.3f

/** How many places down the mist its shares are worked out at, with straight lines between. */
private const val SAMPLES = 24

/**
 * Where step [index] shows down a mist [tall] pixels high, and how much of it: all of it at its
 * place, nothing at the places of the steps next to it, and eased in between, so that the
 * shares of the steps add up to the whole at every height. Times how much is seen there.
 */
private fun mask(steps: List<Step>, index: Int, tall: Int): Shader {
    val colors = ArrayList<Color>(SAMPLES + 1)
    val stops = ArrayList<Float>(SAMPLES + 1)
    for (i in 0..SAMPLES) {
        val along = i / SAMPLES.toFloat()
        stops += along
        colors += Color.Black.copy(alpha = (seen(along) * share(steps, index, along)).coerceIn(0f, 1f))
    }
    return LinearGradientShader(
        from = Offset.Zero,
        to = Offset(0f, tall.coerceAtLeast(1).toFloat()),
        colors = colors,
        colorStops = stops,
    )
}

private fun share(steps: List<Step>, index: Int, along: Float): Float {
    val here = steps[index].at
    return if (along >= here) {
        val clearer = steps.getOrNull(index - 1)?.at ?: return 1f
        1f - ease((along - here) / (clearer - here))
    } else {
        val blurrier = steps.getOrNull(index + 1)?.at ?: return 1f
        ease((along - blurrier) / (here - blurrier))
    }
}

/** How much of the content is seen [along] the mist: all of it at its clear end, [SEEN_AT_TOP] at the top of the screen. */
private fun seen(along: Float): Float = SEEN_AT_TOP + (1f - SEEN_AT_TOP) * ease(along)

/** Smooth at both ends: starts and stops gently. */
private fun ease(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/** The content blurred by [radius] pixels, then only as much of it as [mask] lets through. */
@RequiresApi(Build.VERSION_CODES.S)
private fun blurredAndMasked(radius: Float, mask: Shader): RenderEffect =
    android.graphics.RenderEffect.createBlendModeEffect(
        // Clamped, not faded, at the edges: the top of the screen stays as seen as below it.
        android.graphics.RenderEffect.createBlurEffect(radius, radius, android.graphics.Shader.TileMode.CLAMP),
        android.graphics.RenderEffect.createShaderEffect(mask),
        android.graphics.BlendMode.DST_IN,
    ).asComposeRenderEffect()

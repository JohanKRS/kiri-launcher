package io.github.johankrs.kiri.core.look

import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Colours as lightness, chroma and hue in OKLab (OKLCH), where equal steps look equal: a blue
 * and a yellow of the same lightness look as light as each other, which plain RGB or HSV
 * cannot promise. Glass is tinted here so every hue of the wheel sits at the same light.
 */
object Oklch {
    /** [lightness] from 0 (black) to 1 (white), [chroma] from 0 (grey) up, [hue] in degrees. */
    data class Lch(val lightness: Float, val chroma: Float, val hue: Float)

    /** The colour [argb] (alpha ignored) in OKLCH. */
    fun fromArgb(argb: Int): Lch {
        val red = linear(argb shr 16 and 0xFF)
        val green = linear(argb shr 8 and 0xFF)
        val blue = linear(argb and 0xFF)
        val l = cbrt(0.4122214708 * red + 0.5363325363 * green + 0.0514459929 * blue)
        val m = cbrt(0.2119034982 * red + 0.6806995451 * green + 0.1073969566 * blue)
        val s = cbrt(0.0883024619 * red + 0.2817188376 * green + 0.6299787005 * blue)
        val lightness = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s
        val a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
        val b = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        val hue = (Math.toDegrees(atan2(b, a)) + 360.0) % 360.0
        return Lch(lightness.toFloat(), hypot(a, b).toFloat(), hue.toFloat())
    }

    /**
     * The opaque colour of [lightness], [chroma] and [hue]. A chroma the screen cannot show at
     * that lightness and hue is lowered until it can, so the hue never shifts: a dark yellow
     * comes out a darker, quieter yellow, not a green.
     */
    fun toArgb(lightness: Float, chroma: Float, hue: Float): Int {
        val light = lightness.toDouble().coerceIn(0.0, 1.0)
        var rgb = linearRgb(light, chroma.toDouble().coerceAtLeast(0.0), hue.toDouble())
        if (!fits(rgb)) {
            var low = 0.0
            var high = chroma.toDouble()
            repeat(GAMUT_STEPS) {
                val middle = (low + high) / 2
                if (fits(linearRgb(light, middle, hue.toDouble()))) low = middle else high = middle
            }
            rgb = linearRgb(light, low, hue.toDouble())
        }
        return (0xFF shl 24) or (channel(rgb[0]) shl 16) or (channel(rgb[1]) shl 8) or channel(rgb[2])
    }

    /** The most chroma the screen can show at [lightness] and [hue]. */
    fun maxChroma(lightness: Float, hue: Float): Float {
        val light = lightness.toDouble().coerceIn(0.0, 1.0)
        var low = 0.0
        var high = MOST_CHROMA
        repeat(GAMUT_STEPS) {
            val middle = (low + high) / 2
            if (fits(linearRgb(light, middle, hue.toDouble()))) low = middle else high = middle
        }
        return low.toFloat()
    }

    private fun linearRgb(lightness: Double, chroma: Double, hue: Double): DoubleArray {
        val radians = Math.toRadians(hue)
        val a = chroma * cos(radians)
        val b = chroma * sin(radians)
        val l = (lightness + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val m = (lightness - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val s = (lightness - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        return doubleArrayOf(
            4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
            -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
            -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s,
        )
    }

    private fun fits(rgb: DoubleArray): Boolean = rgb.all { it in -SLACK..1.0 + SLACK }

    private fun linear(channel: Int): Double {
        val value = channel / 255.0
        return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }

    private fun channel(linear: Double): Int {
        val value = linear.coerceIn(0.0, 1.0)
        val encoded = if (value <= 0.0031308) 12.92 * value else 1.055 * value.pow(1 / 2.4) - 0.055
        return (encoded * 255).roundToInt().coerceIn(0, 255)
    }

    private const val GAMUT_STEPS = 18

    /** More chroma than any colour on a screen has. */
    private const val MOST_CHROMA = 0.4
    private const val SLACK = 1e-4
}

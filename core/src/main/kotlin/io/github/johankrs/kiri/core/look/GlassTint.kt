package io.github.johankrs.kiri.core.look

import io.github.johankrs.kiri.core.GlassStyle
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A colour given to glass, as picked on a colour wheel: which colour ([hue], the angle on the
 * wheel in OKLCH degrees, clockwise from the top), how much of it ([strength], the distance from
 * the middle of the wheel, from 0 to 1) and how light the glass is ([light], from [LIGHT], where
 * [DEFAULT_LIGHT] is the light the glass has without colour).
 *
 * Light is counted from the glass it tints: 1 and 9 are the darkest and the lightest the style
 * allows while what is written on it still reads (see [GlassStyle.darkest]). So a tint never
 * makes white text unreadable on dark glass, or dark text on light glass. Strength is a share of
 * the colour a screen can show at that light and hue, so the edge of the wheel is always the
 * most colourful glass there can be, even where little colour fits, as on dark glass.
 */
data class GlassTint(
    val hue: Float = HUES[DEFAULT_HUE],
    val light: Int = DEFAULT_LIGHT,
    val strength: Float = DEFAULT_STRENGTH,
) {
    /** The named colour nearest to [hue], from 0 to [HUE_COUNT] - 1: for saying it aloud. */
    val hueIndex: Int get() = nearestHue(hue)

    /** The opaque colour of a pane of [style] with this tint. */
    fun fillOf(style: GlassStyle): Int {
        val base = Oklch.fromArgb(style.fill).lightness
        val level = light.coerceIn(LIGHT)
        val lightness = if (level <= DEFAULT_LIGHT) {
            base - (DEFAULT_LIGHT - level) / STEPS_EACH_WAY * (base - style.darkest).coerceAtLeast(0f)
        } else {
            base + (level - DEFAULT_LIGHT) / STEPS_EACH_WAY * (style.lightest - base).coerceAtLeast(0f)
        }
        val room = Oklch.maxChroma(lightness, hue).coerceAtMost(MOST_CHROMA)
        return Oklch.toArgb(lightness, room * strength.coerceIn(0f, 1f), hue)
    }

    /** The tint one level lighter or darker, or null at the end of [LIGHT]. */
    fun withLightStepped(by: Int): GlassTint? = (light + by).takeIf { it in LIGHT }?.let { copy(light = it) }

    /**
     * Where this tint is on a wheel of radius 1 centred on 0, as x to the right and y down: the
     * angle is the hue, clockwise from the top, the distance from the middle the strength.
     */
    val point: Pair<Float, Float>
        get() {
            val radians = Math.toRadians(hue.toDouble())
            val reach = strength.coerceIn(0f, 1f)
            return (reach * sin(radians)).toFloat() to (-reach * cos(radians)).toFloat()
        }

    /** The tint at the point [x], [y] of the wheel (see [point]); a point outside it is pulled onto its edge. */
    fun at(x: Float, y: Float): GlassTint {
        val reach = hypot(x, y)
        // In the very middle there is no hue to read: the one there was stays.
        val angle = if (reach < 1e-4f) hue else ((Math.toDegrees(atan2(x.toDouble(), -y.toDouble())) + 360.0) % 360.0).toFloat()
        return copy(hue = angle, strength = reach.coerceAtMost(1f))
    }

    /**
     * The tint [across] and [down] steps of [NUDGE] away on the wheel, as the arrows of a remote
     * move the point.
     */
    fun nudged(across: Int, down: Int): GlassTint {
        val (x, y) = point
        return at(x + across * NUDGE, y + down * NUDGE)
    }

    companion object {
        /** How many colours have names, to say which one a hue is nearest to. */
        const val HUE_COUNT = 16

        /** The named colours, in OKLCH degrees: pink, red, coral, orange, amber, ... */
        val HUES: List<Float> = List(HUE_COUNT) { index -> index * 360f / HUE_COUNT }

        /** The names of the colours, in the order of [HUES], as the texts know them. */
        val HUE_KEYS = listOf(
            "pink", "red", "coral", "orange", "amber", "yellow", "lime", "green",
            "mint", "teal", "sky", "blue", "indigo", "violet", "purple", "magenta",
        )

        /** Blue: the first colour offered. */
        const val DEFAULT_HUE = 11

        val LIGHT = 1..9
        const val DEFAULT_LIGHT = 5
        const val DEFAULT_STRENGTH = 0.6f

        /** How far one press of an arrow moves the point on the wheel, as a share of its radius. */
        const val NUDGE = 0.05f

        /** No glass gets more colour than this, as OKLCH chroma, however much would fit. */
        private const val MOST_CHROMA = 0.20f
        private const val STEPS_EACH_WAY = 4f

        /** The named colour nearest to [hue], from 0 to [HUE_COUNT] - 1. */
        fun nearestHue(hue: Float): Int = Math.floorMod((hue / (360f / HUE_COUNT)).roundToInt(), HUE_COUNT)
    }
}

/**
 * How a pane of glass ends up: the colour it takes, if any, and how see-through it is, as a
 * level of [CLARITY] counted from what the pane is today ([DEFAULT_CLARITY]).
 */
data class GlassFinish(val tint: GlassTint? = null, val clarity: Int = DEFAULT_CLARITY) {
    /**
     * How opaque a pane that is [percent] opaque today is with this clarity, in percent. Clearer
     * levels go down to a quarter of it; more opaque ones up to [MOST_OPAQUE].
     */
    fun opacityOf(percent: Int): Int {
        val level = clarity.coerceIn(CLARITY)
        val share = abs(level - DEFAULT_CLARITY) / STEPS_EACH_WAY
        return when {
            level < DEFAULT_CLARITY -> percent + ((MOST_OPAQUE - percent).coerceAtLeast(0) * share).roundToInt()
            level > DEFAULT_CLARITY -> percent - ((percent - percent * CLEAREST_SHARE) * share).roundToInt()
            else -> percent
        }
    }

    companion object {
        /** Glass as its style makes it. */
        val Plain = GlassFinish()

        val CLARITY = 1..9
        const val DEFAULT_CLARITY = 5
        private const val MOST_OPAQUE = 95
        private const val CLEAREST_SHARE = 0.25f
        private const val STEPS_EACH_WAY = 4f
    }
}

/**
 * What colour a pane of glass takes and how see-through it is, as chosen for all glass or for
 * one icon or widget. The [tint] is kept whatever the [source], so going back to
 * [Source.PICKED] finds it again.
 */
data class GlassColor(
    val source: Source = Source.NONE,
    val tint: GlassTint = GlassTint(),
    val clarity: Int = GlassFinish.DEFAULT_CLARITY,
) {
    enum class Source(val key: String) {
        /** For one icon or widget: as all glass, colour and clarity. */
        GENERAL("general"),

        /** The glass as its style makes it, but for its clarity. */
        NONE("none"),

        /** The colour seen most in the wallpaper, with the light and strength of [tint]. */
        WALLPAPER("wallpaper"),

        /** The colour of [tint]. */
        PICKED("picked");

        companion object {
            fun fromKey(key: String?): Source? = entries.firstOrNull { it.key == key }
        }
    }

    /** Whether there is a colour whose light counts. */
    val tinted: Boolean get() = source == Source.WALLPAPER || source == Source.PICKED

    /**
     * How a pane with this colour ends up. [general] is the colour of all glass, which
     * [Source.GENERAL] follows, and [wallpaperHue] the hue seen most in the wallpaper (null when
     * Kiri has no picture of it or it is grey: then the wallpaper gives no colour).
     */
    fun finishOver(general: GlassColor, wallpaperHue: Float?): GlassFinish = when (source) {
        Source.GENERAL -> if (general.source == Source.GENERAL) GlassFinish.Plain else general.finishOver(Plain, wallpaperHue)
        Source.NONE -> GlassFinish(null, clarity)
        Source.WALLPAPER -> GlassFinish(wallpaperHue?.let { tint.copy(hue = it) }, clarity)
        Source.PICKED -> GlassFinish(tint, clarity)
    }

    /** The colour with its source one step along [choices], or null at either end. */
    fun withSourceStepped(by: Int, choices: List<Source>): GlassColor? {
        val next = choices.indexOf(source).coerceAtLeast(0) + by
        return if (next in choices.indices) copy(source = choices[next]) else null
    }

    /** The colour one level clearer or more opaque, or null at the end of the levels. */
    fun withClarityStepped(by: Int): GlassColor? =
        (clarity + by).takeIf { it in GlassFinish.CLARITY }?.let { copy(clarity = it) }

    fun encode(): String = parts().joinToString(SEPARATOR) { (name, value) -> "$name=$value" }

    /**
     * The parts [encode] writes, each name led by [prefix]: for a look that keeps its colour
     * among its own parts, as a widget's does.
     */
    fun parts(prefix: String = ""): List<Pair<String, String>> = listOf(
        prefix + SOURCE to source.key,
        prefix + HUE to tint.hue.toString(),
        prefix + LIGHT to tint.light.toString(),
        prefix + STRENGTH to tint.strength.toString(),
        prefix + CLARITY to clarity.toString(),
    )

    companion object {
        /** Glass as its style makes it: what all glass has until a colour is chosen. */
        val Plain = GlassColor(Source.NONE)

        /** One icon or widget that looks like all glass: what each has until a colour is chosen. */
        val AsAll = GlassColor(Source.GENERAL)

        /** The choices for all glass, in the order they are stepped through. */
        val ALL_GLASS = listOf(Source.NONE, Source.WALLPAPER, Source.PICKED)

        /** The choices for one icon or widget. */
        val ONE = listOf(Source.GENERAL, Source.NONE, Source.WALLPAPER, Source.PICKED)

        /** Where the colour of all glass is saved. */
        const val KEY = "glass.color"

        private const val SOURCE = "source"
        private const val HUE = "hue"
        private const val LIGHT = "light"
        private const val STRENGTH = "strength"
        private const val CLARITY = "clarity"
        private const val SEPARATOR = ";"
        private const val APP_PREFIX = "glassColor."

        /**
         * Reads what [encode] wrote; [fresh] is what is read when nothing was saved. Parts that
         * are missing or not understood keep what [fresh] has.
         */
        fun decode(text: String?, fresh: GlassColor): GlassColor {
            if (text.isNullOrBlank()) return fresh
            val parts = text.split(SEPARATOR).mapNotNull { part ->
                val at = part.indexOf('=')
                if (at <= 0) null else part.substring(0, at) to part.substring(at + 1)
            }.toMap()
            return fromParts(parts, fresh = fresh)
        }

        /** Reads what [parts] wrote with [prefix] out of [parts]; what is missing keeps what [fresh] has. */
        fun fromParts(parts: Map<String, String>, prefix: String = "", fresh: GlassColor): GlassColor {
            val hue = parts[prefix + HUE]?.toFloatOrNull()?.takeIf { it.isFinite() }?.let { ((it % 360f) + 360f) % 360f }
            val strength = parts[prefix + STRENGTH]?.toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
            return GlassColor(
                source = Source.fromKey(parts[prefix + SOURCE]) ?: fresh.source,
                tint = GlassTint(
                    hue = hue ?: fresh.tint.hue,
                    light = parts[prefix + LIGHT]?.toIntOrNull()?.coerceIn(GlassTint.LIGHT) ?: fresh.tint.light,
                    strength = strength ?: fresh.tint.strength,
                ),
                clarity = parts[prefix + CLARITY]?.toIntOrNull()?.coerceIn(GlassFinish.CLARITY) ?: fresh.clarity,
            )
        }

        /** Where the colour of the glass under the icon of one app is saved. */
        fun appKey(appKey: String): String = APP_PREFIX + appKey

        /** The app a saved setting belongs to, or null when it is not the colour of an icon's glass. */
        fun appKeyOf(storageKey: String): String? =
            storageKey.takeIf { it.startsWith(APP_PREFIX) }?.removePrefix(APP_PREFIX)?.takeIf { it.isNotEmpty() }
    }
}

/** The colour seen most in a picture, such as the wallpaper, to tint glass with. */
object WallpaperHue {
    /**
     * The hue of [pixels] (ARGB), weighted by how colourful each one is, or null for a picture
     * that is nearly grey. Reads at most about [SAMPLES] pixels, spread over the picture.
     */
    fun of(pixels: IntArray): Float? {
        if (pixels.isEmpty()) return null
        val step = (pixels.size / SAMPLES).coerceAtLeast(1)
        var a = 0.0
        var b = 0.0
        var chroma = 0.0
        var count = 0
        var index = 0
        while (index < pixels.size) {
            val colour = Oklch.fromArgb(pixels[index])
            val radians = Math.toRadians(colour.hue.toDouble())
            // Weighted by chroma twice over: colourful pixels speak louder than greyish ones.
            val weight = colour.chroma.toDouble()
            a += weight * weight * cos(radians)
            b += weight * weight * sin(radians)
            chroma += weight
            count++
            index += step
        }
        if (count == 0 || chroma / count < GREY || hypot(a, b) < 1e-9) return null
        return ((Math.toDegrees(atan2(b, a)) + 360.0) % 360.0).toFloat()
    }

    /** How alike two hues are, in degrees from 0 (the same) to 180 (opposite). */
    fun distance(first: Float, second: Float): Float = abs(((first - second) % 360f + 540f) % 360f - 180f)

    private const val SAMPLES = 4096

    /** Below this mean chroma a picture counts as grey. */
    private const val GREY = 0.02
}

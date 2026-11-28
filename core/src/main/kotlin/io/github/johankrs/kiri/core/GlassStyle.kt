package io.github.johankrs.kiri.core

/**
 * The looks a glass panel can have over the wallpaper. Most colours live in the app's theme;
 * here is what gets stored and adjusted, and the colour of the pane itself, which a
 * [io.github.johankrs.kiri.core.look.GlassTint] changes.
 *
 * [fill] is the colour of the pane with no tint, [darkest] and [lightest] how dark and how light
 * a tint may make it (as OKLab lightness, 0 to 1) while what is written on it still reads.
 */
enum class GlassStyle(
    val key: String,
    val defaultOpacityPercent: Int,
    val fill: Int,
    val darkest: Float,
    val lightest: Float,
) {
    /** Dark glass with light text. */
    FUME("fume", 58, 0xFF0E2027.toInt(), darkest = 0.12f, lightest = 0.50f),

    /** Nearly clear glass with a bright edge. */
    CRISTAL("cristal", 36, 0xFF122C34.toInt(), darkest = 0.14f, lightest = 0.52f),

    /** Light frosted glass with dark text. */
    NEVOA("nevoa", 72, 0xFFF0F6F5.toInt(), darkest = 0.80f, lightest = 0.985f);

    companion object {
        val DEFAULT = FUME
        val OPACITY_PERCENT = 20..92

        fun fromKey(key: String?): GlassStyle = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

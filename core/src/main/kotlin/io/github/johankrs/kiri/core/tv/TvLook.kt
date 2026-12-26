package io.github.johankrs.kiri.core.tv

import io.github.johankrs.kiri.core.look.GlassLevel
import io.github.johankrs.kiri.core.look.LiveColor
import io.github.johankrs.kiri.core.look.LiveLook
import io.github.johankrs.kiri.core.look.LiveMotion
import io.github.johankrs.kiri.core.look.LiveScene

/** How the banners of the TV's home screen are laid out. */
enum class TvArrangement(val key: String) {
    /** Rows of banners, as many to a row as fit, under the top of the screen. */
    GRID("grid"),

    /**
     * One row low on the screen that slides along, so the wallpaper shows above it. How low is
     * [TvLook.carouselHeight].
     */
    CAROUSEL("carousel"),
    ;

    companion object {
        fun fromKey(key: String?): TvArrangement? = entries.firstOrNull { it.key == key }
    }
}

/** Where the banners sit across the screen. */
enum class TvAlign(val key: String) {
    START("start"),
    CENTER("center"),

    /** From one side of the screen to the other, with a small margin: the gaps share what is left. */
    SPREAD("spread"),
    ;

    companion object {
        fun fromKey(key: String?): TvAlign? = entries.firstOrNull { it.key == key }
    }
}

/** How round the corners of the banners are, from square to the usual. */
enum class TvCorners(val key: String, val round: Float) {
    SQUARE("square", 0f),
    SOFT("soft", 5f / 148f),

    /** The usual, as the banners were drawn: a twelfth of a banner's width, near enough. */
    ROUND("round", 12f / 148f),
    ;

    companion object {
        fun fromKey(key: String?): TvCorners? = entries.firstOrNull { it.key == key }
    }
}

/** When the name of a banner shows under it. */
enum class TvNameShow(val key: String) {
    ALWAYS("always"),

    /** Only under the banner that has the focus. */
    FOCUS("focus"),
    NEVER("never"),
    ;

    companion object {
        fun fromKey(key: String?): TvNameShow? = entries.firstOrNull { it.key == key }
    }
}

/**
 * The picture behind the TV's home screen: one Kiri draws, moving ([live]) or still, the TV's
 * own wallpaper, one the person chose, or a video of theirs playing over and over.
 */
enum class TvWallpaper(val key: String, val live: LiveScene? = null) {
    LIVE_AURORA("live_aurora", LiveScene.AURORA),
    LIVE_BRUMA("live_bruma", LiveScene.BRUMA),
    LIVE_FIOS("live_fios", LiveScene.FIOS),
    LIVE_PASTILHAS("live_pastilhas", LiveScene.PASTILHAS),
    LIVE_SERRA("live_serra", LiveScene.SERRA),
    LIVE_FLORES("live_flores", LiveScene.FLORES),
    AURORA("aurora_still"),
    OCEANO("oceano"),
    GRAFITE("grafite"),
    POR_DO_SOL("por_do_sol"),

    /** What the TV has as its wallpaper. Many TVs have none: then the screen is black. */
    SYSTEM("system"),

    /** A picture the person chose in Kiri. Until there is one, the screen is dark. */
    OWN("own"),

    /**
     * A short video the person sent to Kiri, over and over without sound. The glass over it is
     * only tinted, as over a live one: blurring it again at every frame would cost too much.
     */
    VIDEO("video"),
    ;

    companion object {
        /**
         * What the still aurora was kept as when it was the default, before there were live
         * ones. Kept by nearly everyone without choosing it, it now means the default again.
         */
        private const val OLD_DEFAULT = "aurora"

        fun fromKey(key: String?): TvWallpaper? =
            if (key == OLD_DEFAULT) LIVE_AURORA else entries.firstOrNull { it.key == key }
    }
}

/** How the TV's home screen looks as a whole. */
data class TvLook(
    val arrangement: TvArrangement = TvArrangement.GRID,
    val align: TvAlign = TvAlign.START,
    /**
     * How high the carousel sits, a level of [CAROUSEL_HEIGHTS] from the lowest: at
     * [DEFAULT_CAROUSEL_HEIGHT] there is as much room under its banners as beside them on the
     * left. Where it really is, see [TvArrange.carouselLevel].
     */
    val carouselHeight: Int = DEFAULT_CAROUSEL_HEIGHT,
    /** How large the banners are, a level of [SIZES]. */
    val bannerSize: Int = DEFAULT_SIZE,
    val names: TvNameShow = TvNameShow.FOCUS,
    val wallpaper: TvWallpaper = TvWallpaper.LIVE_AURORA,
    /** The color of a [live][TvWallpaper.live] wallpaper. */
    val liveColor: LiveColor = LiveColor.LILAC,
    /** How fast a [live][TvWallpaper.live] wallpaper moves. */
    val liveMotion: LiveMotion = LiveMotion.NORMAL,
    /** How much room there is between the banners, a level of [GAPS]. */
    val gap: Int = DEFAULT_GAP,
    /** How dark the soft shadow around the banners and the widgets is. */
    val shadow: GlassLevel = GlassLevel.MEDIUM,
    /** How round the corners of the banners are. */
    val corners: TvCorners = TvCorners.ROUND,
    /** How much the banner with the focus grows, a level of [ZOOMS]: 0 is not at all. */
    val focusZoom: Int = DEFAULT_ZOOM,
    /** How thick the line round the banner or the widget with the focus is, a level of [RINGS]: 0 is none. */
    val focusRing: Int = DEFAULT_RING,
    /**
     * After how long left alone the banners fade back and let the wallpaper show, a level of
     * [RESTS]: 0 is never.
     */
    val rest: Int = 0,
    val reading: TvReading = TvReading(),
) {
    /** How wide a banner is, in dp, on a TV's usual 960 dp wide screen. They are 16:9. */
    val bannerWidthDp: Float get() = BANNER_WIDTHS[bannerSize.coerceIn(SIZES)]

    /** How much the room between banners is of the usual: 1 at [DEFAULT_GAP]. */
    val gapScale: Float get() = GAP_SCALES[gap.coerceIn(GAPS)]

    /** How much the banner with the focus grows, as a share of the usual: 1 at [DEFAULT_ZOOM], 0 is none. */
    val zoomShare: Float get() = ZOOM_SHARES[focusZoom.coerceIn(ZOOMS)]

    /** How thick the line round what has the focus is, in units of the TV's 960 wide screen: 0 is none. */
    val ringWidth: Float get() = if (reading.contrast) RING_WIDTHS.last() else RING_WIDTHS[focusRing.coerceIn(RINGS)]

    /** Keep a visible selection when all four ways of telling banners apart are off. */
    val needsFocusOutline: Boolean
        get() = ringWidth == 0f && zoomShare == 0f && shadowAmount == 0f && names != TvNameShow.FOCUS

    /** After how many minutes left alone the banners fade back; null when they never do. */
    val restMinutes: Int? get() = REST_MINUTES[rest.coerceIn(RESTS)].takeIf { it > 0 }

    /** How dark the shadow is, as a share of the usual one: 0 is none. */
    val shadowAmount: Float get() = when (shadow) {
        GlassLevel.OFF -> 0f
        GlassLevel.LIGHT -> 0.5f
        GlassLevel.MEDIUM -> 1f
        GlassLevel.STRONG -> 1.7f
    }

    /** The moving wallpaper, when the one chosen moves. */
    val live: LiveLook? get() = wallpaper.live?.let { LiveLook(it, liveColor, liveMotion) }

    fun withCarouselHeight(level: Int): TvLook = copy(carouselHeight = level.coerceIn(CAROUSEL_HEIGHTS))

    fun withBannerSize(level: Int): TvLook = copy(bannerSize = level.coerceIn(SIZES))

    fun withGap(level: Int): TvLook = copy(gap = level.coerceIn(GAPS))

    fun withFocusZoom(level: Int): TvLook = copy(focusZoom = level.coerceIn(ZOOMS))

    fun withFocusRing(level: Int): TvLook = copy(focusRing = level.coerceIn(RINGS))

    fun withRest(level: Int): TvLook = copy(rest = level.coerceIn(RESTS))

    companion object {
        /**
         * The carousel goes from close to the bottom of the screen to a little higher than it
         * was at first, which is 5 (see `TvArrange.CAROUSEL_ROOMS`).
         */
        val CAROUSEL_HEIGHTS = 1..7
        const val DEFAULT_CAROUSEL_HEIGHT = 3

        val SIZES = 1..5
        const val DEFAULT_SIZE = 2
        private val BANNER_WIDTHS = floatArrayOf(0f, 128f, 148f, 170f, 196f, 226f)

        /** The room between banners goes from close together to far apart; the middle is the usual. */
        val GAPS = 1..7
        const val DEFAULT_GAP = 4
        private val GAP_SCALES = floatArrayOf(0f, 0.35f, 0.6f, 0.8f, 1f, 1.25f, 1.55f, 1.9f)

        /** The banner with the focus goes from not growing at all to growing twice the usual. */
        val ZOOMS = 0..7
        const val DEFAULT_ZOOM = 4
        private val ZOOM_SHARES = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f, 1.35f, 1.7f, 2.1f)

        /**
         * The line round what has the focus goes from none to twice the usual. The usual is a
         * little finer than the 2.5 units it was before there was a choice (level 4 now).
         */
        val RINGS = 0..6
        const val DEFAULT_RING = 3
        private val RING_WIDTHS = floatArrayOf(0f, 1f, 1.5f, 2f, 2.5f, 3.25f, 4f)

        /** Never, or after one minute to half an hour left alone. */
        val RESTS = 0..7
        private val REST_MINUTES = intArrayOf(0, 1, 2, 3, 5, 10, 15, 30)

        /** The minutes of each level of [RESTS], 0 for never: the values a setting shows. */
        val restMinutesByLevel: List<Int> get() = REST_MINUTES.toList()

        /** How much of a banner still shows once they faded back: a quarter. */
        const val REST_OPACITY = 0.25f

        const val KEY_ARRANGEMENT = "tv.home.arrangement"
        const val KEY_ALIGN = "tv.home.align"
        const val KEY_CAROUSEL_HEIGHT = "tv.home.carousel.height"
        const val KEY_SIZE = "tv.home.size"
        const val KEY_NAMES = "tv.home.names"
        const val KEY_WALLPAPER = "tv.home.wallpaper"
        const val KEY_GAP = "tv.home.gap"
        const val KEY_SHADOW = "tv.home.shadow"
        const val KEY_CORNERS = "tv.home.corners"
        const val KEY_ZOOM = "tv.home.zoom"
        const val KEY_RING = "tv.home.ring"
        const val KEY_REST = "tv.home.rest"
        const val KEY_LIVE_COLOR = "tv.home.live.color"
        const val KEY_LIVE_MOTION = "tv.home.live.motion"

        fun fromStored(string: (String) -> String?, int: (String) -> Int?): TvLook {
            val default = TvLook()
            return TvLook(
                arrangement = TvArrangement.fromKey(string(KEY_ARRANGEMENT)) ?: default.arrangement,
                align = TvAlign.fromKey(string(KEY_ALIGN)) ?: default.align,
                carouselHeight = (int(KEY_CAROUSEL_HEIGHT) ?: default.carouselHeight).coerceIn(CAROUSEL_HEIGHTS),
                bannerSize = (int(KEY_SIZE) ?: default.bannerSize).coerceIn(SIZES),
                names = TvNameShow.fromKey(string(KEY_NAMES)) ?: default.names,
                wallpaper = TvWallpaper.fromKey(string(KEY_WALLPAPER)) ?: default.wallpaper,
                gap = (int(KEY_GAP) ?: default.gap).coerceIn(GAPS),
                shadow = GlassLevel.fromKey(string(KEY_SHADOW)) ?: default.shadow,
                corners = TvCorners.fromKey(string(KEY_CORNERS)) ?: default.corners,
                focusZoom = (int(KEY_ZOOM) ?: default.focusZoom).coerceIn(ZOOMS),
                focusRing = (int(KEY_RING) ?: default.focusRing).coerceIn(RINGS),
                rest = (int(KEY_REST) ?: default.rest).coerceIn(RESTS),
                liveColor = LiveColor.fromKey(string(KEY_LIVE_COLOR)) ?: default.liveColor,
                liveMotion = LiveMotion.fromKey(string(KEY_LIVE_MOTION)) ?: default.liveMotion,
                reading = TvReading.decode(string(TvReading.KEY)),
            )
        }
    }
}

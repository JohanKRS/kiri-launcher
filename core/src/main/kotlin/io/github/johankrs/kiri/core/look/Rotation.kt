package io.github.johankrs.kiri.core.look

import kotlin.random.Random

/** In which order the pictures of a rotation come. */
enum class RotationOrder(val key: String) {
    /** As they are in the person's pictures, and round again. */
    IN_TURN("in_turn"),

    /** Shuffled: every one comes once before any comes again. */
    SHUFFLED("shuffled"),
    ;

    companion object {
        fun fromKey(key: String?): RotationOrder? = entries.firstOrNull { it.key == key }
    }
}

/** How one picture turns into the next: how long the new one takes to come through the old. */
enum class RotationFade(val key: String, val millis: Int) {
    NONE("none", 0),
    QUICK("quick", 600),
    SOFT("soft", 1500),
    SLOW("slow", 4000),
    ;

    companion object {
        fun fromKey(key: String?): RotationFade? = entries.firstOrNull { it.key == key }
    }
}

/**
 * How the person's pictures take turns as the wallpaper: how often ([every], a step of
 * [EVERY_MINUTES]), in which [order] and with which [fade]. With one picture there is nothing
 * to turn: it stays.
 */
data class RotationLook(
    val every: Int = DEFAULT_EVERY,
    val order: RotationOrder = RotationOrder.SHUFFLED,
    val fade: RotationFade = RotationFade.SOFT,
) {
    /** How long one picture stays, in minutes. */
    val minutes: Int get() = EVERY_MINUTES[every.coerceIn(EVERY)]

    /** How long one picture stays, in milliseconds. */
    val millis: Long get() = minutes * 60_000L

    fun withEvery(step: Int): RotationLook = copy(every = step.coerceIn(EVERY))

    /** How it is kept in the settings. */
    val stored: String get() = "${every.coerceIn(EVERY)},${order.key},${fade.key}"

    companion object {
        /** The choices of how long a picture stays: from a minute to a week. */
        val EVERY_MINUTES = intArrayOf(1, 5, 15, 30, 60, 120, 360, 720, 1440, 2880, 10080)
        val EVERY = EVERY_MINUTES.indices

        /** An hour. */
        const val DEFAULT_EVERY = 4

        const val KEY = "wallpaper.rotation"

        fun fromStored(text: String?): RotationLook {
            val parts = text?.split(',') ?: return RotationLook()
            val default = RotationLook()
            return RotationLook(
                every = (parts.getOrNull(0)?.toIntOrNull() ?: default.every).coerceIn(EVERY),
                order = RotationOrder.fromKey(parts.getOrNull(1)) ?: default.order,
                fade = RotationFade.fromKey(parts.getOrNull(2)) ?: default.fade,
            )
        }
    }
}

/** Which picture comes next, and what is left to come. */
data class RotationTurn(val next: String?, val deck: List<String>)

/** The arithmetic of a rotation, apart from where the pictures and the times are kept. */
object RotationDeck {
    /**
     * The picture that follows [current] among [pictures], in [order]. A shuffled rotation
     * deals from [deck], the ones not yet shown since it was last shuffled, and shuffles all the
     * others again once it is empty; the one on screen never comes straight back.
     */
    fun next(
        pictures: List<String>,
        current: String?,
        deck: List<String>,
        order: RotationOrder,
        random: Random = Random.Default,
    ): RotationTurn {
        if (pictures.isEmpty()) return RotationTurn(null, emptyList())
        if (pictures.size == 1) return RotationTurn(pictures[0], emptyList())
        return when (order) {
            RotationOrder.IN_TURN -> {
                val at = pictures.indexOf(current)
                RotationTurn(pictures[(at + 1) % pictures.size], emptyList())
            }
            RotationOrder.SHUFFLED -> {
                val left = deck.filter { it in pictures && it != current }
                val fresh = left.ifEmpty { pictures.filter { it != current }.shuffled(random) }
                RotationTurn(fresh.first(), fresh.drop(1))
            }
        }
    }

    /**
     * How long, from [now], until the picture shown since [changedAt] makes way for the next
     * one. Zero or less once it is time; a time ahead of [now] (a clock set back) counts as now.
     */
    fun waitFor(look: RotationLook, changedAt: Long, now: Long): Long {
        val since = if (changedAt > now) 0L else now - changedAt
        return look.millis - since
    }

    /**
     * The picture to show now among [pictures]: [current] while it is still one of them, and
     * otherwise the first.
     */
    fun shown(pictures: List<String>, current: String?): String? =
        current?.takeIf { it in pictures } ?: pictures.firstOrNull()
}

/**
 * How Kiri's live wallpaper on a phone or tablet shows the person's pictures: darkened, blurred
 * and travelling with the pages as a [WallpaperSetup] says (its zoom and pan are not used: every
 * picture fills the screen from its middle), and whether the lock screen gets the same picture.
 */
object PictureWallpaper {
    /** Whether Kiri's live wallpaper shows the person's pictures instead of a scene. */
    const val KEY_ON = "wallpaper.pictures.on"

    /** The [WallpaperSetup] the pictures are drawn with. Its target says where they go. */
    const val KEY_SETUP = "wallpaper.pictures"

    /** What a rotation of pictures starts with: a little darker, and following the pages a little. */
    val DEFAULT_SETUP = WallpaperSetup(dimPercent = 10, scrollPercent = 30, target = WallpaperTarget.BOTH)

    fun setupFromStored(text: String?): WallpaperSetup = if (text == null) DEFAULT_SETUP else WallpaperSetup.fromStored(text)
}

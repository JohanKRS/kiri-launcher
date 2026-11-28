package io.github.johankrs.kiri.core.look

/** How heavy the letters of the names of apps are. */
enum class LabelWeight(val key: String, val weight: Int) {
    LIGHT("light", 300),
    REGULAR("regular", 400),
    MEDIUM("medium", 500);

    companion object {
        fun fromKey(key: String?): LabelWeight? = entries.firstOrNull { it.key == key }
    }
}

/**
 * The typeface of the names of apps. Everything else in Kiri is written in Figtree; the names
 * can also be narrower, which leaves a long name more room on its two lines.
 */
enum class LabelFont(val key: String) {
    /** Kiri's own typeface, as everything else. */
    FIGTREE("figtree"),

    /** Sofia Sans Condensed: narrow, with the soft curves of Figtree. */
    CONDENSED("condensed");

    companion object {
        fun fromKey(key: String?): LabelFont? = entries.firstOrNull { it.key == key }
    }
}

/**
 * How the names of apps are written, on the home screen and in the drawer alike: their
 * typeface, size and weight are the person's to choose.
 */
data class LabelLook(
    /** The size of the letters, in sp. From [SIZE_SP]. */
    val sizeSp: Int = DEFAULT_SIZE_SP,
    val weight: LabelWeight = LabelWeight.REGULAR,
    val font: LabelFont = LabelFont.FIGTREE,
) {
    fun withSize(sp: Int): LabelLook = copy(sizeSp = sp.coerceIn(SIZE_SP))

    companion object {
        val SIZE_SP = 9..18
        const val DEFAULT_SIZE_SP = 12

        const val KEY_SIZE = "labels.size"
        const val KEY_WEIGHT = "labels.weight"
        const val KEY_FONT = "labels.font"

        fun fromStored(string: (key: String) -> String?, int: (key: String) -> Int?): LabelLook {
            return LabelLook(
                weight = LabelWeight.fromKey(string(KEY_WEIGHT)) ?: LabelLook().weight,
                font = LabelFont.fromKey(string(KEY_FONT)) ?: LabelLook().font,
            ).withSize(int(KEY_SIZE) ?: DEFAULT_SIZE_SP)
        }
    }
}

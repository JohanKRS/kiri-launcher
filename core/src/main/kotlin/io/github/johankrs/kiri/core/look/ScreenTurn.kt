package io.github.johankrs.kiri.core.look

/**
 * Whether Kiri turns with the device, chosen apart from the device's own auto-rotate. Held to
 * portrait or to landscape, it still turns the right way up when the device is turned around,
 * as far as the device lets any app (most phones never stand upside down).
 */
enum class ScreenTurn(val key: String) {
    /** As the device's own auto-rotate says, like any app. */
    SYSTEM("system"),

    /** With the device, even while the device's own auto-rotate is off. */
    ALWAYS("always"),

    /** Upright only. */
    PORTRAIT("portrait"),

    /** Lying on its side only. */
    LANDSCAPE("landscape");

    companion object {
        const val KEY = "look.turn"

        /** The one kept under [KEY]; [SYSTEM], as Kiri always was, when none was chosen. */
        fun fromKey(key: String?): ScreenTurn = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

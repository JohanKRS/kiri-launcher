package io.github.johankrs.kiri.core.tv

/** Adjust names and contrast independently from artwork. The safe margin is per edge. */
data class TvReading(
    val size: Int = 0,
    val contrast: Boolean = false,
    val margin: Int = 0,
) {
    val textPercent: Int get() = 100 + 10 * size.coerceIn(SIZES)
    val textScale: Float get() = textPercent / 100f
    val inset: Float get() = margin.coerceIn(MARGINS) / 100f

    fun encode(): String = "$size,${if (contrast) 1 else 0},$margin"

    companion object {
        const val KEY = "tv.home.reading"
        val SIZES = 0..3
        val MARGINS = 0..5

        fun decode(value: String?): TvReading {
            val fields = value?.split(',', limit = 4) ?: return TvReading()
            if (fields.size != 3) return TvReading()
            return TvReading(
                (fields[0].toIntOrNull() ?: 0).coerceIn(SIZES),
                fields[1] == "1",
                (fields[2].toIntOrNull() ?: 0).coerceIn(MARGINS),
            )
        }
    }
}

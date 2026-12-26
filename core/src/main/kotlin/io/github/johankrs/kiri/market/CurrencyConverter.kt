package io.github.johankrs.kiri.market

import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Locale

/**
 * Converts between the real and the currencies a person follows. Each currency is known by
 * its price in reais, which is enough to go from any one of them to any other.
 */
class CurrencyRates(pricesInBase: Map<String, Double>) {
    private val inBase: Map<String, Double> =
        mapOf(Instrument.BASE_CURRENCY to 1.0) + pricesInBase.filter { (code, value) ->
            code != Instrument.BASE_CURRENCY && value > 0.0 && value.isFinite()
        }

    /** The currencies that can be converted, the real first, then in the order given. */
    val codes: List<String> = inBase.keys.toList()

    /** [amount] of [from] in [to], or null when one of them has no price yet. */
    fun convert(amount: Double, from: String, to: String): Double? {
        val source = inBase[from] ?: return null
        val target = inBase[to] ?: return null
        return (amount * source / target).takeIf { it.isFinite() }
    }

    companion object {
        /** Takes the currencies out of what the widget already fetched. */
        fun from(quotes: Map<Instrument, QuoteResult>): CurrencyRates = CurrencyRates(
            quotes.entries
                .filter { it.key.market == Market.FX }
                .mapNotNull { (instrument, result) ->
                    (result as? QuoteResult.Ok)?.quote
                        ?.takeIf { it.instrument == instrument && it.currency == Instrument.BASE_CURRENCY }
                        ?.let { instrument.symbol to it.price }
                }
                .toMap(),
        )
    }
}

/** The amount being converted: typed freely, or changed by steps with minus and plus. */
object ConverterAmount {
    /** How much one tap on minus or plus can change the amount. */
    val STEPS = listOf(1, 10, 100, 1000)
    const val DEFAULT_STEP = 1
    const val MAX = 999_999_999.0
    private const val MAX_TYPED = 12
    private val commaAmount = Regex("[0-9]{1,3}(?:[.][0-9]{3})+,[0-9]*")
    private val dotAmount = Regex("[0-9]{1,3}(?:,[0-9]{3})+[.][0-9]*")

    data class Input(val text: String, val amount: Double?, val ambiguous: Boolean = false)

    private val single = Regex("[0-9]*([.,][0-9]{0,2})?")
    private val ambiguousGroup = Regex("[0-9]{1,3}[.,][0-9]{3}")
    private val integerGroups = Regex("[0-9]{1,3}([.,])[0-9]{3}(?:\\1[0-9]{3})+")
    private val spaced = Regex("[0-9]{1,3}(?:[ \\u00a0\\u202f][0-9]{3})+(?:[,.][0-9]{0,2})?")
    private val sign = Regex("^(?:[A-Za-z]{0,3}\\p{Sc}|[A-Za-z]{3})\\s*")

    /** Preserve invalid input for editing. Never convert a shortened or guessed paste. */
    fun input(raw: String, locale: Locale): Input {
        if (raw.length > 64) return Input(raw.take(64), null)
        val trimmed = raw.trim().replaceFirst(sign, "").trim()
        val number = if (spaced.matches(trimmed)) trimmed.filterNot { it.isWhitespace() } else trimmed
        val normalized = when {
            raw.isBlank() -> return Input("", 0.0)
            number.isEmpty() -> return Input(raw, null)
            ambiguousGroup.matches(number) -> return Input(raw, null, ambiguous = true)
            single.matches(number) -> number
            integerGroups.matches(number) -> number.filter(Char::isDigit)
            commaAmount.matches(number) && number.substringAfterLast(',').length <= 2 -> number.replace(".", "")
            dotAmount.matches(number) && number.substringAfterLast('.').length <= 2 -> number.replace(",", "")
            else -> return Input(raw, null)
        }
        val value = normalized.replace(',', '.').ifEmpty { "0" }.let { if (it == ".") "0" else it }
            .toDoubleOrNull() ?: return Input(raw, null)
        if (value > MAX || normalized.length > MAX_TYPED) return Input(raw, null)
        return Input(clean(normalized, locale), value)
    }

    /** Keeps what makes sense of typed text: digits and one decimal mark, up to two decimals. */
    fun clean(typed: String, locale: Locale): String {
        val mark = DecimalFormatSymbols.getInstance(locale).decimalSeparator
        val out = StringBuilder()
        var decimals = -1
        // Accept grouped amounts pasted with a decimal mark. A single mark stays a decimal.
        val input = if (',' in typed && '.' in typed) {
            val number = typed.filter { it.isDigit() || it == ',' || it == '.' }
            when {
                commaAmount.matches(number) -> number.replace(".", "")
                dotAmount.matches(number) -> number.replace(",", "")
                else -> typed
            }
        } else typed
        for (char in input) {
            when {
                char.isDigit() && decimals < 2 -> {
                    out.append(char)
                    if (decimals >= 0) decimals++
                }
                (char == ',' || char == '.') && decimals < 0 -> {
                    if (out.isEmpty()) out.append('0')
                    out.append(mark)
                    decimals = 0
                }
            }
            if (out.length >= MAX_TYPED) break
        }
        return out.toString()
    }

    /** The number in [text], zero when there is none. */
    fun parse(text: String): Double =
        text.replace(',', '.').trimEnd('.').toDoubleOrNull()?.coerceIn(0.0, MAX) ?: 0.0

    /** `100` or `37,5` as the text of the field: no grouping, decimals only when needed. */
    fun format(amount: Double, locale: Locale): String =
        NumberFormat.getNumberInstance(locale).apply {
            isGroupingUsed = false
            minimumFractionDigits = 0
            maximumFractionDigits = 2
        }.format(amount.coerceIn(0.0, MAX))

    /** One tap on plus ([by] = 1) or minus (-1). Never under zero. */
    fun stepped(amount: Double, step: Int, by: Int): Double = (amount + step * by).coerceIn(0.0, MAX)
}

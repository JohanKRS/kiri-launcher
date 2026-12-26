package io.github.johankrs.kiri.core

import java.util.regex.Pattern

// Both Android's ICU and the JDK implement \X for extended grapheme clusters. Avoid splitting
// emoji sequences, flags and combining accents while retaining the original UTF-16 storage limit.
private val grapheme by lazy { Pattern.compile("\\X") }

fun String.limitName(maxUnits: Int): String {
    if (maxUnits <= 0) return ""
    if (length <= maxUnits) return trimEnd { it.isHighSurrogate() }
    val matcher = grapheme.matcher(this)
    var end = 0
    while (matcher.find() && matcher.end() <= maxUnits) end = matcher.end()
    return substring(0, end).trimEnd { it.isHighSurrogate() }
}

/**
 * The names a person gives to apps. A name belongs to the app (`AppEntry.key`), not to one place
 * it is shown in, so the home screen, the drawer and the menus all show the same one.
 */
object AppNames {
    private const val KEY_PREFIX = "name."

    /** Maximum stored length. The drawer can wrap longer names over several lines. */
    const val MAX_LENGTH = 40

    fun limit(text: String): String = text.limitName(MAX_LENGTH)

    fun storageKey(appKey: String): String = KEY_PREFIX + appKey

    /** The app a saved setting belongs to, or null when the setting is not a name. */
    fun appKeyOf(storageKey: String): String? =
        storageKey.takeIf { it.startsWith(KEY_PREFIX) }?.removePrefix(KEY_PREFIX)?.takeIf { it.isNotEmpty() }

    /**
     * What to save for the name [typed] for an app called [own]: the name without spaces around
     * it, all on one line and no longer than [MAX_LENGTH]. Null when nothing is left, or it is
     * the app's own name again: then nothing is saved and the app follows its own name, also
     * when an update changes it.
     */
    fun clean(typed: String, own: String): String? {
        val name = limit(typed.replace(Regex("\\s+"), " ").trim()).trimEnd()
        return name.takeIf { it.isNotEmpty() && it != own }
    }
}

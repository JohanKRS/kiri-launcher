package io.github.johankrs.kiri.core

import java.text.Normalizer
import java.util.Locale

/** Local-only matching shared by the drawer, app chooser, settings and TV index. */
object LocalSearch {
    private val marks = Regex("\\p{M}+")
    private val spaces = Regex("\\s+")

    fun fold(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(marks, "").lowercase(Locale.ROOT).trim()

    fun words(text: String): List<String> = fold(text).split(spaces).filter { it.isNotEmpty() }

    /** The caller supplies only visible activities. Never search the hidden-app preferences. */
    class Apps(visible: List<AppEntry>) {
        private val names = visible.map { app ->
            val name = if (app.renamed) app.label + " " + app.ownLabel else app.label
            app to fold(name)
        }

        fun matching(query: String): List<AppEntry> {
            val terms = words(query)
            return names.mapNotNull { (app, label) -> app.takeIf { terms.all(label::contains) } }
        }
    }

    /** The first visible position of each initial in display order. Numbers and symbols share #. */
    fun initials(names: List<String>): Map<String, Int> {
        val found = linkedMapOf<String, Int>()
        names.forEachIndexed { index, name ->
            val first = fold(name).takeIf { it.isNotEmpty() }?.codePointAt(0)
            val label = if (first != null && Character.isLetter(first)) {
                String(Character.toChars(Character.toUpperCase(first)))
            } else "#"
            found.putIfAbsent(label, index)
        }
        return found
    }
}

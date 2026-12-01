package io.github.johankrs.kiri.core

/**
 * Shortcuts that other apps ask to put on the home screen: a website added from a browser
 * ("Add to home screen"), a contact, a route, a chat. Android hands each one to the home screen
 * app, which keeps it pinned and opens it.
 *
 * Kiri shows a shortcut as an app of its own on the home screen only, never in the drawer. Its
 * key is shaped like the key of an app (`AppEntry.key`), with the package that made it first,
 * so it has a place, a name and an icon that change like any app's, and it goes into folders.
 * What comes after the package can never be the name of an activity: no class has a `#`.
 */
object PinnedShortcuts {
    private const val MARK = "#shortcut:"

    /** What stands for [id] where an app has the name of its activity. */
    fun activityName(id: String): String = MARK + escape(id)

    /** The key of the shortcut [id] that the app [packageName] made. */
    fun key(packageName: String, id: String): String = "$packageName/${activityName(id)}"

    /** Whether [appKey] is a shortcut rather than an app. */
    fun isShortcut(appKey: String): Boolean = appKey.substringAfter('/', "").startsWith(MARK)

    /** The id the app that made it gave the shortcut [appKey]; null when it is not one. */
    fun idOf(appKey: String): String? {
        val rest = appKey.substringAfter('/', "")
        return if (rest.startsWith(MARK)) unescape(rest.removePrefix(MARK)) else null
    }

    /**
     * Ids are the app's own and may hold anything, but a key is written into the saved home
     * screen, where tabs, line breaks and two more characters separate things (see
     * `HomeLayoutCodec`): those, and `%` itself, are written as `%` and two hex digits.
     */
    private val ESCAPED = setOf('%', '\t', '\n', '\r', '\u001E', '\u001F')

    private fun escape(id: String): String {
        if (id.none { it in ESCAPED }) return id
        return buildString {
            for (char in id) {
                if (char in ESCAPED) append('%').append("%02X".format(char.code)) else append(char)
            }
        }
    }

    private fun unescape(text: String): String {
        if ('%' !in text) return text
        return buildString {
            var index = 0
            while (index < text.length) {
                val char = text[index]
                val code = if (char == '%' && index + 3 <= text.length) text.substring(index + 1, index + 3).toIntOrNull(16) else null
                if (code != null) {
                    append(code.toChar())
                    index += 3
                } else {
                    append(char)
                    index++
                }
            }
        }
    }
}

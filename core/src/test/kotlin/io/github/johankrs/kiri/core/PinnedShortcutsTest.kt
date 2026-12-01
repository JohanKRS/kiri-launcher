package io.github.johankrs.kiri.core

import io.github.johankrs.kiri.core.backup.StoredValue
import io.github.johankrs.kiri.core.layout.GridSize
import io.github.johankrs.kiri.core.layout.HomeLayout
import io.github.johankrs.kiri.core.layout.HomeLayoutCodec
import io.github.johankrs.kiri.core.layout.ItemContent
import io.github.johankrs.kiri.core.layout.folder
import io.github.johankrs.kiri.core.layout.mergeApp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PinnedShortcutsTest {
    private val grid = GridSize(columns = 4, rows = 3)
    private val chrome = "com.android.chrome"
    private val chromeApp = "com.android.chrome/com.google.android.apps.chrome.Main"

    @Test
    fun `a shortcut has the key of an app of the package that made it, and is told apart`() {
        val key = PinnedShortcuts.key(chrome, "webapp-42")
        assertEquals("com.android.chrome/#shortcut:webapp-42", key)
        assertTrue(PinnedShortcuts.isShortcut(key))
        assertEquals("webapp-42", PinnedShortcuts.idOf(key))
        assertEquals(chrome, key.substringBefore('/'))

        assertFalse(PinnedShortcuts.isShortcut(chromeApp))
        assertNull(PinnedShortcuts.idOf(chromeApp))
        assertFalse(PinnedShortcuts.isShortcut("#shortcut:no-package"))
    }

    @Test
    fun `an entry made for a shortcut knows it is one, and an app's does not`() {
        val shortcut = AppEntry(chrome, PinnedShortcuts.activityName("site"), "Site")
        assertTrue(shortcut.isShortcut)
        assertEquals(PinnedShortcuts.key(chrome, "site"), shortcut.key)
        assertFalse(AppEntry(chrome, "com.google.android.apps.chrome.Main", "Chrome").isShortcut)
    }

    @Test
    fun `any id comes back as it was, even one with what separates the saved home screen`() {
        val ids = listOf(
            "https://example.com/app/?a=1&b=2",
            "tab\there",
            "line\nbreak\r",
            "unit\u001Fand\u001Erecord",
            "100%",
            "%41 is not A",
            "ends with %",
            "slash/and@at#hash:colon",
            "",
        )
        for (id in ids) {
            val key = PinnedShortcuts.key(chrome, id)
            assertFalse('\t' in key || '\n' in key || '\r' in key || '\u001F' in key || '\u001E' in key, key)
            assertEquals(id, PinnedShortcuts.idOf(key), key)
        }
    }

    @Test
    fun `a shortcut is saved on the home screen and in a folder like an app`() {
        val site = PinnedShortcuts.key(chrome, "tab\tid\nwith 100%")
        val contact = PinnedShortcuts.key("com.contacts", "person/7")
        val notes = "com.notes/com.notes.Main"
        val placed = HomeLayout()
            .add(ItemContent.App(site), grid)
            .add(ItemContent.App(contact), grid)
            .add(ItemContent.App(notes), grid)
        val notesId = placed.items.single { it.content == ItemContent.App(notes) }.id
        // The contact is dropped onto the app: the two make a folder.
        val layout = placed.mergeApp(contact, notesId, newFolderId = "f1", newName = "Mix")
        assertEquals(listOf(notes, contact), layout.folder("f1")!!.appKeys)
        val read = HomeLayoutCodec.decode(HomeLayoutCodec.encode(layout))
        assertEquals(layout, read)
        assertTrue(read!!.contains(ItemContent.App(site)))
        assertEquals(listOf(notes, contact), read.folder("f1")!!.appKeys)
    }

    @Test
    fun `a shortcut is never taken for an app that moved, nor an app for it`() {
        val site = PinnedShortcuts.key(chrome, "site")
        // Chrome has a single entry: an app key of Chrome that is gone would move to it.
        assertEquals(emptyMap(), AppMoves.find(saved = listOf(site), installed = setOf(chromeApp)))
        // Nor does an app of Chrome that is gone move to one of its shortcuts.
        val old = "com.android.chrome/com.google.android.apps.chrome.Old"
        assertEquals(mapOf(old to chromeApp), AppMoves.find(saved = listOf(old), installed = setOf(chromeApp, site)))
        assertEquals(emptyMap(), AppMoves.find(saved = listOf(old), installed = setOf(site)))
    }

    @Test
    fun `the keys of shortcuts on the home screen are found among the apps the settings mention`() {
        val site = PinnedShortcuts.key(chrome, "site")
        val layout = HomeLayout().add(ItemContent.App(site), grid)
        val settings = mapOf("home.phone.portrait.layout" to StoredValue.Text(HomeLayoutCodec.encode(layout)))
        assertEquals(setOf(site), AppMoves.appKeysIn(settings))
    }
}

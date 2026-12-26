package io.github.johankrs.kiri.core

import io.github.johankrs.kiri.core.backup.StoredValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecentEditTest {
    private val before = mapOf("layout" to StoredValue.Text("folder(a,b)"), "theme" to StoredValue.Text("light"))
    private val after = mapOf("hidden.a" to StoredValue.Flag(true), "theme" to StoredValue.Text("light"))
    private val edit = checkNotNull(RecentEdit.between(before, after, true, "app:a"))

    @Test fun onlyKeepTouchedValuesIncludingAbsentKeys() {
        assertEquals(mapOf("layout" to before["layout"], "hidden.a" to null), edit.previous)
        assertTrue(edit.canUndo(after + ("theme" to StoredValue.Text("dark"))))
        assertNull(RecentEdit.between(after, after))
    }

    @Test fun neverOverwriteLaterChanges() {
        assertFalse(edit.canUndo(after - "hidden.a"))
        assertFalse(edit.canUndo(after + ("layout" to StoredValue.Text("a,b,c"))))
        assertFalse(edit.canUndo(before))
    }
}

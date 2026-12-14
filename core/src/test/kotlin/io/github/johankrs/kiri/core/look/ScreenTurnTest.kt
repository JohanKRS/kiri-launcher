package io.github.johankrs.kiri.core.look

import io.github.johankrs.kiri.core.backup.BackupPart
import kotlin.test.Test
import kotlin.test.assertEquals

class ScreenTurnTest {
    @Test
    fun `a saved choice is read back`() {
        ScreenTurn.entries.forEach { assertEquals(it, ScreenTurn.fromKey(it.key)) }
    }

    @Test
    fun `with nothing chosen, or something unknown, Kiri turns as the device says`() {
        assertEquals(ScreenTurn.SYSTEM, ScreenTurn.fromKey(null))
        assertEquals(ScreenTurn.SYSTEM, ScreenTurn.fromKey("sideways"))
    }

    @Test
    fun `the choice is saved with the rest of the look`() {
        assertEquals(BackupPart.LOOK, BackupPart.of(ScreenTurn.KEY))
    }
}

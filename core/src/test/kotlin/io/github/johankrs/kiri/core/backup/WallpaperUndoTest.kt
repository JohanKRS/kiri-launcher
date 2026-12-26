package io.github.johankrs.kiri.core.backup

import kotlin.test.Test
import kotlin.test.assertEquals

class WallpaperUndoTest {
    @Test fun unrelatedPartsNeverTouchTheSystemImage() {
        assertEquals(WallpaperUndo.UNTOUCHED, WallpaperUndo.decide(false, "8/9", "8/9", true, true))
        assertEquals(WallpaperUndo.UNTOUCHED, WallpaperUndo.decide(false, null, null, false, false))
    }

    @Test fun changingEitherScreenPreservesTheLatestChoice() {
        for (now in listOf("8/12", "11/9", "11/-1", null)) {
            assertEquals(WallpaperUndo.CHANGED_SINCE, WallpaperUndo.decide(true, "8/9", now, true, true))
        }
    }

    @Test fun reapplyRequiresARecordAndTheActualOriginal() {
        assertEquals(WallpaperUndo.MANUAL, WallpaperUndo.decide(true, null, "8/9", true, true))
        assertEquals(WallpaperUndo.MANUAL, WallpaperUndo.decide(true, "8/9", "8/9", false, true))
        assertEquals(WallpaperUndo.MANUAL, WallpaperUndo.decide(true, "8/9", "8/9", true, false))
        assertEquals(WallpaperUndo.REAPPLY, WallpaperUndo.decide(true, "8/-1", "8/-1", true, true))
    }
}

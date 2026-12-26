package io.github.johankrs.kiri.core.tv

import io.github.johankrs.kiri.core.look.GlassLevel
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TvReadingTest {
    @Test fun valuesTravelTogetherAndOldHomesKeepTheirAppearance() {
        val reading = TvReading(3, true, 5)
        val restored = TvLook.fromStored({ if (it == TvReading.KEY) reading.encode() else null }, { null })
        assertEquals(reading, restored.reading)
        assertEquals(130, restored.reading.textPercent)
        assertEquals(4f, restored.copy(focusRing = 0).ringWidth)
        assertEquals(TvReading(), TvReading.decode(null))
        assertEquals(TvReading(), TvReading.decode("bad value"))
        assertEquals(TvReading(0, true, 5), TvReading.decode("-1,1,100"))
    }

    @Test fun previewExplainsTheOutlineOnlyWhenThereIsNoOtherCue() {
        val quiet = TvLook(focusRing = 0, focusZoom = 0, shadow = GlassLevel.OFF, names = TvNameShow.NEVER)
        assertTrue(quiet.needsFocusOutline)
        assertTrue(quiet.copy(names = TvNameShow.ALWAYS).needsFocusOutline)
        assertFalse(quiet.copy(names = TvNameShow.FOCUS).needsFocusOutline)
        assertFalse(quiet.copy(shadow = GlassLevel.LIGHT).needsFocusOutline)
        assertFalse(quiet.copy(focusZoom = 1).needsFocusOutline)
        assertFalse(quiet.copy(focusRing = 1).needsFocusOutline)
        assertFalse(quiet.copy(reading = TvReading(contrast = true)).needsFocusOutline)
    }

    @Test fun atEitherEndTheWholeFocusAndLargeNameFitInsideTheSafeArea() {
        for (size in TvLook.SIZES) for (zoom in TvLook.ZOOMS) for (align in TvAlign.entries) {
            val look = TvLook(
                arrangement = TvArrangement.CAROUSEL, carouselHeight = 1, bannerSize = size,
                focusZoom = zoom, focusRing = 0, align = align, reading = TvReading(3, true, 5),
            )
            for (index in listOf(0, 119)) {
                val p = TvArrange.place(120, look, 540f, index, 0f)
                val card = p.boxes[index]
                val outside = card.width * (p.focusScale - 1f) / 2 + look.ringWidth * p.focusScale
                assertTrue(card.left - outside >= -0.01f && card.right + outside <= TvArrange.WIDTH + 0.01f)
                val labelEnd = card.bottom + TvArrange.NAME_GAP + TvArrange.CAROUSEL_NAME_SHIFT * look.zoomShare +
                    17f * look.reading.textScale
                assertTrue(labelEnd <= 540f)
            }
        }
    }

    @Test fun allAppsReservesMoreSpaceForLargeType() {
        val small = TvAllPlacement.place(0, 120)
        val large = TvAllPlacement.place(0, 120, TvReading(3))
        assertTrue(large.tiles[6].top > small.tiles[6].top)
        assertEquals(small.tiles[0].width, large.tiles[0].width)
    }
}

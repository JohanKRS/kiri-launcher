package io.github.johankrs.kiri.core.tv

import kotlin.test.Test
import kotlin.test.assertTrue

class TvHomeWindowTest {
    @Test fun everyBannerOnScreenIsKeptThroughoutASpringInBothDirections() {
        for (kind in TvArrangement.entries) for (align in TvAlign.entries) {
            for (size in listOf(TvLook.SIZES.first, TvLook.SIZES.last)) for (widgets in listOf(false, true)) {
                val look = TvLook(arrangement = kind, align = align, bannerSize = size, focusZoom = TvLook.ZOOMS.last)
                val horizontal = kind == TvArrangement.CAROUSEL
                val start = TvArrange.place(240, look, 540f, 0, 0f, widgets)
                val end = TvArrange.place(240, look, 540f, 239, start.scroll, widgets)
                for (layout in listOf(start, end)) {
                    val from = start.origin(horizontal)
                    val to = end.origin(horizontal)
                    for (tick in -1..101) {
                        val origin = from + (to - from) * tick / 100
                        val window = layout.window(horizontal, 540f, origin)
                        val shift = origin - layout.origin(horizontal)
                        assertTrue(window.count() < 120)
                        for ((i, box) in layout.boxes.withIndex()) {
                            val visible = if (horizontal) box.right + shift > -24f && box.left + shift < 984f
                            else box.bottom + shift > -24f && box.top + shift < 564f
                            if (visible) assertTrue(i in window)
                        }
                    }
                }
            }
        }
    }

    @Test fun everyDestinationIncludingAllAppsIsComposed() {
        for (kind in TvArrangement.entries) for (align in TvAlign.entries) {
            var scroll = 0f
            for (i in 0..120) {
                val layout = TvArrange.place(121, TvLook(arrangement = kind, align = align), 540f, i, scroll, true)
                scroll = layout.scroll
                val horizontal = kind == TvArrangement.CAROUSEL
                assertTrue(i in layout.window(horizontal, 540f, layout.origin(horizontal)))
            }
        }
    }
}

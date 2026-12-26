package io.github.johankrs.kiri.core.layout

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class BatchAppsTest {
    @Test fun keepFoldersAndSpansWhenAddingManyInOrder() {
        val grid = GridSize(4, 3)
        val initial = HomeLayout()
            .add(ItemContent.Widget("clock"), grid, CellSpan(2, 2))
            .add(ItemContent.Folder("f", "Folder", listOf("a", "b")), grid)
            .add(ItemContent.App("c"), grid)
        val chosen = listOf("c", "b", "a", "d", "d", "e") + List(120) { "app$it" }
        val result = initial.addApps(chosen, grid)
        assertEquals(initial.items, result.items.take(initial.items.size))
        assertEquals(CellPosition(0, 2, 1), result.items[3].position)
        assertEquals(chosen.distinct().drop(3), result.items.drop(3).map { (it.content as ItemContent.App).appKey })
        assertTrue(result.items.all { result.isFree(it.position, it.span, grid, it.id) })
        assertSame(result, result.addApps(chosen, grid))
        assertEquals(result, HomeLayoutCodec.decode(HomeLayoutCodec.encode(result)))
    }

    @Test fun matchesAddingOneAtATimeEvenWhenStartingOnALaterPage() {
        val grid = GridSize(2, 2)
        val before = HomeLayout(pages = 3)
        val keys = List(30) { "app$it" }
        val expected = keys.fold(before) { layout, key -> layout.add(ItemContent.App(key), grid, fromPage = 2) }
        assertEquals(expected, before.addApps(keys, grid, 2))
    }
}

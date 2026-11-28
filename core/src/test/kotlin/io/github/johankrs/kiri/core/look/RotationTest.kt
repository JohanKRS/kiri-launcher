package io.github.johankrs.kiri.core.look

import io.github.johankrs.kiri.core.backup.BackupPart
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RotationTest {
    @Test
    fun `a rotation look is kept and read back, and what is unknown falls back`() {
        for (every in RotationLook.EVERY) {
            for (order in RotationOrder.entries) {
                for (fade in RotationFade.entries) {
                    val look = RotationLook(every, order, fade)
                    assertEquals(look, RotationLook.fromStored(look.stored))
                }
            }
        }
        assertEquals(RotationLook(), RotationLook.fromStored(null))
        assertEquals(RotationLook(), RotationLook.fromStored(""))
        assertEquals(RotationLook(every = RotationLook.EVERY.last), RotationLook.fromStored("99,?,?"))
        assertEquals(RotationLook(order = RotationOrder.IN_TURN, fade = RotationFade.NONE), RotationLook.fromStored("x,in_turn,none"))
    }

    @Test
    fun `the default is an hour, shuffled and soft, and the steps go from a minute to a week`() {
        val look = RotationLook()
        assertEquals(60, look.minutes)
        assertEquals(3_600_000L, look.millis)
        assertEquals(RotationOrder.SHUFFLED, look.order)
        assertEquals(RotationFade.SOFT, look.fade)
        assertEquals(1, RotationLook.EVERY_MINUTES.first())
        assertEquals(7 * 24 * 60, RotationLook.EVERY_MINUTES.last())
        assertTrue(RotationLook.EVERY_MINUTES.toList().zipWithNext().all { (a, b) -> a < b })
        assertEquals(look.copy(every = 0), look.withEvery(-3))
    }

    @Test
    fun `in turn goes round the pictures, and starts again from one that is gone`() {
        val pictures = listOf("a", "b", "c")
        assertEquals("b", RotationDeck.next(pictures, "a", emptyList(), RotationOrder.IN_TURN).next)
        assertEquals("a", RotationDeck.next(pictures, "c", emptyList(), RotationOrder.IN_TURN).next)
        assertEquals("a", RotationDeck.next(pictures, "gone", emptyList(), RotationOrder.IN_TURN).next)
    }

    @Test
    fun `shuffled shows every picture once before any comes again, and never the same twice in a row`() {
        val pictures = listOf("a", "b", "c", "d", "e")
        val random = Random(7)
        var current: String? = "a"
        var deck = emptyList<String>()
        val seen = mutableListOf<String>()
        repeat(40) {
            val turn = RotationDeck.next(pictures, current, deck, RotationOrder.SHUFFLED, random)
            assertNotEquals(current, turn.next)
            current = turn.next
            deck = turn.deck
            seen += current!!
        }
        // Dealt in rounds of the four not on screen: each round holds four different ones.
        for (round in seen.chunked(4).dropLast(1)) assertEquals(round.size, round.toSet().size)
        assertEquals(pictures.toSet(), seen.toSet())
    }

    @Test
    fun `a shuffled deck forgets pictures taken out, and one or none do not turn`() {
        val turn = RotationDeck.next(listOf("a", "c"), "a", listOf("b", "c"), RotationOrder.SHUFFLED)
        assertEquals("c", turn.next)
        assertEquals(emptyList(), turn.deck)
        assertEquals(RotationTurn("a", emptyList()), RotationDeck.next(listOf("a"), "a", emptyList(), RotationOrder.SHUFFLED))
        assertNull(RotationDeck.next(emptyList(), "a", listOf("a"), RotationOrder.IN_TURN).next)
    }

    @Test
    fun `the wait counts from the last change, and a clock set back counts as now`() {
        val look = RotationLook(every = 0)
        assertEquals(60_000L, RotationDeck.waitFor(look, changedAt = 1_000, now = 1_000))
        assertEquals(10_000L, RotationDeck.waitFor(look, changedAt = 1_000, now = 51_000))
        assertTrue(RotationDeck.waitFor(look, changedAt = 1_000, now = 200_000) <= 0)
        assertEquals(60_000L, RotationDeck.waitFor(look, changedAt = 500_000, now = 1_000))
    }

    @Test
    fun `the picture shown is the current one while it is there, else the first`() {
        assertEquals("b", RotationDeck.shown(listOf("a", "b"), "b"))
        assertEquals("a", RotationDeck.shown(listOf("a", "b"), "gone"))
        assertNull(RotationDeck.shown(emptyList(), "a"))
    }

    @Test
    fun `the pictures' settings go with the wallpaper in a backup`() {
        assertEquals(BackupPart.WALLPAPER, BackupPart.of(RotationLook.KEY))
        assertEquals(BackupPart.WALLPAPER, BackupPart.of(PictureWallpaper.KEY_ON))
        assertEquals(BackupPart.WALLPAPER, BackupPart.of(PictureWallpaper.KEY_SETUP))
        assertEquals(PictureWallpaper.DEFAULT_SETUP, PictureWallpaper.setupFromStored(null))
        val setup = WallpaperSetup(dimPercent = 30, blurDp = 4, target = WallpaperTarget.HOME)
        assertEquals(setup, PictureWallpaper.setupFromStored(setup.stored))
    }
}

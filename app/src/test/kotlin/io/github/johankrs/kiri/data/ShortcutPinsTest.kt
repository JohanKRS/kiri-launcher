package io.github.johankrs.kiri.data

import io.github.johankrs.kiri.core.FormFactor
import io.github.johankrs.kiri.core.GridProfile
import io.github.johankrs.kiri.core.PinnedShortcuts
import io.github.johankrs.kiri.core.Surface
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class ShortcutPinsTest {
    private val profile = GridProfile(Surface.HOME, FormFactor.TABLET, true)
    private val key = PinnedShortcuts.key("browser", "one/new\nsite")

    private fun withDirectory(run: suspend (File) -> Unit) {
        val directory = createTempDirectory("kiri-pin").toFile()
        try {
            runBlocking { run(directory) }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun cancellingSheetAfterAcceptanceDoesNotCancelPlacement() = withDirectory { directory ->
        val accepted = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val items = mutableListOf<String>()
        val pins = ShortcutPins(directory) { grid, item, page ->
            accepted.complete(Unit)
            release.await()
            assertEquals(profile, grid)
            assertEquals(3, page)
            items.add(item)
        }
        val answer = pins.submit(profile, key, 3, { true }, { error("refused") })
        kotlinx.coroutines.coroutineScope {
            val waiter = launch { answer.await() }
            accepted.await()
            waiter.cancelAndJoin()
            release.complete(Unit)
        }
        assertTrue(answer.await())
        pins.recover(setOf(key))
        assertEquals(listOf(key), items)
        assertTrue(directory.listFiles()!!.isEmpty())
    }

    @Test fun persistenceFailureIsRetriedOnceWithTheOriginalGrid() = withDirectory { directory ->
        var failures = 0
        val pins = ShortcutPins(directory) { _, _, _ -> throw IOException("full") }
        assertFalse(pins.submit(profile, key, 5, { true }, { failures++ }).await())
        assertEquals(1, failures)
        assertEquals(1, directory.listFiles()!!.size)
        val seen = mutableListOf<Triple<GridProfile, String, Int>>()
        val afterRestart = ShortcutPins(directory) { grid, item, page -> seen.add(Triple(grid, item, page)) }
        repeat(2) { afterRestart.recover(setOf(key)) }
        assertEquals(listOf(Triple(profile, key, 5)), seen)
    }

    @Test fun declinedOrRemovedShortcutIsNotRecreated() = withDirectory { directory ->
        var attempts = 0
        val pins = ShortcutPins(directory) { _, _, _ -> attempts++; throw IOException("full") }
        assertFalse(pins.submit(profile, key, 1, { false }, {}).await())
        assertTrue(directory.listFiles()!!.isEmpty())
        assertFalse(pins.submit(profile, key, 1, { true }, {}).await())
        pins.recover(emptySet())
        pins.recover(setOf(key))
        assertEquals(1, attempts)
        assertTrue(directory.listFiles()!!.isEmpty())
    }
}

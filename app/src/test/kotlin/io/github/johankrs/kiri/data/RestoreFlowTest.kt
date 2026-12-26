package io.github.johankrs.kiri.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import io.github.johankrs.kiri.core.FormFactor
import io.github.johankrs.kiri.core.backup.Backup
import io.github.johankrs.kiri.core.backup.BackupFile
import io.github.johankrs.kiri.core.backup.BackupInfo
import io.github.johankrs.kiri.core.backup.BackupPart
import io.github.johankrs.kiri.core.backup.StoredValue
import io.github.johankrs.kiri.core.layout.GridSize
import io.github.johankrs.kiri.core.layout.HomeLayout
import io.github.johankrs.kiri.core.layout.HomeLayoutCodec
import io.github.johankrs.kiri.core.layout.ItemContent
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RestoreFlowTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val settings = SettingsStore(PreferenceDataStoreFactory.create(scope = scope) {
        File(context.filesDir, "restore.preferences_pb")
    })
    private val studio = WallpaperStudio(context)
    private val backups = Backups(context, settings, studio)
    private val screen = IntSize(64, 96)
    private val key = "home.phone.portrait.layout"

    @After fun close() = scope.cancel()

    private fun picture(color: Int): ByteArray = ByteArrayOutputStream().use {
        val bitmap = createBitmap(16, 12)
        bitmap.eraseColor(color)
        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        bitmap.recycle()
        it.toByteArray()
    }

    private suspend fun open(): OpenedBackup {
        val layout = HomeLayout().add(ItemContent.App("test/Main"), GridSize(4, 6))
        val backup = Backup(
            BackupInfo(1L, "test", FormFactor.PHONE, "1"),
            mapOf(key to StoredValue.Text(HomeLayoutCodec.encode(layout))),
            emptyMap(),
            wallpaper = picture(Color.BLUE),
        )
        val file = File(context.cacheDir, "source.kiri")
        file.outputStream().use { BackupFile.write(backup, it) }
        assertTrue(backups.open(Uri.fromFile(file), FormFactor.PHONE) { true })
        return assertNotNull(backups.opened)
    }

    @Test fun layoutOnlyRoundTripPreservesPhotoAndRemovesFirstLayout() = exercise {
        val before = assertNotNull(settings.dumpAll())
        val green = picture(Color.GREEN)
        assertTrue(studio.restoreOriginal(green.inputStream()))
        val original = assertNotNull(studio.sourceAndScreenIds())
        val file = open()
        assertEquals(before, settings.dumpAll())
        val result = backups.restore(file, setOf(BackupPart.HOME), null, screen, 1f)
        assertFalse(assertNotNull(result).incomplete)
        assertTrue(key in assertNotNull(settings.dumpAll()))
        val undo = File(context.noBackupFilesDir, "before-restore.kiri")
        assertNull(assertNotNull(undo.inputStream().use { BackupFile.read(it) }).wallpaper)
        val reopened = Backups(context, settings, WallpaperStudio(context))
        assertEquals(backups.undoAt, assertNotNull(reopened.undoAt))
        assertTrue(assertNotNull(reopened.undo(screen, 1f)).undone)
        assertFalse(undo.exists())
        assertEquals(before, settings.dumpAll())
        assertEquals(original, studio.sourceAndScreenIds())
        assertContentEquals(green, studio.openOriginal(4096)?.use { it.readBytes() })
    }

    @Test fun replacingAndClosingPreviewsReleasesPicturesWithoutApplyingAnything() = exercise {
        val before = settings.dumpAll()
        val first = open()
        assertTrue(first.input.hasPicture)
        assertNull(first.backup.wallpaper)
        val second = open()
        assertFailsWith<IOException> { first.input.rewindPicture() }
        backups.discardPreview(first)
        assertNotNull(second.input.rewindPicture())
        backups.discardPreview(second)
        assertNull(backups.opened)
        assertFailsWith<IOException> { second.input.rewindPicture() }
        assertNull(backups.restore(second, setOf(BackupPart.HOME), null, screen, 1f))
        assertNull(backups.undoAt)
        assertEquals(before, settings.dumpAll())
    }

    @Test fun interruptedSourceCopyKeepsTheOriginalAndRemovesItsPartial() = exercise {
        val green = picture(Color.GREEN)
        assertTrue(studio.restoreOriginal(green.inputStream()))
        val stamp = studio.sourceAndScreenIds()
        val broken = object : InputStream() {
            override fun read(): Int = throw IOException("interrupted")
        }
        assertFalse(studio.restoreOriginal(broken))
        assertFalse(File(context.filesDir, "wallpaper/incoming").exists())
        assertEquals(stamp, studio.sourceAndScreenIds())
        assertContentEquals(green, studio.openOriginal(4096)?.use { it.readBytes() })
    }

    @Test fun undoAfterFirstPhotoImportLeavesNoSourceForFutureBackups() = exercise {
        val before = settings.dumpAll()
        assertNull(studio.openOriginal(4096))
        val imported = backups.restore(open(), setOf(BackupPart.WALLPAPER), null, IntSize.Zero, 1f)
        assertTrue(assertNotNull(imported).sourceReplaced)
        assertNotNull(studio.openOriginal(4096)).close()
        // Recreate the manager and the studio, as after a restart.
        val next = WallpaperStudio(context)
        val reopened = Backups(context, settings, next)
        val report = assertNotNull(reopened.undo(screen, 1f))
        assertTrue(report.undone)
        assertFalse(report.incomplete)
        assertNull(next.openOriginal(4096)?.use { it.readBytes() })
        assertEquals(0, next.version)
        assertNull(next.sourceAndScreenIds())
        assertEquals(before, settings.dumpAll())
        assertFalse(assertNotNull(reopened.current(FormFactor.PHONE)).hasWallpaper)
    }

    @Test fun aNewPhotoWinsEvenIfTheUndoneImportCreatedTheFirstSource() = exercise {
        assertNull(studio.openOriginal(4096))
        val imported = backups.restore(open(), setOf(BackupPart.WALLPAPER), null, IntSize.Zero, 1f)
        assertTrue(assertNotNull(imported).sourceReplaced)
        val red = picture(Color.RED)
        val file = File(context.cacheDir, "later.png").apply { writeBytes(red) }
        assertTrue(studio.choose(Uri.fromFile(file)))
        val result = assertNotNull(backups.undo(screen, 1f))
        assertTrue(result.wallpaperKept)
        assertContentEquals(red, studio.openOriginal(4096)?.use { it.readBytes() })
    }

    @Test fun undoFirstSuccessfulImportDoesNotClearTheAndroidWallpaper() = exercise {
        val manager = android.app.WallpaperManager.getInstance(context)
        val report = assertNotNull(backups.restore(open(), setOf(BackupPart.WALLPAPER), null, screen, 1f))
        assertTrue(report.wallpaperOk)
        assertTrue(report.sourceReplaced)
        val homeId = manager.getWallpaperId(android.app.WallpaperManager.FLAG_SYSTEM)
        val lockId = manager.getWallpaperId(android.app.WallpaperManager.FLAG_LOCK)
        val result = assertNotNull(backups.undo(screen, 1f))
        assertFalse(result.incomplete)
        assertTrue(result.wallpaperNeedsChoice)
        assertEquals(homeId, manager.getWallpaperId(android.app.WallpaperManager.FLAG_SYSTEM))
        assertEquals(lockId, manager.getWallpaperId(android.app.WallpaperManager.FLAG_LOCK))
        assertNull(studio.openOriginal(4096)?.use { it.readBytes() })
    }

    @Test fun growingBeyondTheLimitAfterPreviewStopsTheWholeRestoreBeforeItsFirstEdit() = exercise {
        val incoming = open()
        assertFalse(incoming.pictureBlocked)
        assertTrue(BackupPart.WALLPAPER in incoming.parts)
        assertTrue(studio.restoreOriginal(picture(Color.RED).inputStream()))
        val original = File(context.filesDir, "wallpaper/original")
        java.io.RandomAccessFile(original, "rw").use { it.setLength(BackupFile.MAX_WALLPAPER + 1) }
        val before = settings.dumpAll()
        assertNull(backups.restore(incoming, setOf(BackupPart.HOME, BackupPart.WALLPAPER), null, screen, 1f))
        assertEquals(BackupFile.MAX_WALLPAPER + 1, original.length())
        assertEquals(before, settings.dumpAll())
        assertNull(backups.undoAt)
        assertFalse(File(context.noBackupFilesDir, "before-restore.kiri.part").exists())
        backups.discardPreview(incoming)
    }

    @Test fun anOversizedSourceIsNotMistakenForAnEmptyStudio() = exercise {
        assertTrue(studio.restoreOriginal(picture(Color.GREEN).inputStream()))
        val original = File(context.filesDir, "wallpaper/original")
        java.io.RandomAccessFile(original, "rw").use { it.setLength(BackupFile.MAX_WALLPAPER + 1) }
        val before = settings.dumpAll()
        val id = studio.sourceAndScreenIds()
        val incoming = open()
        assertTrue(incoming.pictureBlocked)
        assertFalse(BackupPart.WALLPAPER in incoming.parts)
        assertNull(backups.restore(incoming, setOf(BackupPart.WALLPAPER, BackupPart.HOME), null, screen, 1f))
        assertEquals(BackupFile.MAX_WALLPAPER + 1, original.length())
        assertEquals(id, studio.sourceAndScreenIds())
        assertEquals(before, settings.dumpAll())
        assertNull(backups.undoAt)
        // The same preview can still be applied without replacing the oversize photo.
        assertNotNull(backups.restore(incoming, setOf(BackupPart.HOME), null, screen, 1f))
        assertEquals(id, studio.sourceAndScreenIds())
        assertEquals(BackupFile.MAX_WALLPAPER + 1, original.length())
    }

    @Test fun newPhotoChosenAfterImportWinsEvenBeforeItReachesAndroid() = exercise {
        assertTrue(studio.restoreOriginal(picture(Color.GREEN).inputStream()))
        val report = backups.restore(open(), setOf(BackupPart.WALLPAPER), null, screen, 1f)
        assertTrue(assertNotNull(report).sourceReplaced)
        val red = picture(Color.RED)
        assertTrue(studio.restoreOriginal(red.inputStream()))
        val result = assertNotNull(backups.undo(screen, 1f))
        assertTrue(result.wallpaperKept)
        assertContentEquals(red, studio.openOriginal(4096)?.use { it.readBytes() })
    }

    @Test fun rejectedRenderingDoesNotLoseThePreviousLocalOriginal() = exercise {
        val green = picture(Color.GREEN)
        assertTrue(studio.restoreOriginal(green.inputStream()))
        val report = backups.restore(open(), setOf(BackupPart.WALLPAPER), null, IntSize.Zero, 1f)
        assertFalse(assertNotNull(report).wallpaperOk)
        assertNotNull(backups.undoAt)
        assertTrue(assertNotNull(backups.undo(screen, 1f)).wallpaperNeedsChoice)
        assertContentEquals(green, studio.openOriginal(4096)?.use { it.readBytes() })
    }

    // Android state is published on Main. Drain it while the real file and DataStore work runs.
    @Test fun twoExportsToTheSameDocumentCannotInterleave() = exercise {
        val document = File(context.cacheDir, "shared.kiri").apply { writeText("original") }
        val uri = Uri.fromFile(document)
        val manual = File(context.cacheDir, "manual").apply { writeText("manual") }
        val auto = File(context.cacheDir, "auto").apply { writeText("auto") }
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        coroutineScope {
            val first = async(Dispatchers.IO) {
                backups.writeOver(uri, manual) {
                    entered.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                }
            }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            val second = async(start = CoroutineStart.UNDISPATCHED) { backups.writeOver(uri, auto) {} }
            try {
                assertFalse(second.isCompleted)
            } finally {
                release.countDown()
            }
            first.await()
            second.await()
        }
        assertEquals("auto", document.readText())
        assertTrue(context.noBackupFilesDir.listFiles().orEmpty().none { it.name.startsWith("previous-") })
    }

    private fun exercise(test: suspend () -> Unit) = runBlocking {
        val job = async(Dispatchers.IO) { test() }
        withTimeout(20_000) {
            while (!job.isCompleted) {
                shadowOf(Looper.getMainLooper()).idle()
                delay(5)
            }
            job.await()
        }
    }
}

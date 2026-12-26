package io.github.johankrs.kiri.core.backup

import io.github.johankrs.kiri.core.FormFactor
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.CancellationException
import kotlin.io.path.createTempDirectory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupTransferTest {
    private val metadata = Backup(BackupInfo(123L, "Test", FormFactor.TV, "1"), emptyMap(), emptyMap())

    private fun withFiles(block: (File, File) -> Unit) {
        val directory = createTempDirectory("kiri-backup").toFile()
        try {
            block(File(directory, "archive"), File(directory, "picture"))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun previewOwnsItsPictureUntilClosedAndWorksAfterTheProviderChanges() = withFiles { archive, picture ->
        val raw = Random(11).nextBytes(190_002)
        picture.writeBytes(raw)
        picture.inputStream().use { BackupTransfer.stage(archive, metadata, it) }
        val pending = assertNotNull(BackupFile.readForRestore(archive.inputStream(), archive.parentFile))
        archive.writeText("updated")
        pending.use {
            assertTrue(it.hasPicture)
            assertNull(it.backup.wallpaper)
            assertEquals(metadata.info, it.backup.info)
            repeat(2) { assertContentEquals(raw, assertNotNull(pending.rewindPicture()).readBytes()) }
        }
        assertFailsWith<IOException> { pending.rewindPicture() }
        assertEquals(2, archive.parentFile.listFiles()?.size)
    }

    @Test fun cancelledOrInvalidPreviewLeavesNoPictureOrPartial() = withFiles { archive, picture ->
        picture.writeBytes(Random(9).nextBytes(500_123))
        picture.inputStream().use { BackupTransfer.stage(archive, metadata, it) }
        var count = 0
        assertFailsWith<CancellationException> {
            BackupFile.readForRestore(archive.inputStream().buffered(65536), archive.parentFile) {
                if (++count == 9) throw CancellationException()
            }
        }
        archive.writeBytes(archive.readBytes().copyOf(110_000))
        assertNull(BackupFile.readForRestore(archive.inputStream(), archive.parentFile))
        assertEquals(2, archive.parentFile.listFiles()?.size)
    }

    @Test fun fingerprintAndZipUseTheSameOriginalEvenAfterReplacement() = withFiles { archive, picture ->
        val raw = Random(1234).nextBytes(512 * 1024 + 91)
        picture.writeBytes(raw)
        picture.inputStream().use { source ->
            assertEquals(
                Backup.fingerprint(emptyMap(), emptyMap(), null, raw),
                Backup.fingerprintStream(emptyMap(), emptyMap(), null, source),
            )
            val another = File(picture.path + ".new").apply { writeText("next") }
            assertTrue(another.renameTo(picture))
            BackupTransfer.stage(archive, metadata, source)
        }
        assertContentEquals(raw, archive.inputStream().use { BackupFile.read(it) }?.wallpaper)
        assertFailsWith<IOException> { BackupFile.verify(archive, 3) }
    }

    @Test fun cancellationAndTruncationDoNotPublishPartialFiles() = withFiles { archive, picture ->
        picture.writeBytes(ByteArray(1024 * 1024))
        var blocks = 0
        assertFailsWith<CancellationException> {
            picture.inputStream().use { source ->
                BackupTransfer.stage(archive, metadata, source) {
                    if (++blocks == 5) throw CancellationException()
                }
            }
        }
        assertFalse(archive.exists())
        BackupTransfer.stage(archive, metadata, null)
        val bytes = archive.readBytes()
        for (changed in listOf(bytes.copyOf(12), bytes + 1.toByte(), bytes.clone().also { it[8]++ })) {
            assertFailsWith<IOException> { BackupTransfer.verify(archive, changed.inputStream()) {} }
        }
        archive.writeBytes(bytes.copyOf(bytes.size - 32))
        assertFailsWith<IOException> { BackupFile.verify(archive, null) }
    }

    @Test fun singleFileRollbackOnFailedWriteOrReadback() = withFiles { archive, previous ->
        val old = "last known good".toByteArray()
        archive.writeBytes(Random(7).nextBytes(200_000))
        for (mode in 0..2) {
            val destination = ByteArrayOutputStream().apply { write(old) }
            var writes = 0
            assertFailsWith<Exception> {
                BackupTransfer.replace(archive, previous, { destination.toByteArray().inputStream() }, {
                    destination.reset()
                    if (++writes == 1) {
                        object : OutputStream() {
                            override fun write(b: Int) {
                                when (mode) {
                                    0 -> throw IOException("ENOSPC")
                                    1 -> throw CancellationException()
                                    else -> Unit // provider falsely reports success
                                }
                            }
                        }
                    } else destination
                }) {}
            }
            assertContentEquals(old, destination.toByteArray())
            assertFalse(previous.exists())
            assertFalse(File(previous.path + ".part").exists())
        }
    }

    @Test fun recoverySurvivesProviderLossUntilNextSuccessfulRun() = withFiles { archive, previous ->
        archive.writeText("new")
        assertFailsWith<IOException> {
            BackupTransfer.replace(archive, previous, { "old".byteInputStream() }, { throw IOException("offline") }) {}
        }
        assertEquals("old", previous.readText())
        val destination = ByteArrayOutputStream()
        BackupTransfer.replace(archive, previous, { destination.toByteArray().inputStream() }, { destination }) {}
        assertEquals("new", destination.toString())
        assertFalse(previous.exists())
    }

    @Test fun cancellationJustBeforePublishingLeavesNoStaleRecoveryFile() = withFiles { archive, previous ->
        archive.writeText("new")
        var checks = 0
        assertFailsWith<CancellationException> {
            BackupTransfer.replace(archive, previous, { "previous".byteInputStream() }, { error("overwritten") }) {
                if (++checks == 3) throw CancellationException()
            }
        }
        assertFalse(previous.exists())
        assertFalse(File(previous.path + ".part").exists())
    }

    @Test fun recoveryRollsBackToTheLatestCompleteDocumentAfterAnInterruption() = withFiles { archive, previous ->
        archive.writeText("new")
        val old = ByteArrayOutputStream().also { BackupFile.write(metadata, it) }.toByteArray()
        val newer = ByteArrayOutputStream().also {
            BackupFile.write(Backup(metadata.info, emptyMap(), emptyMap(), wallpaper = Random(17).nextBytes(130_000)), it)
        }.toByteArray()
        for (candidate in listOf(newer, newer.copyOf(newer.size - 32), newer.copyOf(89), ByteArray(0))) {
            previous.writeBytes(old)
            val destination = ByteArrayOutputStream().apply { write(candidate) }
            var writes = 0
            assertFailsWith<IOException> {
                BackupTransfer.replace(archive, previous, { destination.toByteArray().inputStream() }, {
                    destination.reset()
                    if (++writes == 1) throw IOException("ENOSPC")
                    destination
                }) {}
            }
            assertContentEquals(if (candidate === newer) newer else old, destination.toByteArray())
            assertFalse(previous.exists())
        }
    }

    @Test fun failureBeforeTruncationNeverOpensTheDestination() = withFiles { archive, previous ->
        archive.writeText("new")
        assertFailsWith<IOException> {
            BackupTransfer.replace(archive, previous, { throw IOException("permission") }, { error("overwritten") }) {}
        }
        assertFalse(previous.exists())
    }
}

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

    @Test fun failureBeforeTruncationNeverOpensTheDestination() = withFiles { archive, previous ->
        archive.writeText("new")
        assertFailsWith<IOException> {
            BackupTransfer.replace(archive, previous, { throw IOException("permission") }, { error("overwritten") }) {}
        }
        assertFalse(previous.exists())
    }
}

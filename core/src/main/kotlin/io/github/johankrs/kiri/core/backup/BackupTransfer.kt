package io.github.johankrs.kiri.core.backup

import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * All operations run on the I/O dispatcher. A caller holds the lock for its own staging file.
 * A single open descriptor pins the original across a concurrent rename by the wallpaper editor.
 */
object BackupTransfer {
    private const val BUFFER = 64 * 1024
    const val MAX_FILE = 96L * 1024 * 1024

    /** The caller deletes [file] after publishing it, or moves it into place for Undo. */
    fun stage(file: File, backup: Backup, picture: FileInputStream?, checkActive: () -> Unit = {}) {
        val length = picture?.channel?.size()
        picture?.channel?.position(0)
        file.parentFile?.mkdirs()
        try {
            file.outputStream().use { raw ->
                val sink = raw.buffered(BUFFER)
                BackupFile.writeStream(backup, sink, picture, checkActive)
                sink.flush()
                raw.fd.sync()
            }
            BackupFile.verify(file, length, checkActive)
        } catch (problem: Throwable) {
            file.delete()
            throw problem
        }
    }

    fun copy(file: File, output: OutputStream, checkActive: () -> Unit) {
        file.inputStream().use { it.transfer(output, checkActive) }
    }

    /** Some document providers silently truncate or append. Compare the bytes after close. */
    fun verify(file: File, stored: InputStream, checkActive: () -> Unit) {
        val actual = DataInputStream(stored)
        val expected = ByteArray(BUFFER)
        val got = ByteArray(BUFFER)
        file.inputStream().use { input ->
            while (true) {
                checkActive()
                val size = input.read(expected)
                if (size < 0) break
                actual.readFully(got, 0, size)
                for (i in 0 until size) if (expected[i] != got[i]) throw IOException("Backup mismatch")
            }
            if (actual.read() != -1) throw IOException("Unexpected trailing data")
        }
    }

    /**
     * A single SAF document cannot be atomically renamed. Save its current contents before
     * opening the truncating stream. A killed process or an unavailable provider leaves the
     * private recovery file in place until the next successful replacement at the same URI.
     */
    fun replace(
        staged: File,
        previous: File,
        read: () -> InputStream,
        overwrite: () -> OutputStream,
        checkActive: () -> Unit,
    ) {
        val recovering = previous.exists()
        previous.parentFile?.mkdirs()
        val partial = File(previous.path + ".part")
        try {
            read().use { input ->
                partial.outputStream().use { output ->
                    input.transfer(output, checkActive)
                    output.fd.sync()
                }
            }
            // Retry after a crash or provider loss. Keep the private copy if the destination is
            // incomplete, but never roll back over a newer, valid backup at the same location.
            val keep = partial.length() > 0 && (!recovering || BackupFile.completeArchive(partial, checkActive))
            checkActive()
            if (keep && !partial.renameTo(previous)) throw IOException("Could not keep previous file")
        } finally {
            partial.delete()
        }
        fun publish(file: File, check: () -> Unit) {
            overwrite().use { copy(file, it, check) }
            read().use { verify(file, it, check) }
        }
        try {
            publish(staged, checkActive)
        } catch (problem: Throwable) {
            // Even on cancellation, finish rolling back the already truncated document.
            if (previous.exists()) {
                try {
                    publish(previous) {}
                    previous.delete()
                } catch (rollback: Exception) {
                    problem.addSuppressed(rollback)
                }
            }
            throw problem
        }
        previous.delete()
    }

    private fun InputStream.transfer(output: OutputStream, checkActive: () -> Unit) {
        val buffer = ByteArray(BUFFER)
        var total = 0L
        while (true) {
            checkActive()
            val count = read(buffer)
            if (count < 0) return
            total += count
            if (total > MAX_FILE) throw IOException("Document too large")
            output.write(buffer, 0, count)
        }
    }
}

package io.github.johankrs.kiri.core.backup

import io.github.johankrs.kiri.core.FormFactor
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.random.Random

/** Run with :core:checkBackupMemory, in a separate JVM whose heap cannot fit the picture. */
object BackupMemoryCheck {
    @JvmStatic fun main(args: Array<String>) {
        val root = createTempDirectory("kiri-heap-test").toFile()
        try {
            val original = File(root, "original")
            val archive = File(root, "staged")
            val published = File(root, "published")
            val random = Random(459926)
            val buffer = ByteArray(64 * 1024)
            original.outputStream().use { output ->
                repeat(1024) { output.write(random.nextBytes(buffer)) }
            }
            check(original.length() == BackupFile.MAX_WALLPAPER)
            val backup = Backup(BackupInfo(1, "Test", FormFactor.TV, "1"), emptyMap(), emptyMap())
            original.inputStream().use { picture ->
                check(Backup.fingerprintStream(backup.settings, backup.market, null, picture).isNotEmpty())
                BackupTransfer.stage(archive, backup, picture)
            }
            published.outputStream().use { BackupTransfer.copy(archive, it) {} }
            published.inputStream().use { BackupTransfer.verify(archive, it) {} }
            val pending = BackupFile.readForRestore(published.inputStream().buffered(buffer.size), root)
            checkNotNull(pending).use {
                check(it.backup.wallpaper == null && it.hasPicture)
                BackupTransfer.verify(original, checkNotNull(it.rewindPicture())) {}
            }
            check(root.listFiles()?.size == 3)
            println("Verified ${original.length()} bytes. Archive ${archive.length()} bytes. JVM max heap ${Runtime.getRuntime().maxMemory()} bytes.")
        } finally {
            root.deleteRecursively()
        }
    }
}

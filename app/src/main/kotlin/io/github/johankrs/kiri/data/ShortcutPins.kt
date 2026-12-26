package io.github.johankrs.kiri.data

import io.github.johankrs.kiri.core.FormFactor
import io.github.johankrs.kiri.core.GridProfile
import io.github.johankrs.kiri.core.PinnedShortcuts
import io.github.johankrs.kiri.core.Surface
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Lives with the repository, independent of a pin sheet or its activity. A private receipt
 * bridges Android's acceptance and the DataStore edit, including process restarts. Recovery
 * only replays keys that Android confirms as pinned. The edit itself is idempotent.
 */
internal class ShortcutPins(
    private val directory: File,
    private val place: suspend (GridProfile, String, Int) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()

    fun submit(
        profile: GridProfile,
        key: String,
        page: Int,
        accept: () -> Boolean,
        onFailure: () -> Unit,
    ): Deferred<Boolean> = scope.async {
        val saved = try {
            lock.withLock {
                directory.mkdirs()
                val receipt = File.createTempFile("pin-", ".pending", directory)
                var accepted = false
                try {
                    receipt.outputStream().use { raw ->
                        val output = DataOutputStream(raw)
                        output.writeUTF(profile.formFactor.name)
                        output.writeBoolean(profile.landscape)
                        output.writeInt(page)
                        output.writeUTF(key)
                        output.flush()
                        raw.fd.sync()
                    }
                    accepted = accept()
                    if (!accepted) return@withLock false
                    place(profile, key, page)
                    receipt.delete()
                    true
                } finally {
                    if (!accepted) receipt.delete()
                }
            }
        } catch (_: IOException) {
            false
        } catch (_: RuntimeException) {
            false
        }
        if (!saved) onFailure()
        saved
    }

    suspend fun recover(pinned: Set<String>) = withContext(Dispatchers.IO) {
        lock.withLock {
            directory.listFiles()?.forEach { receipt ->
                if (!receipt.name.endsWith(".pending")) return@forEach
                val request = runCatching {
                    DataInputStream(receipt.inputStream()).use { input ->
                        val device = FormFactor.valueOf(input.readUTF())
                        val profile = GridProfile(Surface.HOME, device, input.readBoolean())
                        val page = input.readInt()
                        Triple(profile, input.readUTF(), page)
                    }
                }.getOrNull()
                if (request != null && request.second in pinned && PinnedShortcuts.isShortcut(request.second)) {
                    try {
                        place(request.first, request.second, request.third)
                    } catch (_: IOException) {
                        return@forEach // Keep the receipt until storage is available.
                    }
                }
                receipt.delete()
            }
        }
    }
}

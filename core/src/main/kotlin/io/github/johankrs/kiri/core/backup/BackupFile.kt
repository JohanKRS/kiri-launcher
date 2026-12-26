package io.github.johankrs.kiri.core.backup

import io.github.johankrs.kiri.core.FormFactor
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONObject

/** Where and when a backup was made. */
data class BackupInfo(
    /** Milliseconds since 1970, in UTC. */
    val createdAt: Long,
    /** The name of the device, as it calls itself. */
    val device: String,
    val formFactor: FormFactor,
    val appVersion: String,
    /** The version of the file's layout it was written with. */
    val format: Int = BackupFile.FORMAT,
)

/**
 * Everything a backup holds: the launcher's settings, the market widget's, its keys (locked
 * with a password, or not at all), the names of the apps and icon packs the settings mention,
 * so the ones missing can be named, and the picture chosen as wallpaper.
 */
class Backup(
    val info: BackupInfo,
    val settings: Map<String, StoredValue>,
    val market: Map<String, StoredValue>,
    /**
     * The market keys as they are. Only in the copy Kiri keeps for itself, on the device, to
     * undo a restore: a file to be saved anywhere else carries them [lockedSecrets] or not at all.
     */
    val secrets: Map<String, StoredValue>? = null,
    val lockedSecrets: Locked? = null,
    /** By `AppEntry.key` or icon pack package: its name when the backup was made. */
    val names: Map<String, String> = emptyMap(),
    val wallpaper: ByteArray? = null,
) {
    /** The market keys locked inside, opened with [password]; null when it is the wrong one. */
    fun openSecrets(password: CharArray): Map<String, StoredValue>? {
        val locked = lockedSecrets ?: return null
        val text = SecretLock.open(locked, password) ?: return null
        return runCatching { StoredValues.fromJson(JSONObject(text)) }.getOrNull()
    }

    companion object {
        /** [secrets] locked with [password], to go in a file. */
        fun lock(secrets: Map<String, StoredValue>, password: CharArray): Locked =
            SecretLock.lock(StoredValues.toJson(secrets).toString(), password)

        /** [secrets] locked with a key prepared from a password, to go in a file. */
        fun lock(secrets: Map<String, StoredValue>, prepared: PreparedKey): Locked =
            SecretLock.lock(StoredValues.toJson(secrets).toString(), prepared)

        /**
         * What a backup holds, as one short text that changes whenever any of it changes and
         * only then: its settings, the market's, the [secrets] it carries and the wallpaper.
         * Not when it was made, nor on which device, nor the names it keeps. Two backups with
         * the same are the same backup.
         */
        fun fingerprint(
            settings: Map<String, StoredValue>,
            market: Map<String, StoredValue>,
            secrets: Map<String, StoredValue>?,
            wallpaper: ByteArray?,
        ): String = fingerprintStream(settings, market, secrets, wallpaper?.inputStream())

        /** Uses the same byte order as earlier releases, even for pictures larger than the heap. */
        fun fingerprintStream(
            settings: Map<String, StoredValue>,
            market: Map<String, StoredValue>,
            secrets: Map<String, StoredValue>?,
            wallpaper: InputStream?,
            checkActive: () -> Unit = {},
        ): String {
            val digest = MessageDigest.getInstance("SHA-256")
            fun feed(text: String) {
                val bytes = text.toByteArray(Charsets.UTF_8)
                digest.update(ByteBuffer.allocate(4).putInt(bytes.size).array())
                digest.update(bytes)
            }
            fun feed(values: Map<String, StoredValue>?) {
                if (values == null) {
                    feed("-")
                    return
                }
                feed(values.size.toString())
                for ((key, value) in values.toSortedMap()) {
                    feed(key)
                    feed(value::class.simpleName.orEmpty())
                    feed(if (value is StoredValue.Texts) value.value.sorted().joinToString("\u0000") else value.raw.toString())
                }
            }
            feed(settings)
            feed(market)
            feed(secrets)
            if (wallpaper == null) feed("-") else {
                wallpaper.chunks(BackupFile.MAX_WALLPAPER, checkActive) { bytes, size -> digest.update(bytes, 0, size) }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}

/**
 * A backup as one file: a zip holding `kiri-backup.json` and, when there is one, the picture
 * chosen as wallpaper. Reading checks every size, so a file that is not a backup, or one made
 * to be harmful, is turned down instead of filling the memory.
 */
object BackupFile {
    /** The layout written now. A later Kiri may add to it; this one reads what it knows. */
    const val FORMAT = 1

    const val EXTENSION = "kiri"

    /** What the file is said to be, so no app adds an extension of its own to its name. */
    const val MIME = "application/octet-stream"

    private const val JSON_ENTRY = "kiri-backup.json"
    private const val WALLPAPER_ENTRY = "wallpaper"
    private const val MAGIC = "kiri-backup"
    private const val MAX_JSON = 16L * 1024 * 1024
    const val MAX_WALLPAPER = 64L * 1024 * 1024
    private const val MAX_ENTRIES = 16
    private const val MAX_NAMES = 20_000

    fun write(backup: Backup, out: OutputStream) = writeStream(backup, out, backup.wallpaper?.inputStream())

    /** Neither stream belongs to the ZIP. Always release the native deflater, even on cancellation. */
    fun writeStream(backup: Backup, out: OutputStream, picture: InputStream?, checkActive: () -> Unit = {}) {
        val metadata = json(backup).toString().toByteArray(Charsets.UTF_8)
        if (metadata.size > MAX_JSON) throw IOException("Settings too large")
        val sink = object : FilterOutputStream(out) {
            override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
            override fun close() = flush()
        }
        ZipOutputStream(sink).use { zip ->
            checkActive()
            zip.putNextEntry(ZipEntry(JSON_ENTRY))
            zip.write(metadata)
            zip.closeEntry()
            if (picture != null) {
                zip.putNextEntry(ZipEntry(WALLPAPER_ENTRY))
                picture.chunks(MAX_WALLPAPER, checkActive) { data, size -> zip.write(data, 0, size) }
                zip.closeEntry()
            }
        }
    }

    /** Check the directory, expected sizes and CRCs of a freshly staged file without loading its picture. */
    fun verify(file: File, pictureSize: Long?, checkActive: () -> Unit = {}) {
        ZipFile(file).use { zip ->
            if ((zip.getEntry(JSON_ENTRY)?.size ?: 0) !in 1L..MAX_JSON ||
                zip.getEntry(WALLPAPER_ENTRY)?.size != pictureSize ||
                zip.size() != (if (pictureSize == null) 1 else 2)
            ) throw IOException("Incomplete backup")
        }
        file.inputStream().buffered(BUFFER).use { source ->
            ZipInputStream(source).use { zip ->
                fun next(name: String, limit: Long) {
                    if (zip.nextEntry?.name != name) throw IOException("Missing entry")
                    zip.chunks(limit, checkActive) { _, _ -> }
                    zip.closeEntry()
                }
                next(JSON_ENTRY, MAX_JSON)
                if (pictureSize != null) next(WALLPAPER_ENTRY, MAX_WALLPAPER)
            }
        }
    }

    /** A previous publish may have succeeded just before the process was killed. Only retire
     * its private recovery copy if the destination itself is now a complete Kiri archive. */
    internal fun completeArchive(file: File, checkActive: () -> Unit): Boolean = try {
        ZipFile(file).use { zip ->
            if (zip.size() !in 1..MAX_ENTRIES || zip.getEntry(JSON_ENTRY) == null) return false
        }
        decode(file.inputStream().buffered(BUFFER), checkActive) { zip ->
            zip.chunks(MAX_WALLPAPER, checkActive) { _, _ -> }
            null
        } != null
    } catch (_: IOException) {
        false
    }

    /** Convenience for small in-memory archives. The Android flows use [readForRestore]. */
    fun read(input: InputStream): Backup? = decode(input, {}) { it.readAtMost(MAX_WALLPAPER) }

    /** A preview owns just one file descriptor for the full-size picture. */
    class RestoreInput internal constructor(val backup: Backup, private val picture: FileChannel?) : Closeable {
        val hasPicture: Boolean get() = picture != null

        /** Borrow the stream from the start. Calls are serialized by the restore lock. */
        fun rewindPicture(): InputStream? = picture?.let {
            it.position(0)
            Channels.newInputStream(it)
        }

        override fun close() {
            picture?.close()
        }
    }

    /**
     * Keep a stable copy even when a document provider cannot be opened twice. On Android
     * DELETE_ON_CLOSE unlinks the private file at open. Closing the reader (or process
     * death) frees its storage, without retaining a path or putting the picture on the heap.
     */
    fun readForRestore(input: InputStream, directory: File, checkActive: () -> Unit = {}): RestoreInput? {
        var held: FileChannel? = null
        try {
            val backup = decode(input, checkActive) { zip ->
                val path = directory.toPath().resolve("restore-${UUID.randomUUID()}.part")
                val channel = FileChannel.open(
                    path,
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.READ,
                    StandardOpenOption.WRITE, StandardOpenOption.DELETE_ON_CLOSE,
                )
                held = channel
                val out = Channels.newOutputStream(channel)
                zip.chunks(MAX_WALLPAPER, checkActive) { bytes, size -> out.write(bytes, 0, size) }
                if (channel.size() == 0L) {
                    channel.close()
                    held = null
                }
                null
            } ?: return null
            checkActive()
            return RestoreInput(backup, held).also { held = null }
        } finally {
            held?.close()
        }
    }

    private fun decode(
        input: InputStream,
        checkActive: () -> Unit,
        readPicture: (ZipInputStream) -> ByteArray?,
    ): Backup? = try {
        var json: JSONObject? = null
        var wallpaper: ByteArray? = null
        var hasPicture = false
        var unknownBudget = MAX_JSON
        ZipInputStream(input).use { zip ->
            var count = 0
            while (true) {
                checkActive()
                val entry = zip.nextEntry ?: break
                if (++count > MAX_ENTRIES) return null
                when (entry.name) {
                    JSON_ENTRY -> {
                        if (json != null) return null
                        json = JSONObject(String(zip.readAtMost(MAX_JSON, checkActive), Charsets.UTF_8))
                    }
                    WALLPAPER_ENTRY -> {
                        if (hasPicture) return null
                        hasPicture = true
                        wallpaper = readPicture(zip)
                    }
                    // Keep forward compatibility without inflating an unlimited unknown entry.
                    else -> zip.chunks(unknownBudget, checkActive) { _, size -> unknownBudget -= size }
                }
            }
        }
        json?.let { parse(it, wallpaper) }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private fun json(backup: Backup): JSONObject {
        val info = backup.info
        val json = JSONObject()
            .put("kiri", MAGIC)
            .put("format", info.format)
            .put("createdAt", info.createdAt)
            .put("device", info.device)
            .put("formFactor", info.formFactor.name.lowercase())
            .put("appVersion", info.appVersion)
            .put("settings", StoredValues.toJson(backup.settings))
            .put("market", StoredValues.toJson(backup.market))
            .put("names", JSONObject(backup.names.toSortedMap() as Map<*, *>))
        backup.secrets?.let { json.put("secrets", StoredValues.toJson(it)) }
        backup.lockedSecrets?.let { json.put("lockedSecrets", it.toJson()) }
        return json
    }

    private fun parse(json: JSONObject, wallpaper: ByteArray?): Backup? {
        if (json.optString("kiri") != MAGIC) return null
        val info = BackupInfo(
            createdAt = json.optLong("createdAt"),
            device = json.optString("device").take(120),
            formFactor = FormFactor.entries.firstOrNull { it.name.lowercase() == json.optString("formFactor") } ?: FormFactor.PHONE,
            appVersion = json.optString("appVersion").take(40),
            format = json.optInt("format", FORMAT),
        )
        val names = HashMap<String, String>()
        json.optJSONObject("names")?.let { all ->
            for (key in all.keys()) {
                if (names.size >= MAX_NAMES) break
                all.optString(key).takeIf { it.isNotBlank() }?.let { names[key] = it.take(200) }
            }
        }
        return Backup(
            info = info,
            settings = StoredValues.fromJson(json.optJSONObject("settings")),
            market = StoredValues.fromJson(json.optJSONObject("market")),
            secrets = json.optJSONObject("secrets")?.let(StoredValues::fromJson),
            lockedSecrets = Locked.fromJson(json.optJSONObject("lockedSecrets")),
            names = names,
            wallpaper = wallpaper?.takeIf { it.isNotEmpty() },
        )
    }

    private fun InputStream.readAtMost(limit: Long, checkActive: () -> Unit = {}): ByteArray {
        val out = ByteArrayOutputStream()
        chunks(limit, checkActive) { data, size -> out.write(data, 0, size) }
        return out.toByteArray()
    }
}

private const val BUFFER = 64 * 1024

private inline fun InputStream.chunks(limit: Long, checkActive: () -> Unit, use: (ByteArray, Int) -> Unit) {
    val buffer = ByteArray(BUFFER)
    var left = limit
    while (true) {
        checkActive()
        val size = read(buffer)
        if (size < 0) break
        left -= size
        if (left < 0) throw IOException("Entry too large")
        use(buffer, size)
    }
}

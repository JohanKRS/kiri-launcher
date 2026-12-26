package io.github.johankrs.kiri.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntSize
import androidx.core.content.edit
import io.github.johankrs.kiri.core.FormFactor
import io.github.johankrs.kiri.core.PinnedShortcuts
import io.github.johankrs.kiri.core.backup.Backup
import io.github.johankrs.kiri.core.backup.BackupFile
import io.github.johankrs.kiri.core.backup.BackupInfo
import io.github.johankrs.kiri.core.backup.BackupPart
import io.github.johankrs.kiri.core.backup.BackupSummary
import io.github.johankrs.kiri.core.backup.BackupTransfer
import io.github.johankrs.kiri.core.backup.PreparedKey
import io.github.johankrs.kiri.core.backup.RestorePreview
import io.github.johankrs.kiri.core.backup.StoredValue
import io.github.johankrs.kiri.core.backup.WallpaperUndo
import io.github.johankrs.kiri.core.look.WallpaperSetup
import io.github.johankrs.kiri.widgets.market.MarketStore
import io.github.johankrs.kiri.widgets.system.SystemWidgets
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The last backup saved to a file: its name, where it went (the provider's authority) and when. */
@Immutable
data class LastBackup(val name: String, val authority: String?, val at: Long)

/** A backup found in the device's Download/Kiri folder, where a TV without a file picker keeps them. */
@Immutable
data class FoundBackup(val uri: Uri, val name: String, val size: Long, val at: Long)

/**
 * A backup opened to be restored: what it holds, which of its parts can be restored, and what
 * it needs that this device does not have.
 */
@Stable
class OpenedBackup internal constructor(
    internal val input: BackupFile.RestoreInput,
    val summary: BackupSummary,
    /** The parts it can restore, in the order they are shown. */
    val parts: List<BackupPart>,
    /** Apps on its home screens that are not installed here, by name. */
    private val missing: Map<String, String>,
    val widgetsToPlace: Int,
    val canRestorePicture: Boolean,
    /** The local original exists but cannot safely be included in the undo file. */
    val pictureBlocked: Boolean,
    val compare: (Set<BackupPart>) -> RestorePreview?,
    /** Icon packs its icons come from that are not installed here, by name. */
    val missingPacks: List<String>,
    /** Its size in bytes, when the place it came from tells. */
    val size: Long?,
) {
    val backup: Backup get() = input.backup

    fun missingApps(preview: RestorePreview, shortcuts: Boolean): List<String> = missing.filterKeys {
        it in preview.apps && PinnedShortcuts.isShortcut(it) == shortcuts
    }.values.toList()
}

/** What a restore did, for the screen to say once. */
@Immutable
data class RestoreReport(
    /** Whether it was the restore being undone. */
    val undone: Boolean,
    /** Widgets of other apps that Android no longer has: each asks for a tap to be placed again. */
    val widgetsToPlace: Int,
    /** False when the picture of the wallpaper could not be given back to the device. */
    val wallpaperOk: Boolean = true,
    /** The private original was replaced, even when Android rejected its rendering. */
    internal val sourceReplaced: Boolean = false,
    /** Android's previous wallpaper was not available to put back after undo. */
    val wallpaperNeedsChoice: Boolean = false,
    val wallpaperKept: Boolean = false,
    /** Another store failed after changes began. Keep the undo copy available for a retry. */
    val incomplete: Boolean = false,
)

/**
 * Saves the launcher, whole, to a file and brings it back from one.
 *
 * The file is written and read wherever the person points Android's file picker, which offers
 * Google Drive and the device's own storage without Kiri asking for anything. Before a restore
 * a copy of how things are is kept in Kiri's own folder, so the restore can be undone.
 *
 * There is one for the whole app.
 */
@Stable
class Backups internal constructor(
    private val appContext: Context,
    private val settings: SettingsStore,
    private val studio: WallpaperStudio,
) {
    private val market = MarketStore(appContext)
    private val appIcons = AppIcons(appContext)
    private val notes = appContext.getSharedPreferences("backup", Context.MODE_PRIVATE)
    // The local Undo file may include unencrypted preferences. Never include it in Android Auto Backup.
    private val undoFile = File(appContext.noBackupFilesDir, "before-restore.kiri").also { file ->
        if (!file.exists()) File(appContext.filesDir, "backup/before-restore.kiri").renameTo(file)
    }
    private val lock = Mutex()
    // An automatic snapshot releases lock before contacting the document provider. The same
    // destination may also be chosen for a manual export. Only one writer can own its rollback.
    private val replacement = Mutex()

    /** The last backup saved, or null before the first. */
    var last by mutableStateOf(readLast())
        private set

    /** When the copy kept to undo the last restore was made; null when there is nothing to undo. */
    var undoAt by mutableStateOf(notes.getLong(KEY_UNDO_AT, 0L).takeIf { it > 0L && undoFile.exists() })
        private set

    /** The backup opened to be restored, between choosing the file and restoring it. */
    var opened by mutableStateOf<OpenedBackup?>(null)
        private set

    /** What the last restore did, until the screen has said it. */
    var report by mutableStateOf<RestoreReport?>(null)

    /** The name a new backup is offered under: `Kiri 26-11-2026 11h20.kiri`. */
    fun suggestedName(now: Long = System.currentTimeMillis()): String =
        "Kiri " + SimpleDateFormat("dd-MM-yyyy HH'h'mm", Locale.ROOT).format(Date(now)) + "." + BackupFile.EXTENSION

    /**
     * What the launcher holds now, counted. [secrets] tells whether there are market keys to
     * carry. Null when the settings could not be read.
     */
    suspend fun current(formFactor: FormFactor): Current? = withContext(Dispatchers.IO) {
        val saved = settings.dumpAll() ?: return@withContext null
        val (plain, secrets) = market.dumpAll() ?: return@withContext null
        Current(
            summary = BackupSummary.of(saved, plain, formFactor),
            hasMarket = plain.isNotEmpty(),
            hasKeys = secrets.isNotEmpty(),
            hasWallpaper = originalState() == Original.READABLE,
        )
    }

    private enum class Original { ABSENT, READABLE, UNAVAILABLE }

    private suspend fun originalState(): Original = try {
        studio.openOriginal(BackupFile.MAX_WALLPAPER, forUndo = true)?.use { Original.READABLE } ?: Original.ABSENT
    } catch (failure: Exception) {
        if (failure is CancellationException) throw failure
        Original.UNAVAILABLE
    }

    @Immutable
    data class Current(val summary: BackupSummary, val hasMarket: Boolean, val hasKeys: Boolean, val hasWallpaper: Boolean)

    /**
     * Writes a backup of everything to [uri]. The market keys go only with a [password], locked
     * with it. [appNames] are the names of the apps by `AppEntry.key`, kept so a restore can say
     * which are missing. False when it could not be written.
     */
    suspend fun save(uri: Uri, appNames: Map<String, String>, formFactor: FormFactor, password: CharArray?): Boolean =
        saveFile(uri, appNames, formFactor, password)

    suspend fun saveToDownloads(appNames: Map<String, String>, formFactor: FormFactor, password: CharArray?): Boolean =
        saveFile(null, appNames, formFactor, password)

    private suspend fun saveFile(
        uri: Uri?,
        appNames: Map<String, String>,
        formFactor: FormFactor,
        password: CharArray?,
    ): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            val file = File(appContext.noBackupFilesDir, "manual.kiri.part")
            try {
                val backup = make(appNames, formFactor, password, forUndo = false) ?: return@withLock false
                val context = currentCoroutineContext()
                studio.openOriginal(BackupFile.MAX_WALLPAPER).use { picture ->
                    BackupTransfer.stage(file, backup, picture) { context.ensureActive() }
                }
                val name = suggestedName()
                val destination = if (uri == null) {
                    writeToDownloads(name, file) { context.ensureActive() }
                } else {
                    writeOver(uri, file) { context.ensureActive() }
                }
                remember(LastBackup(displayName(destination) ?: name, uri?.authority ?: DOWNLOADS_AUTHORITY, System.currentTimeMillis()))
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            } finally {
                file.delete()
            }
        }
    }

    /** Keep the row pending until the whole file is readable. Never rotate out an older backup on failure. */
    internal fun writeToDownloads(name: String, file: File, checkActive: () -> Unit): Uri {
        val resolver = appContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, BackupFile.MIME)
            put(MediaStore.MediaColumns.RELATIVE_PATH, DOWNLOADS_FOLDER)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw IOException(name)
        try {
            writeNew(uri, file, checkActive)
            val visible = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            if (resolver.update(uri, visible, null, null) != 1) throw IOException("Could not publish backup")
            return uri
        } catch (failure: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw failure
        }
    }

    internal fun writeNew(uri: Uri, file: File, checkActive: () -> Unit) {
        val resolver = appContext.contentResolver
        (resolver.openOutputStream(uri, "w") ?: throw IOException("Cannot write document")).use {
            BackupTransfer.copy(file, it, checkActive)
        }
        (resolver.openInputStream(uri) ?: throw IOException("Cannot check document")).use {
            BackupTransfer.verify(file, it, checkActive)
        }
    }

    internal suspend fun writeOver(uri: Uri, file: File, checkActive: () -> Unit): Uri = replacement.withLock {
        val resolver = appContext.contentResolver
        val id = UUID.nameUUIDFromBytes(uri.toString().toByteArray())
        val previous = File(appContext.noBackupFilesDir, "previous-$id.kiri")
        BackupTransfer.replace(
            file, previous,
            read = { resolver.openInputStream(uri) ?: throw IOException("Cannot read document") },
            overwrite = { resolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot replace document") },
            checkActive = checkActive,
        )
        uri
    }

    /** Produce no ZIP on an unchanged run. The caller owns [file] and cleans it up in finally. */
    internal suspend fun snapshot(
        appNames: Map<String, String>,
        formFactor: FormFactor,
        prepared: PreparedKey?,
        file: File,
        unchanged: (String) -> Boolean,
    ): Snapshot? = lock.withLock {
        val values = market.dumpAll() ?: return@withLock null
        val backup = make(appNames, formFactor, null, forUndo = false, prepared, values) ?: return@withLock null
        val carried = values.second.takeIf { backup.lockedSecrets != null }
        val context = currentCoroutineContext()
        studio.openOriginal(BackupFile.MAX_WALLPAPER).use { picture ->
            val fingerprint = Backup.fingerprintStream(backup.settings, backup.market, carried, picture) { context.ensureActive() }
            val skip = unchanged(fingerprint)
            if (!skip) BackupTransfer.stage(file, backup, picture) { context.ensureActive() }
            Snapshot(fingerprint, skip, prepared == null && values.second.isNotEmpty())
        }
    }

    internal class Snapshot(val fingerprint: String, val skipped: Boolean, val keysLeftOut: Boolean)

    /** Notes a backup saved somewhere else, such as by the automatic backup, as the last one. */
    fun noteSaved(backup: LastBackup) {
        remember(backup)
    }

    /** The backups in the device's Download/Kiri folder, newest first. */
    suspend fun findInDownloads(): List<FoundBackup> = withContext(Dispatchers.IO) {
        runCatching {
            val found = ArrayList<FoundBackup>()
            val columns = arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_MODIFIED,
            )
            appContext.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                columns,
                "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
                arrayOf(DOWNLOADS_FOLDER, "%.${BackupFile.EXTENSION}"),
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    found += FoundBackup(
                        uri = Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString()),
                        name = cursor.getString(1).orEmpty(),
                        size = cursor.getLong(2),
                        at = cursor.getLong(3) * 1000L,
                    )
                }
            }
            found
        }.getOrDefault(emptyList())
    }

    /**
     * Reads the backup at [uri] and makes it the [opened] one. [isInstalled] tells which apps
     * this device has, by `AppEntry.key`. False when it is not a backup Kiri can read.
     */
    suspend fun open(uri: Uri, formFactor: FormFactor, isInstalled: (String) -> Boolean): Boolean = withContext(Dispatchers.IO) {
        val size = runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
            }
        }.getOrNull()
        if (size != null && size > BackupTransfer.MAX_FILE) return@withContext false
        lock.withLock {
            val input = read { appContext.contentResolver.openInputStream(uri) } ?: return@withLock false
            var published = false
            try {
                val next = preview(input, formFactor, isInstalled, size)
                currentCoroutineContext().ensureActive()
                withContext(NonCancellable) {
                    replacePreview(next)
                    published = true
                }
                true
            } finally {
                if (!published) input.close()
            }
        }
    }

    private suspend fun read(source: () -> InputStream?): BackupFile.RestoreInput? = try {
        val context = currentCoroutineContext()
        source()?.buffered(64 * 1024)?.use { stream ->
            BackupFile.readForRestore(stream, appContext.noBackupFilesDir) { context.ensureActive() }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    suspend fun discardPreview(preview: OpenedBackup) = withContext(Dispatchers.IO) {
        lock.withLock {
            if (opened === preview) withContext(NonCancellable) { replacePreview(null) }
        }
    }

    /** Called under the same lock as apply, so leaving the screen cannot close a picture in use. */
    private suspend fun replacePreview(next: OpenedBackup?) {
        val previous = withContext(Dispatchers.Main) { opened.also { opened = next } }
        try {
            previous?.input?.close()
        } catch (_: IOException) {
            // The descriptor is no longer in use. The preview file was unlinked at creation.
        }
    }

    private suspend fun preview(
        input: BackupFile.RestoreInput,
        formFactor: FormFactor,
        isInstalled: (String) -> Boolean,
        size: Long?,
    ): OpenedBackup {
        val backup = input.backup
        val packs = IconPacks(appContext).installed().mapTo(HashSet()) { it.packageName }
        val original = if (input.hasPicture) originalState() else Original.ABSENT
        val parts = buildList {
            add(BackupPart.HOME)
            add(BackupPart.ICONS)
            add(BackupPart.HIDDEN)
            add(BackupPart.LOOK)
            if (input.hasPicture && original != Original.UNAVAILABLE) add(BackupPart.WALLPAPER)
            if (backup.market.isNotEmpty()) add(BackupPart.MARKET)
        }
        val current = settings.dumpAll()?.plus(APP_ICON to StoredValue.Text(appIcons.current().name))
        val plain = market.dumpAll()?.first
        return OpenedBackup(
            input = input,
            summary = BackupSummary.of(backup.settings, backup.market, formFactor),
            parts = parts,
            missing = BackupSummary.allApps(backup.settings).filterNot(isInstalled)
                .associateWith { key -> backup.names[key] ?: key.substringBefore('/') },
            widgetsToPlace = unboundWidgets(backup),
            canRestorePicture = original == Original.READABLE && current != null && canReplay(current, backup),
            pictureBlocked = original == Original.UNAVAILABLE,
            compare = { selected ->
                if (current == null || plain == null) null
                else RestorePreview.compare(current, plain, backup, selected, formFactor)
            },
            missingPacks = BackupSummary.iconPacks(backup.settings)
                .filterNot { it in packs }
                .map { pack -> backup.names[pack] ?: pack },
            size = size,
        )
    }

    /**
     * Restores the [parts] of [opened]: first keeping how things are now, so it can be undone,
     * then putting the backup's in place. [secrets] are the market keys, opened with the
     * person's password; without them the keys of now stay. [screen] and [density] are for
     * making the wallpaper again. Null when nothing was restored.
     */
    suspend fun restore(
        opened: OpenedBackup,
        parts: Set<BackupPart>,
        secrets: Map<String, StoredValue>?,
        screen: IntSize,
        density: Float,
    ): RestoreReport? = withContext(Dispatchers.IO) {
        lock.withLock {
            if (this@Backups.opened !== opened) return@withLock null
            if (parts.isEmpty() && secrets == null) return@withLock null
            if (BackupPart.WALLPAPER in parts && opened.pictureBlocked) return@withLock null
            // How things are now, to go back to. Without it, nothing is changed.
            val undo = make(emptyMap(), opened.backup.info.formFactor, password = null, forUndo = true) ?: return@withLock null
            val replacePicture = BackupPart.WALLPAPER in parts && opened.input.hasPicture
            val partial = File(undoFile.path + ".part")
            val context = currentCoroutineContext()
            val replay = replacePicture && canReplay(undo.settings, opened.backup)
            // The photo can disappear between preview and confirmation. Never silently weaken undo.
            if (replacePicture && opened.canRestorePicture && !replay) return@withLock null
            val kept = try {
                val original = if (replacePicture) studio.openOriginal(BackupFile.MAX_WALLPAPER, forUndo = true) else null
                if (replacePicture && opened.canRestorePicture && original == null) return@withLock null
                original.use { picture ->
                    BackupTransfer.stage(partial, undo, picture) { context.ensureActive() }
                }
                context.ensureActive()
                partial.renameTo(undoFile)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            } finally {
                partial.delete()
            }
            if (!kept) return@withLock null
            // From the first change onwards a rotation must not stop us between the two stores.
            withContext(NonCancellable) {
                val now = undo.info.createdAt
                notes.edit {
                    putLong(KEY_UNDO_AT, now)
                    putBoolean(KEY_UNDO_WALLPAPER, replacePicture)
                    putBoolean(KEY_UNDO_REPLAY, replay)
                    remove(KEY_UNDO_APPLIED_IDS)
                    putString(KEY_UNDO_WIDGETS, BackupSummary.appWidgets(undo.settings).joinToString(",") { it.appWidgetId.toString() })
                }
                withContext(Dispatchers.Main) { undoAt = now }
                val report = applySafely {
                    apply(opened.input, parts, secrets, screen, density, importAt = now)
                }
                if (report.sourceReplaced) {
                    notes.edit {
                        putString(KEY_UNDO_APPLIED_IDS, studio.sourceAndScreenIds())
                        // If Android declined the import, undo only the local file.
                        putBoolean(KEY_UNDO_REPLAY, replay && report.wallpaperOk)
                    }
                }
                replacePreview(null)
                withContext(Dispatchers.Main) { this@Backups.report = report }
                report
            }
        }
    }

    /** Goes back to how things were before the last restore. Null when there is nothing to undo. */
    suspend fun undo(screen: IntSize, density: Float): RestoreReport? = withContext(Dispatchers.IO) {
        lock.withLock {
            val input = read { undoFile.inputStream() } ?: return@withLock null
            input.use { undo(it, screen, density) }
        }
    }

    private suspend fun undo(input: BackupFile.RestoreInput, screen: IntSize, density: Float): RestoreReport {
        val backup = input.backup
        val requested = notes.getBoolean(KEY_UNDO_WALLPAPER, input.hasPicture)
        // Metadata from a previous transaction can never authorize applying this file's image.
        val savedIds = notes.getString(KEY_UNDO_APPLIED_IDS, null)
            ?.takeIf { notes.getLong(KEY_UNDO_AT, 0L) == backup.info.createdAt }
        val photo = WallpaperUndo.decide(
            requested = requested,
            savedIds = savedIds,
            currentIds = if (requested) studio.sourceAndScreenIds() else null,
            hasOriginal = input.hasPicture,
            canReapply = notes.getBoolean(KEY_UNDO_REPLAY, false),
        )
        val restoreSource = savedIds != null && photo in setOf(WallpaperUndo.REAPPLY, WallpaperUndo.MANUAL)
        val parts = BackupPart.entries.filterTo(HashSet()) { it != BackupPart.WALLPAPER || restoreSource }
        currentCoroutineContext().ensureActive()
        return withContext(NonCancellable) {
            val report = applySafely {
                val restored = apply(
                    input, parts, backup.secrets.orEmpty(), screen, density,
                    sameDeviceUndo = true, applyImage = photo == WallpaperUndo.REAPPLY,
                )
                if (restoreSource && !input.hasPicture) {
                    studio.undoFirstImport(backup.info.createdAt, savedIds)
                }
                restored.copy(
                    undone = true,
                    wallpaperNeedsChoice = photo == WallpaperUndo.MANUAL,
                    wallpaperKept = photo == WallpaperUndo.CHANGED_SINCE,
                )
            }
            if (!report.incomplete) {
                undoFile.delete()
                notes.edit {
                    remove(KEY_UNDO_AT)
                    remove(KEY_UNDO_WIDGETS)
                    remove(KEY_UNDO_WALLPAPER)
                    remove(KEY_UNDO_REPLAY)
                    remove(KEY_UNDO_APPLIED_IDS)
                }
            }
            withContext(Dispatchers.Main) {
                if (!report.incomplete) undoAt = null
                this@Backups.report = report
            }
            report
        }
    }

    private suspend fun applySafely(block: suspend () -> RestoreReport): RestoreReport = try {
        block()
    } catch (failure: Exception) {
        if (failure is CancellationException) throw failure
        RestoreReport(undone = false, widgetsToPlace = 0, incomplete = true)
    }

    /**
     * Widgets kept for the restore that can be undone: Android must not forget them while the
     * home screens that show them can still come back.
     */
    fun widgetsKeptForUndo(): Set<Int> =
        if (undoAt == null) {
            emptySet()
        } else {
            notes.getString(KEY_UNDO_WIDGETS, null).orEmpty().split(',').mapNotNullTo(HashSet()) { it.toIntOrNull() }
        }

    private fun unboundWidgets(backup: Backup): Int {
        val system = SystemWidgets.of(appContext)
        return BackupSummary.appWidgets(backup.settings).count { widget ->
            system.info(widget.appWidgetId)?.provider?.flattenToString() != widget.provider
        }
    }

    private fun canReplay(current: Map<String, StoredValue>, incoming: Backup): Boolean {
        val setup = WallpaperSetup.fromStored((current[WallpaperSetup.KEY] as? StoredValue.Text)?.value)
        val target = WallpaperSetup.fromStored((incoming.settings[WallpaperSetup.KEY] as? StoredValue.Text)?.value).target
        return setup.target == target && studio.canReapply(setup)
    }

    private suspend fun apply(
        input: BackupFile.RestoreInput,
        parts: Set<BackupPart>,
        secrets: Map<String, StoredValue>?,
        screen: IntSize,
        density: Float,
        sameDeviceUndo: Boolean = false,
        applyImage: Boolean = true,
        importAt: Long? = null,
    ): RestoreReport {
        val backup = input.backup
        val picture = if (BackupPart.WALLPAPER in parts) input.rewindPicture() else null
        // Kiri's own icon is kept by Android, not with the settings: it is put back apart.
        val icon = (backup.settings[APP_ICON] as? StoredValue.Text)?.value
        settings.restore(backup.settings - APP_ICON, parts - BackupPart.MARKET, sameDeviceUndo)
        if (BackupPart.LOOK in parts) AppIconColor.entries.firstOrNull { it.name == icon }?.let(appIcons::choose)
        if (BackupPart.MARKET in parts || secrets != null) {
            market.restore(if (BackupPart.MARKET in parts) backup.market else null, secrets)
        }
        var wallpaperOk = true
        var sourceReplaced = false
        if (picture != null) {
            val setup = WallpaperSetup.fromStored((backup.settings[WallpaperSetup.KEY] as? StoredValue.Text)?.value)
            sourceReplaced = studio.restoreOriginal(picture, importAt)
            wallpaperOk = sourceReplaced && (!applyImage || studio.apply(setup, screen, density))
            if (wallpaperOk && applyImage) WallpaperSource.of(appContext).changed()
        }
        val widgetsToPlace = if (BackupPart.HOME in parts) unboundWidgets(backup) else 0
        return RestoreReport(
            undone = false,
            widgetsToPlace = widgetsToPlace,
            wallpaperOk = wallpaperOk,
            sourceReplaced = sourceReplaced,
            // A failed file write still needs the original in the undo file for a retry.
            incomplete = sameDeviceUndo && !wallpaperOk && !sourceReplaced,
        )
    }

    /** A backup of everything as it is now; null when the settings could not be read. */
    private suspend fun make(
        appNames: Map<String, String>,
        formFactor: FormFactor,
        password: CharArray?,
        forUndo: Boolean,
        prepared: PreparedKey? = null,
        marketValues: Pair<Map<String, StoredValue>, Map<String, StoredValue>>? = null,
    ): Backup? {
        val saved = settings.dumpAll() ?: return null
        // A failed read is not an empty watchlist. An incomplete undo file could erase the
        // current market settings, even when only the home screen was restored.
        val (plain, secrets) = marketValues ?: market.dumpAll() ?: return null
        val names = HashMap<String, String>()
        if (!forUndo) {
            // Only the apps and packs the settings speak of: the file says nothing else about the device.
            val wanted = (BackupSummary.allApps(saved) + saved.keys.mapNotNull { it.substringAfter('.', "").takeIf { key -> '/' in key } }).toSet()
            appNames.filterKeys { it in wanted }.let(names::putAll)
            val packs = BackupSummary.iconPacks(saved)
            if (packs.isNotEmpty()) IconPacks(appContext).installed().filter { it.packageName in packs }.forEach { names[it.packageName] = it.label }
        }
        return Backup(
            info = BackupInfo(
                createdAt = System.currentTimeMillis(),
                device = deviceName(),
                formFactor = formFactor,
                appVersion = appVersion(),
            ),
            settings = saved + (APP_ICON to StoredValue.Text(appIcons.current().name)),
            market = plain,
            secrets = if (forUndo) secrets else null,
            lockedSecrets = when {
                forUndo || secrets.isEmpty() -> null
                password != null -> Backup.lock(secrets, password)
                prepared != null -> Backup.lock(secrets, prepared)
                else -> null
            },
            names = names,
        )
    }

    private fun remember(backup: LastBackup) {
        // Also from the automatic backup, which may run away from the main thread.
        notes.edit {
            putString(KEY_LAST_NAME, backup.name)
            putString(KEY_LAST_AUTHORITY, backup.authority)
            putLong(KEY_LAST_AT, backup.at)
        }
        last = backup
    }

    private fun readLast(): LastBackup? {
        val name = notes.getString(KEY_LAST_NAME, null) ?: return null
        return LastBackup(name, notes.getString(KEY_LAST_AUTHORITY, null), notes.getLong(KEY_LAST_AT, 0L))
    }

    private fun displayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private fun deviceName(): String =
        runCatching { Settings.Global.getString(appContext.contentResolver, Settings.Global.DEVICE_NAME) }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: Build.MODEL.orEmpty()

    private fun appVersion(): String = runCatching {
        appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName
    }.getOrNull().orEmpty()

    companion object {
        /** Where a TV with no file picker keeps its backups, and how that place is named. */
        val DOWNLOADS_FOLDER = Environment.DIRECTORY_DOWNLOADS + "/Kiri/"
        const val DOWNLOADS_AUTHORITY = "kiri.downloads"

        /** The authority of Google Drive's files in Android's file picker. */
        const val DRIVE_AUTHORITY = "com.google.android.apps.docs.storage"

        /** The device's own storage and its Downloads, in the file picker. */
        val DEVICE_AUTHORITIES = setOf(
            "com.android.externalstorage.documents",
            "com.android.providers.downloads.documents",
            "com.android.providers.media.documents",
            "media",
        )

        /** Where a backup keeps the color of Kiri's own icon, among the settings of the look. */
        private const val APP_ICON = "kiri.appIcon"

        private const val KEY_LAST_NAME = "last.name"
        private const val KEY_LAST_AUTHORITY = "last.authority"
        private const val KEY_LAST_AT = "last.at"
        private const val KEY_UNDO_AT = "undo.at"
        private const val KEY_UNDO_WIDGETS = "undo.widgets"
        private const val KEY_UNDO_WALLPAPER = "undo.wallpaper"
        private const val KEY_UNDO_REPLAY = "undo.replay"
        private const val KEY_UNDO_APPLIED_IDS = "undo.appliedIds"

        @Volatile
        private var instance: Backups? = null

        fun of(context: Context): Backups = instance ?: synchronized(this) {
            instance ?: Backups(context.applicationContext, SettingsStore.of(context), WallpaperStudio.of(context)).also { instance = it }
        }
    }
}

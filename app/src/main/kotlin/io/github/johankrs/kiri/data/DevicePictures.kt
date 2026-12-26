package io.github.johankrs.kiri.data

import android.Manifest
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.util.Size
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.johankrs.kiri.core.look.PicturePlace
import io.github.johankrs.kiri.core.look.PicturePlaces
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One picture kept on the device: where it is, what it is called, when it last changed and in which place. */
@Immutable
data class DevicePicture(val uri: Uri, val name: String, val modified: Long, val place: PicturePlace)

enum class PictureAccess { NONE, SELECTED, ALL }

/** Where pictures to choose from come from: the device's own, USB drives included. */
interface TvPictureSource {
    fun access(): PictureAccess

    /** Android 14 can offer just the photos selected by the user. */
    val permissions: Array<String>

    /** The Google Play build uses the picker or local transfer instead on Android 13+. */
    val canAsk: Boolean get() = true

    /** The pictures, newest first, at most [limit] of them. */
    suspend fun list(limit: Int = 2000): List<DevicePicture>

    /** A small picture of [uri], about [width] by [height] pixels; null when it cannot be read. */
    suspend fun thumbnail(uri: Uri, width: Int, height: Int): ImageBitmap?
}

/** The pictures Android knows about on every drive of the device. */
class MediaPictures(private val context: Context) : TvPictureSource {
    override val permissions: Array<String>
        get() = when {
            Build.VERSION.SDK_INT >= 34 -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            )
            Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    override val canAsk: Boolean get() = context.declares(permissions.first())

    override fun access(): PictureAccess {
        fun granted(name: String) = context.checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED
        return when {
            granted(permissions.first()) || hasAllFilesAccess() -> PictureAccess.ALL
            Build.VERSION.SDK_INT >= 34 && granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> PictureAccess.SELECTED
            else -> PictureAccess.NONE
        }
    }

    override suspend fun list(limit: Int): List<DevicePicture> = withContext(Dispatchers.IO) {
        if (access() == PictureAccess.NONE) return@withContext emptyList()
        val drives = driveNames()
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val found = ArrayList<DevicePicture>()
        runCatching {
            context.contentResolver.query(
                collection,
                arrayOf(
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.DISPLAY_NAME,
                    MediaStore.Images.Media.DATE_MODIFIED,
                    MediaStore.Images.Media.RELATIVE_PATH,
                    MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
                    MediaStore.Images.Media.VOLUME_NAME,
                ),
                null,
                null,
                "${MediaStore.Images.Media.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                val id = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val name = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val modified = cursor.getColumnIndex(MediaStore.Images.Media.DATE_MODIFIED)
                val path = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
                val bucket = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                val volume = cursor.getColumnIndex(MediaStore.Images.Media.VOLUME_NAME)
                while (cursor.moveToNext() && found.size < limit) {
                    val onVolume = if (volume >= 0) cursor.getString(volume) else null
                    found += DevicePicture(
                        uri = ContentUris.withAppendedId(collection, cursor.getLong(id)),
                        name = if (name >= 0) cursor.getString(name).orEmpty() else "",
                        modified = if (modified >= 0) cursor.getLong(modified) * 1000L else 0L,
                        place = PicturePlaces.of(
                            relativePath = if (path >= 0) cursor.getString(path) else null,
                            bucket = if (bucket >= 0) cursor.getString(bucket) else null,
                            volume = onVolume,
                            driveName = onVolume?.let { drives[it] },
                        ),
                    )
                }
            }
        }
        found
    }

    override suspend fun thumbnail(uri: Uri, width: Int, height: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.loadThumbnail(uri, Size(width, height), null).asImageBitmap() }.getOrNull()
    }

    /** What each drive plugged in is called ("SanDisk"), by the name Android's pictures give its volume. */
    private fun driveNames(): Map<String, String> = runCatching {
        val storage = context.getSystemService(StorageManager::class.java)
        storage.storageVolumes.mapNotNull { volume ->
            val key = volume.mediaStoreVolumeName ?: return@mapNotNull null
            key to volume.getDescription(context)
        }.toMap()
    }.getOrDefault(emptyMap())
}

/**
 * What opens the apps on the device that can hand Kiri pictures, several at once where they
 * can, leaving out what a TV has only in name: the stand-ins of Android TV that open nothing,
 * and the system's photo picker, which a TV cannot show. Null when there is no such app, as on
 * most TVs, which is why Kiri lists the pictures itself. With one app, it opens straight away;
 * with more, Android asks which, without the ones left out. With the [type] of videos and not
 * [several], the same for one video.
 */
fun Context.pictureAppIntent(type: String = "image/*", several: Boolean = true): Intent? = runCatching {
    val ask = Intent(Intent.ACTION_GET_CONTENT)
        .setType(type)
        .addCategory(Intent.CATEGORY_OPENABLE)
        .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, several)
    @Suppress("DEPRECATION")
    val found = packageManager.queryIntentActivities(ask, 0).map { it.activityInfo }
    val (stubs, apps) = found.partition { info -> info.packageName == packageName || NOT_PICTURE_APPS.any { info.packageName.startsWith(it) } }
    val packages = apps.map { it.packageName }.distinct()
    when (packages.size) {
        0 -> null
        1 -> ask.setPackage(packages[0])
        else -> Intent.createChooser(ask, null).putExtra(
            Intent.EXTRA_EXCLUDE_COMPONENTS,
            stubs.map { ComponentName(it.packageName, it.name) }.toTypedArray(),
        )
    }
}.getOrNull()

/** The pictures an app handed back through [pictureAppIntent]: one, or several. */
fun Intent?.pictures(): List<Uri> {
    val intent = this ?: return emptyList()
    val clip = intent.clipData
    if (clip != null && clip.itemCount > 0) return (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
    return listOfNotNull(intent.data)
}

private val NOT_PICTURE_APPS = listOf(
    "com.android.tv.frameworkpackagestubs",
    "com.android.providers.media",
    "com.google.android.providers.media",
)

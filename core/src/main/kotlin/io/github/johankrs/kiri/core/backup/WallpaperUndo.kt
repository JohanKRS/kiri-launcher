package io.github.johankrs.kiri.core.backup

/** A restore may be undone hours later, even after someone picks a new photo in Android. */
enum class WallpaperUndo {
    UNTOUCHED, CHANGED_SINCE, MANUAL, REAPPLY;

    companion object {
        fun decide(
            requested: Boolean,
            savedIds: String?,
            currentIds: String?,
            hasOriginal: Boolean,
            canReapply: Boolean,
        ): WallpaperUndo = when {
            !requested -> UNTOUCHED
            // Old, incomplete or unconfirmed records never grant permission to overwrite a photo.
            savedIds.isNullOrEmpty() -> MANUAL
            currentIds != savedIds -> CHANGED_SINCE
            hasOriginal && canReapply -> REAPPLY
            else -> MANUAL
        }
    }
}

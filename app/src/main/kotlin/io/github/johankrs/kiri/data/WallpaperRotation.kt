package io.github.johankrs.kiri.data

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.core.content.edit
import io.github.johankrs.kiri.core.look.RotationDeck
import io.github.johankrs.kiri.core.look.RotationLook
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

/**
 * Which of the person's pictures ([PictureAlbum]) is the wallpaper now, and when the next one
 * comes. What is on screen, the order still to come and the time of the last change are kept,
 * so a rotation goes on where it was after the device restarts.
 *
 * Nothing here wakes the device: whoever shows the pictures runs [turn] only while they are
 * seen, so a picture whose time came while the screen was off or an app was open makes way as
 * soon as the wallpaper is seen again.
 *
 * There is one for the whole app.
 */
@Stable
class WallpaperRotation private constructor(appContext: Context) {
    private val prefs = appContext.getSharedPreferences("rotation", Context.MODE_PRIVATE)
    private val album = PictureAlbum.of(appContext)
    private val chosen = MutableStateFlow(prefs.getString(KEY_CURRENT, null))

    /** The picture to show now: the last one turned to, while it is still there, else the first. */
    val current: Flow<String?> = combine(chosen, album.pictures) { id, pictures -> RotationDeck.shown(pictures, id) }
        .distinctUntilChanged()

    /** The picture on screen now, as [current] has it. */
    fun now(): String? = RotationDeck.shown(album.pictures.value, chosen.value)

    /** Shows [id] at once, and starts counting its time from now. */
    @Synchronized
    fun show(id: String) {
        val deck = deck().filter { it != id }
        save(id, deck, System.currentTimeMillis())
    }

    /** Turns to the next picture when its time has come for [look]. True when it did. */
    @Synchronized
    fun turnIfDue(look: RotationLook): Boolean {
        val pictures = album.pictures.value
        if (pictures.size < 2) return false
        val now = System.currentTimeMillis()
        if (RotationDeck.waitFor(look, changedAt(), now) > 0) return false
        val turn = RotationDeck.next(pictures, now(), deck(), look.order)
        save(turn.next, turn.deck, now)
        return true
    }

    /**
     * Runs the rotation for as long as the caller is: while the wallpaper is seen. Each time a
     * picture's time is up, the next one comes. Coming back after its time was up, the change
     * waits [settleMillis] first, so it is seen rather than lost in the screen coming back.
     */
    suspend fun turn(look: () -> RotationLook, settleMillis: Long = SETTLE_MILLIS) {
        // A rotation that never ran starts counting now, rather than changing at once.
        if (changedAt() == 0L) synchronized(this) { if (changedAt() == 0L) save(chosen.value, deck(), System.currentTimeMillis()) }
        var justBack = true
        while (true) {
            if (album.pictures.value.size < 2) {
                album.pictures.first { it.size >= 2 }
                justBack = false
                continue
            }
            val wait = RotationDeck.waitFor(look(), changedAt(), System.currentTimeMillis())
            if (wait > 0) {
                // Looked at again now and then, so a shorter time chosen meanwhile is followed.
                delay(min(wait, RECHECK_MILLIS))
                justBack = false
                continue
            }
            if (justBack) delay(settleMillis)
            justBack = false
            turnIfDue(look())
        }
    }

    /** The picture last put on the lock screen as well, so the same one is not put there twice. */
    var lockShown: String?
        get() = prefs.getString(KEY_LOCK, null)
        set(value) {
            prefs.edit { putString(KEY_LOCK, value) }
        }

    private fun changedAt(): Long = prefs.getLong(KEY_CHANGED, 0L)

    private fun deck(): List<String> = prefs.getString(KEY_DECK, null)?.split(',')?.filter { it.isNotEmpty() }.orEmpty()

    private fun save(current: String?, deck: List<String>, changedAt: Long) {
        prefs.edit {
            putString(KEY_CURRENT, current)
            putString(KEY_DECK, deck.joinToString(","))
            putLong(KEY_CHANGED, changedAt)
        }
        chosen.value = current
    }

    companion object {
        private const val KEY_CURRENT = "current"
        private const val KEY_DECK = "deck"
        private const val KEY_CHANGED = "changedAt"
        private const val KEY_LOCK = "lockShown"
        private const val SETTLE_MILLIS = 700L
        private const val RECHECK_MILLIS = 60_000L

        @Volatile
        private var instance: WallpaperRotation? = null

        fun of(context: Context): WallpaperRotation = instance ?: synchronized(this) {
            instance ?: WallpaperRotation(context.applicationContext).also { instance = it }
        }
    }
}

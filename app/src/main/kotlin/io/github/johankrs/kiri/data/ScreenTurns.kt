package io.github.johankrs.kiri.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.core.content.edit
import io.github.johankrs.kiri.core.look.ScreenTurn

/**
 * Holds Kiri's window to the [ScreenTurn] the person chose. The choice is also noted apart from
 * the settings, where a window that is starting can read it at once: Kiri then starts the right
 * way round, instead of turning (and starting over) once its settings arrive.
 *
 * Held to portrait or to landscape, the device's sensor still says which way up: turned around,
 * Kiri turns with it, whether the device's own auto-rotate is on or off. A tablet on Android 16
 * or later only listens because MainActivity asks to keep its say in the manifest.
 */
object ScreenTurns {
    private const val NOTES = "screen"
    private const val KEY_TURN = "turn"

    /** The choice as last noted, for a window that is starting before its settings arrive. */
    fun noted(context: Context): ScreenTurn =
        ScreenTurn.fromKey(notes(context).getString(KEY_TURN, null))

    /** Holds [activity] to [turn], and notes it for the next time a window starts. */
    fun hold(activity: Activity, turn: ScreenTurn) {
        val wanted = turn.orientation
        if (activity.requestedOrientation != wanted) activity.requestedOrientation = wanted
        val notes = notes(activity)
        if (notes.getString(KEY_TURN, null) != turn.key) notes.edit { putString(KEY_TURN, turn.key) }
    }

    /** What Android is asked for. "Sensor" ones turn around within the shape asked for. */
    val ScreenTurn.orientation: Int
        get() = when (this) {
            ScreenTurn.SYSTEM -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            ScreenTurn.ALWAYS -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
            ScreenTurn.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            ScreenTurn.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }

    private fun notes(context: Context) = context.applicationContext.getSharedPreferences(NOTES, Context.MODE_PRIVATE)
}

/** The activity this context is, or is wrapped around; null for one of no window. */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

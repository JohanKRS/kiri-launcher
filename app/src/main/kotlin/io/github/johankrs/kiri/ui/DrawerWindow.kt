package io.github.johankrs.kiri.ui

import android.content.Intent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.flow.first

/**
 * Leaves the wallpaper out of Kiri's window while an app is in front of the open drawer.
 *
 * When an app closes, the device brings Kiri's window back by fading it in (on One UI also
 * shrinking it to its size, in about half a second) over what is under it: the wallpaper. Until
 * the window is seen, the sharp wallpaper is, and the drawer comes in over it, which Kiri cannot
 * change from inside its window. All the way open, though, the drawer covers the whole screen
 * with glass of its own: Kiri's blurred copy of the wallpaper under its tint. Its window needs
 * nothing under it then. So as Kiri goes out of sight there ([covers]), the window stops asking
 * for the wallpaper, and on the way back the device has none to show first.
 *
 * The window asks for it again, unseen under the glass, once the device says it is done
 * bringing Kiri back ([enteredTick]), and in any case a moment after Kiri is in front, as the
 * drawer starts to go, or as the Home button takes Kiri back to its first screen.
 *
 * Only for a phone or tablet, where the wallpaper is the device's ([enabled]): on a TV the
 * window is Kiri's to begin with (see `TvWindow`).
 */
@Composable
internal fun DrawerWindow(enabled: Boolean, covers: () -> Boolean, enteredTick: Int) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    val window = activity.window
    val coversNow by rememberUpdatedState(covers)
    // Whether the window is left without the wallpaper now.
    val bare = remember { mutableStateOf(false) }
    val showWallpaper = remember(window) {
        {
            if (bare.value) {
                bare.value = false
                window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            }
        }
    }

    DisposableEffect(activity, enabled) {
        if (!enabled) {
            showWallpaper()
            return@DisposableEffect onDispose {}
        }
        val decor = window.decorView
        val lateShow = Runnable { showWallpaper() }
        val lifecycle = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    decor.removeCallbacks(lateShow)
                    if (coversNow() && !bare.value) {
                        bare.value = true
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                    }
                }
                // Should the device never say it is done bringing Kiri back.
                Lifecycle.Event.ON_RESUME -> if (bare.value) decor.postDelayed(lateShow, LATE_SHOW_MS)
                else -> Unit
            }
        }
        // The Home button closes the drawer: the home screen needs the wallpaper from the start.
        val home = Consumer<Intent> { intent ->
            if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) showWallpaper()
        }
        activity.lifecycle.addObserver(lifecycle)
        activity.addOnNewIntentListener(home)
        onDispose {
            decor.removeCallbacks(lateShow)
            activity.lifecycle.removeObserver(lifecycle)
            activity.removeOnNewIntentListener(home)
            showWallpaper()
        }
    }

    // Back and brought in: the wallpaper again, under glass that hides it.
    LaunchedEffect(enteredTick) { showWallpaper() }

    // The drawer starting to go shows what is under it: the wallpaper has to be there.
    val isBare = bare.value
    LaunchedEffect(isBare) {
        if (isBare) {
            snapshotFlow { coversNow() }.first { !it }
            showWallpaper()
        }
    }
}

/** How long after Kiri is in front again its window takes the wallpaper back at the latest. */
private const val LATE_SHOW_MS = 1500L

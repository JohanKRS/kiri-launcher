package io.github.johankrs.kiri.ui.tv

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.johankrs.kiri.core.tv.TvLook
import kotlinx.coroutines.delay

/**
 * The TV's home screen left alone: after as many minutes as the person chose ([TvLook.rest]),
 * the banners fade back to [TvLook.REST_OPACITY], slowly, and the wallpaper shows; the widgets
 * stay. Any key brings them back, quickly, and does nothing else: the key that wakes the screen
 * does not also move the focus or open an app.
 */
@Stable
internal class TvRest {
    /** How much of the banners shows: 1 awake, a quarter at rest. */
    val opacity = Animatable(1f)

    var resting by mutableStateOf(false)
        private set

    /** When a key was last pressed, or the screen last came back. */
    var since by mutableLongStateOf(SystemClock.uptimeMillis())
        private set

    // The key whose press woke the screen: its letting go is not a press of its own.
    private var swallow = -1

    /**
     * Takes [event] when it only wakes the screen; true when it was taken. Every key counts as
     * the screen being used.
     */
    fun wake(event: KeyEvent): Boolean {
        since = SystemClock.uptimeMillis()
        val code = event.nativeKeyEvent.keyCode
        if (code == swallow) {
            if (event.type == KeyEventType.KeyUp) {
                swallow = -1
                return true
            }
            if (event.type == KeyEventType.KeyDown) {
                if (event.nativeKeyEvent.repeatCount > 0) return true
                // Its release may have gone to another window. A new press counts normally.
                swallow = -1
            }
        }
        if (!resting) return false
        resting = false
        if (event.type == KeyEventType.KeyDown) swallow = code
        return true
    }

    /** Counts as use without a key: the screen came back from an app, or Home was pressed. */
    fun touch() {
        since = SystemClock.uptimeMillis()
        resting = false
    }

    fun rest() {
        resting = true
    }

    /** Back from rest, without counting as use. */
    fun awake() {
        resting = false
    }
}

/**
 * The rest of the TV's home screen, for [look], while it can rest ([may]: it is in front, with
 * nothing open over it). [homeTick] changes when Home is pressed, which wakes it too.
 */
@Composable
internal fun rememberTvRest(look: TvLook, may: Boolean, homeTick: Int): TvRest {
    val rest = remember { TvRest() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) rest.touch() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(homeTick) { rest.touch() }
    // Free again (the settings closed over it): the minutes count from now.
    LaunchedEffect(may) { if (may) rest.touch() }
    val minutes = look.restMinutes
    LaunchedEffect(minutes, may, rest.since) {
        if (!may || minutes == null) {
            rest.awake()
            return@LaunchedEffect
        }
        val wait = minutes * 60_000L - (SystemClock.uptimeMillis() - rest.since)
        if (wait > 0) delay(wait)
        rest.rest()
    }
    LaunchedEffect(rest.resting) {
        if (rest.resting) {
            rest.opacity.animateTo(TvLook.REST_OPACITY, tween(REST_FADE_MILLIS, easing = LinearEasing))
        } else {
            rest.opacity.animateTo(1f, tween(WAKE_MILLIS, easing = FastOutSlowInEasing))
        }
    }
    return rest
}

/** How long the banners take to fade back: slowly, so it is not seen as a change. */
private const val REST_FADE_MILLIS = 2_500

/** How long they take to come back: at once, nearly. */
private const val WAKE_MILLIS = 220

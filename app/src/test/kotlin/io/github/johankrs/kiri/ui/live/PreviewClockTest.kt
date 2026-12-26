package io.github.johankrs.kiri.ui.live

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import io.github.johankrs.kiri.core.look.LiveMotion
import io.github.johankrs.kiri.ui.LocalOutOfSight
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PreviewClockTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun hiddenAndStillPreviewsStopAndResumeWithoutCatchingUp() {
        val covered = mutableStateOf(false)
        val motion = mutableStateOf(LiveMotion.NORMAL)
        lateinit var time: State<Double>
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalOutOfSight provides { covered.value }) {
                time = rememberSceneTime(motion.value, mediaInFront())
            }
        }
        val clock = compose.mainClock
        // A paused animation has no pending frame to deliver the state change for us.
        fun change(block: () -> Unit) {
            compose.runOnUiThread {
                block()
                Snapshot.sendApplyNotifications()
            }
            clock.advanceTimeByFrame()
        }
        val start = time.value
        clock.advanceTimeBy(300)
        assertTrue(time.value > start)
        change { covered.value = true }
        clock.advanceTimeBy(100)
        val last = time.value
        clock.advanceTimeBy(5_000)
        assertEquals(last, time.value)

        change { covered.value = false }
        clock.advanceTimeBy(200)
        assertTrue(time.value > last && time.value < last + 0.3, "Resume from $last to ${time.value}")
        change { motion.value = LiveMotion.STILL }
        clock.advanceTimeBy(100)
        val still = time.value
        clock.advanceTimeBy(500)
        assertEquals(still, time.value)
    }
}

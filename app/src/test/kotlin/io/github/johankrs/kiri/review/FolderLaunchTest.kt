package io.github.johankrs.kiri.review

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import io.github.johankrs.kiri.core.FormFactor
import io.github.johankrs.kiri.core.GridProfile
import io.github.johankrs.kiri.core.Surface
import io.github.johankrs.kiri.core.layout.ItemContent
import io.github.johankrs.kiri.core.look.HomeStyle
import io.github.johankrs.kiri.core.look.MotionSettings
import io.github.johankrs.kiri.data.AppRepository
import io.github.johankrs.kiri.data.SettingsStore
import io.github.johankrs.kiri.ui.KiriApp
import io.github.johankrs.kiri.ui.homeAway
import io.github.johankrs.kiri.ui.theme.Backdrop
import io.github.johankrs.kiri.ui.theme.LocalBackdrop
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-sw360dp-w360dp-h780dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class FolderLaunchTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val inside get() = rule.onNodeWithText("Fotos")
    private val outside get() = rule.onNodeWithText("Notas")

    private fun openFolder(style: HomeStyle) {
        val activity = rule.activity
        val pm = shadowOf(activity.packageManager)
        val packageId = "org.example.tools"
        val keys = listOf("Fotos", "Mapas", "Clima", "Notas").map { label ->
            val component = ComponentName(packageId, "$packageId.$label")
            pm.addOrUpdateActivity(ActivityInfo().apply {
                applicationInfo = ApplicationInfo().apply { packageName = packageId }
                packageName = packageId
                name = component.className
                nonLocalizedLabel = label
                icon = android.R.drawable.ic_menu_gallery
                exported = true
            })
            pm.addIntentFilterForActivity(component, IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            })
            component.flattenToString()
        }
        val profile = GridProfile(Surface.HOME, FormFactor.PHONE, false)
        val settings = SettingsStore.of(activity)
        val repository = AppRepository.of(activity)
        runBlocking {
            settings.setMotion(MotionSettings(home = style))
            settings.addToHome(profile, ItemContent.Folder("f", "Viagem", keys.dropLast(1)), 0, null)
            settings.addToHome(profile, ItemContent.App(keys.last()), 0, null)
        }
        rule.setContent {
            val backdrop = remember { Backdrop() }
            CompositionLocalProvider(LocalBackdrop provides backdrop) {
                KiriApp(repository, settings, backdrop, refreshTick = 0, homeTick = 0)
            }
        }
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("Notas").fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Viagem, pasta com 3 apps").performClick()
        inside.assertIsDisplayed()
    }

    private fun tapApp(available: Boolean = true) {
        val label = inside.fetchSemanticsNode().boundsInRoot
        val icon = Offset(label.center.x, label.top - 28f * rule.activity.resources.displayMetrics.density)
        rule.mainClock.autoAdvance = false
        rule.onRoot().performTouchInput { click(icon) }
        rule.mainClock.advanceTimeBy(160)
        if (available) {
            assertEquals("org.example.tools.Fotos", shadowOf(rule.activity).nextStartedActivity?.component?.className)
        }
    }

    private fun leaveAndReturn(state: Lifecycle.State) {
        rule.activityRule.scenario.moveToState(state)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.mainClock.advanceTimeByFrame()
        inside.assertDoesNotExist()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithContentDescription("Viagem, pasta com 3 apps").assertIsDisplayed()
    }

    @Test fun sharedFocusLayerBlursOnTheWayOutAndIsSharpAtRest() {
        fun frame(away: Float) = GraphicsLayerScope().apply {
            homeAway(HomeStyle.FOCUS, away, pivot = null, fades = false, byItem = true)
        }
        assertNull(frame(0f).renderEffect)
        val leaving = frame(0.6f)
        assertTrue(leaving.renderEffect is BlurEffect)
        assertEquals(0.97f, leaving.scaleX, 0.001f)
        assertEquals(leaving.scaleX, leaving.scaleY, 0f)
        assertEquals(1f, leaving.alpha, 0f)
    }

    @Test fun focusTransformsFolderAndHomeTogetherUntilTheAppCoversThem() {
        openFolder(HomeStyle.FOCUS)
        val panel = inside.fetchSemanticsNode().boundsInRoot.width
        val home = outside.fetchSemanticsNode().boundsInRoot.width
        tapApp()
        val scale = outside.fetchSemanticsNode().boundsInRoot.width / home
        assertTrue("Focus should be in progress: $scale", scale in 0.949f..0.99f)
        assertEquals(scale, inside.fetchSemanticsNode().boundsInRoot.width / panel, 0.002f)
        // Slow launches must not remove the panel on a fixed timer.
        rule.mainClock.advanceTimeBy(650)
        inside.assertExists()
        leaveAndReturn(Lifecycle.State.CREATED)
    }

    @Test fun aQuickReturnFromAPartialWindowClosesTheFolderEvenWithoutMotion() {
        openFolder(HomeStyle.NONE)
        tapApp()
        inside.assertExists()
        leaveAndReturn(Lifecycle.State.STARTED)
    }

    @Test fun waveAlsoMovesTheOpenPanelAndAnUnrelatedPauseKeepsItOpen() {
        openFolder(HomeStyle.WAVE)
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        val before = inside.fetchSemanticsNode().boundsInRoot.width
        tapApp()
        assertTrue(inside.fetchSemanticsNode().boundsInRoot.width > before * 1.05f)
        leaveAndReturn(Lifecycle.State.CREATED)
    }

    @Test fun anUnavailableAppDoesNotDismissTheRemainingChoices() {
        openFolder(HomeStyle.FOCUS)
        shadowOf(rule.activity.application).checkActivities(true)
        shadowOf(rule.activity.packageManager).removeActivity(ComponentName("org.example.tools", "org.example.tools.Fotos"))
        tapApp(available = false)
        rule.mainClock.advanceTimeBy(900)
        rule.mainClock.autoAdvance = true
        assertEquals(rule.activity.getString(io.github.johankrs.kiri.R.string.launch_app_failed), ShadowToast.getTextOfLatestToast())
        rule.onNodeWithText("Mapas").assertIsDisplayed()
        rule.onNodeWithText("Clima").assertIsDisplayed()
    }
}

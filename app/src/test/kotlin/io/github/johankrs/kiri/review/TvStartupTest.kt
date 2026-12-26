package io.github.johankrs.kiri.review

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import io.github.johankrs.kiri.core.tv.HomeRoute
import io.github.johankrs.kiri.core.tv.TvWidgets
import io.github.johankrs.kiri.data.AppRepository
import io.github.johankrs.kiri.data.HomeButton
import io.github.johankrs.kiri.data.SettingsStore
import io.github.johankrs.kiri.ui.KiriApp
import io.github.johankrs.kiri.ui.theme.Backdrop
import io.github.johankrs.kiri.ui.theme.LocalBackdrop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-w960dp-h540dp-land-television-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class TvStartupTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun anotherLauncherOwnsHomeAndSetupOnlyOpensFromSettings() {
        val activity = rule.activity
        val pm = shadowOf(activity.packageManager)
        pm.setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        val factoryHome = ComponentName("org.example.tv", "org.example.tv.Home")
        pm.addActivityIfNotPresent(factoryHome)
        pm.addIntentFilterForActivity(factoryHome, IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addCategory(Intent.CATEGORY_DEFAULT)
            priority = 10
        })
        assertEquals(HomeRoute.TAKE_OVER, HomeButton.state(activity).route)
        val settings = SettingsStore.of(activity)
        // Keep the test offline. There is no prior choice about the Home button.
        runBlocking { settings.setTvWidgets(TvWidgets.NONE) }
        val repository = AppRepository.of(activity)
        rule.setContent {
            val backdrop = remember { Backdrop() }
            CompositionLocalProvider(LocalBackdrop provides backdrop) {
                KiriApp(repository, settings, backdrop, refreshTick = 0, homeTick = 0)
            }
        }
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodes(isSelected() or hasText("Botão Home")).fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
        rule.onNodeWithText("Botão Home").assertDoesNotExist()
        rule.onNodeWithContentDescription("Todos os apps").assertIsSelected().assertIsDisplayed()
        rule.onNodeWithContentDescription("Configurações").performSemanticsAction(SemanticsActions.OnClick)
        rule.onNodeWithText("Botão Home").assertIsDisplayed().performClick()
        rule.onNodeWithText("O botão Home abre", ignoreCase = true).assertIsDisplayed()
        assertFalse(runBlocking { settings.tvHomeButton.first() })
    }
}

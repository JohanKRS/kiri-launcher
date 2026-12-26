package io.github.johankrs.kiri.review

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.unit.dp
import io.github.johankrs.kiri.core.look.MotionSettings
import io.github.johankrs.kiri.ui.Screen
import io.github.johankrs.kiri.ui.settings.SettingsPanes
import io.github.johankrs.kiri.ui.settings.MotionSettingsScreen
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import io.github.johankrs.kiri.ui.settings.SettingsIndexScreen
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.kiriSheet
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class ConfiguracoesTest {
    @get:Rule val regra = createAndroidComposeRule<ComponentActivity>()
    private val pasta = File(checkNotNull(System.getProperty("kiri.capturas"))).apply { mkdirs() }

    private fun gravar(nome: String) {
        regra.waitForIdle()
        File(pasta, "$nome.txt").writeText(regra.onRoot(useUnmergedTree=true).printToString(maxDepth=30))
        regra.runOnIdle { regra.activity.salvarQuadro(pasta, nome) }
    }

    private fun conferir(nome:String, escuro:Boolean, escala:Float=1f) {
        var abriu = false
        regra.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, escala)) {
                KiriTheme(dark=escuro) {
                    Box(Modifier.fillMaxSize().kiriSheet()) {
                        SettingsIndexScreen(
                            onBack={}, onOpenHomeGrid={}, onOpenDrawerGrid={}, onOpenGestures={},
                            onOpenDrawerLook={}, onOpenIcons={}, onOpenMotion={}, onOpenWallpaper={},
                            onOpenTypography={}, onOpenWidgets={}, onOpenFolders={}, onOpenHiddenApps={},
                            onOpenAppIcon={}, onOpenBackup={abriu=true}, onTheme={}, onOpenGlassColor={},
                            glassColorSummary="Do papel de parede", onScreenTurn={},
                        )
                    }
                }
            }
        }
        regra.onNodeWithText("Configurações").assertIsDisplayed()
        gravar("$nome-inicio")
        val acoes = regra.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        println("$nome, ações ${acoes.size}, escala $escala")
        regra.onNodeWithText("Backup e restauração").performScrollTo().assertIsDisplayed()
        gravar("$nome-fim")
        regra.onNodeWithText("Backup e restauração").performClick()
        regra.runOnIdle { assertTrue(abriu) }
    }

    @Test @Config(qualifiers="pt-rBR-sw360dp-w360dp-h780dp-port-xhdpi")
    fun telefone() = conferir("celular",false)

    @Test @Config(qualifiers="pt-rBR-sw320dp-w320dp-h640dp-port-xhdpi")
    fun compacto() = conferir("compacto",true,1.5f)

    @Test @Config(qualifiers="pt-rBR-sw800dp-w1280dp-h800dp-land-mdpi")
    fun tablet() = conferir("tablet",false)

    @Test @Config(qualifiers="pt-rBR-sw800dp-w1280dp-h800dp-land-mdpi")
    fun duasColunasPreservamOpcaoERolagemAoRedimensionar() {
        val width = mutableStateOf(1280.dp)
        val scale = mutableStateOf(1f)
        val destination = mutableStateOf(Screen.SETTINGS)
        regra.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale.value)) {
                KiriTheme(dark = false) {
                    val scroll = rememberScrollState()
                    SettingsPanes(
                        screen = destination.value, allowSplit = true,
                        modifier = Modifier.width(width.value).fillMaxHeight().kiriSheet(),
                        index = {
                            SettingsIndexScreen(
                                onBack = {}, onOpenHomeGrid = {}, onOpenDrawerGrid = {}, onOpenGestures = {},
                                onOpenDrawerLook = {}, onOpenIcons = {}, onOpenMotion = { destination.value = Screen.MOTION_SETTINGS },
                                onOpenWallpaper = {}, onOpenTypography = {}, onOpenWidgets = {}, onOpenFolders = {},
                                onOpenHiddenApps = {}, onOpenAppIcon = {}, onOpenBackup = {}, onTheme = {}, onOpenGlassColor = {},
                                glassColorSummary = "Do papel de parede", onScreenTurn = {}, scroll = scroll, onSearch = {},
                                glassSummary = "Desfoque de 24 dp · Opacidade de 55%",
                            )
                        },
                    ) { screen, _ ->
                        if (screen == Screen.MOTION_SETTINGS) MotionSettingsScreen(MotionSettings(), {}, {})
                    }
                }
            }
        }
        regra.onNodeWithText("Vidro e desfoque").assertIsSelected()
        regra.onNodeWithText("Animações").performScrollTo().performClick()
        regra.waitForIdle()
        regra.onNode(isSelected() and hasText("Animações")).assertIsDisplayed()
        regra.onNodeWithText("Velocidade das animações").performScrollTo().assertIsDisplayed()
        gravar("tablet-duas-colunas")
        regra.onNodeWithText("Backup e restauração").performScrollTo().assertIsDisplayed()
        regra.runOnIdle { width.value = 520.dp; scale.value = 1.5f }
        regra.onNodeWithText("Configurações").assertDoesNotExist()
        regra.onNodeWithText("Velocidade das animações").performScrollTo().assertIsDisplayed()
        regra.runOnIdle { width.value = 1280.dp; scale.value = 1f }
        regra.onNodeWithText("Configurações").assertIsDisplayed()
        regra.onNodeWithText("Backup e restauração").assertIsDisplayed()
        regra.onNode(isSelected() and hasText("Animações")).assertExists()
    }
}

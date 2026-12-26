package io.github.johankrs.kiri.review

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import io.github.johankrs.kiri.core.look.MotionSettings
import io.github.johankrs.kiri.ui.Screen
import io.github.johankrs.kiri.ui.settings.LocalSelectedSetting
import io.github.johankrs.kiri.ui.settings.MotionSettingsScreen
import io.github.johankrs.kiri.ui.settings.SELECTION_BACKING
import io.github.johankrs.kiri.ui.settings.SELECTION_TINT
import io.github.johankrs.kiri.ui.settings.SettingsIndexScreen
import io.github.johankrs.kiri.ui.settings.SettingsLinkRow
import io.github.johankrs.kiri.ui.settings.SettingsPanes
import io.github.johankrs.kiri.ui.settings.selectedInk
import io.github.johankrs.kiri.ui.theme.Backdrop
import io.github.johankrs.kiri.ui.theme.KiriColors
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.LocalBackdrop
import io.github.johankrs.kiri.ui.theme.SHEET_TINT
import io.github.johankrs.kiri.ui.theme.SHEET_TINT_ALONE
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

    @Test @Config(qualifiers = "pt-rBR-sw600dp-w800dp-h480dp-land-mdpi")
    fun contrasteNaSelecaoComFotoClaraOuEscura() {
        val dark = mutableStateOf(false)
        val backdrop = Backdrop().apply {
            screenSize = IntSize(800, 480)
            deepImage = createBitmap(2, 1).also {
                it.setPixel(0, 0, Color.Black.toArgb())
                it.setPixel(1, 0, Color.White.toArgb())
            }.asImageBitmap()
        }
        lateinit var colors: KiriColors
        regra.setContent {
            KiriTheme(dark = dark.value) {
                colors = KiriTheme.colors
                CompositionLocalProvider(
                    LocalBackdrop provides backdrop,
                    LocalSelectedSetting provides "Vidro e desfoque",
                    LocalDensity provides Density(1f, 1.5f),
                ) {
                    Box(Modifier.fillMaxSize().kiriSheet()) {
                        SettingsLinkRow("Vidro e desfoque", "Desfoque de 24 dp · Opacidade de 55%", {})
                    }
                }
            }
        }
        for (escuro in listOf(false, true)) {
            dark.value = escuro
            regra.onNodeWithText("Vidro e desfoque").assertIsDisplayed().assertIsSelected()
            gravar(if (escuro) "vidro-escuro" else "vidro-claro")
            for (foto in listOf(Color.Black, Color.White)) {
                for (comFoto in listOf(false, true)) {
                    val tint = if (comFoto) SHEET_TINT else SHEET_TINT_ALONE
                    val sheet = colors.surface.copy(alpha = tint).compositeOver(foto)
                    val card = colors.card.compositeOver(sheet)
                    val selected = colors.accent.copy(alpha = SELECTION_TINT).compositeOver(card)
                    val base = if (!escuro && comFoto) {
                        colors.surface.copy(alpha = SELECTION_BACKING).compositeOver(selected)
                    } else selected
                    fun conferir(tinta: Color, fundo: Color) {
                        val ratio = ColorUtils.calculateContrast(tinta.toArgb(), fundo.toArgb())
                        assertTrue("$ratio, dark=$escuro, photo=$comFoto, $tinta on $fundo", ratio >= 4.5)
                    }
                    conferir(colors.onSurfaceMuted, card)
                    conferir(colors.onSurfaceMuted, base)
                    conferir(colors.selectedInk, base)
                }
            }
        }
    }
}

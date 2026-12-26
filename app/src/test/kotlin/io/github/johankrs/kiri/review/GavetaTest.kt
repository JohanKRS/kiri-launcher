package io.github.johankrs.kiri.review

import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.core.*
import io.github.johankrs.kiri.core.look.DrawerLook
import io.github.johankrs.kiri.core.look.IconSettings
import io.github.johankrs.kiri.data.AppRepository
import io.github.johankrs.kiri.ui.DrawerSurface
import io.github.johankrs.kiri.ui.settings.GridSettingsScreen
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.kiriSheet
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*

/** Gaveta original e ícones do Kiri com atividades locais de teste. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35], qualifiers="pt-rBR-sw320dp-w320dp-h640dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class GavetaTest {
    @get:Rule val regra = createAndroidComposeRule<ComponentActivity>()
    private val pasta = File(checkNotNull(System.getProperty("kiri.capturas"))).apply { mkdirs() }
    private val dados = mutableStateOf(emptyList<AppEntry>())
    private val grade = mutableStateOf(GridSpec.default(FormFactor.PHONE, landscape=false))
    private val log = mutableListOf<String>()
    private val imagens = listOf(R.mipmap.ic_launcher_lilac, R.mipmap.ic_launcher_blue,
        R.mipmap.ic_launcher_smoke, R.mipmap.ic_launcher_mist, R.mipmap.ic_launcher_night, R.mipmap.ic_launcher_rose)

    private fun preparar(qtd: Int): AppRepository {
        val a = regra.activity
        val pm = shadowOf(a.packageManager)
        val repo = AppRepository.of(a)
        repo.iconSettings = IconSettings()
        dados.value = List(qtd) { i ->
            val nome = a.packageName+".Gaveta"+i
            pm.addOrUpdateActivity(ActivityInfo().apply {
                applicationInfo = a.applicationInfo
                packageName = a.packageName
                name = nome
                icon = imagens[i%imagens.size]
                exported = true
            })
            AppEntry(a.packageName,nome,"App "+(i+1).toString().padStart(3,'0'))
        }
        return repo
    }

    private fun abrir(qtd: Int = 120, onSearch: (() -> Unit)? = null) {
        val repo = preparar(qtd)
        regra.setContent {
            KiriTheme(dark=true) {
                DrawerSurface(apps=dados.value,spec=grade.value,look=DrawerLook(),
                    repository=repo,interactive=true,onLaunch={app,_->log+=app.label},
                    modifier=Modifier.background(Color(0xFF403258)), onSearch=onSearch)
            }
        }
        regra.waitForIdle()
        regra.waitUntil(timeoutMillis=12000) {
            repo.cachedIcon(dados.value.first(),112,IconSettings()) != null
        }
        regra.mainClock.advanceTimeBy(500)
    }

    private fun quadro(nome: String): androidx.compose.ui.geometry.Rect {
        regra.waitForIdle()
        val nos=regra.onAllNodes(hasClickAction(),useUnmergedTree=true).fetchSemanticsNodes()
        File(pasta,"$nome.txt").writeText(regra.onRoot(useUnmergedTree=true).printToString(maxDepth=30))
        regra.runOnIdle { regra.activity.salvarQuadro(pasta,nome) }
        val b=nos.firstOrNull()?.boundsInRoot
        println("$nome, ${dados.value.size} apps, ${nos.size} ações, primeira célula ${b?.width} x ${b?.height} px")
        return checkNotNull(b) { "Nenhum app encontrado em $nome" }
    }
    @Test fun barraUsaEspacoProprioENaoDeixaBuracoQuandoOculta() {
        abrir { log += "busca" }
        val barra = regra.onNodeWithText("Buscar apps e ajustes")
        val primeira = regra.onNodeWithText("App 001")
        val segunda = regra.onNodeWithText("App 006")
        val px = regra.activity.resources.displayMetrics.density
        fun SemanticsNodeInteraction.limites() = fetchSemanticsNode().boundsInRoot
        fun conferirLinhas() {
            assertEquals(grade.value.gapDp * px, segunda.limites().top - primeira.limites().bottom, 0.5f)
        }
        val topo = barra.assertIsDisplayed().limites().top
        quadro("gaveta-com-busca")
        for (espaco in listOf(GridSpec.DEFAULT_SEARCH_GAP_DP, 0, 10, 64)) {
            regra.runOnIdle { grade.value = grade.value.copy(searchGapDp = espaco) }
            assertEquals(espaco * px, primeira.limites().top - barra.limites().bottom, 0.5f)
            conferirLinhas()
        }
        regra.runOnIdle { grade.value = grade.value.copy(showSearchBar = false) }
        barra.assertDoesNotExist()
        quadro("gaveta-sem-busca")
        assertEquals(topo - 6 * px, primeira.limites().top, 0.5f)
        conferirLinhas()
        primeira.performClick()
        regra.runOnIdle { grade.value = grade.value.copy(showSearchBar = true) }
        barra.assertIsDisplayed().assertHasClickAction().performClick()
        assertEquals(64 * px, primeira.limites().top - barra.limites().bottom, 0.5f)
        regra.runOnIdle { assertEquals(listOf("App 001", "busca"), log) }
    }

    @Test fun previaSegueOControleDeBuscaESuaDistancia() {
        val profile = GridProfile(Surface.DRAWER, FormFactor.PHONE, landscape = false)
        val repo = preparar(18)
        regra.setContent {
            KiriTheme(dark = true) {
                Box(Modifier.fillMaxSize().kiriSheet()) {
                    GridSettingsScreen(profile, grade.value, { grade.value = it }, {}, preview = { spec ->
                        DrawerSurface(
                            apps = dados.value, spec = spec, look = DrawerLook(), repository = repo,
                            interactive = false, onLaunch = { _, _ -> },
                        )
                    })
                }
            }
        }
        val barra = regra.onNodeWithText("Buscar apps e ajustes", useUnmergedTree = true)
        val botao = regra.onNodeWithText("Mostrar barra de busca")
        val aumentar = regra.onNodeWithContentDescription("Aumentar Espaço abaixo da busca", useUnmergedTree = true)
        barra.assertExists()
        aumentar.assertIsDisplayed().performClick()
        val alterado = GridSpec.DEFAULT_SEARCH_GAP_DP + 1
        regra.runOnIdle {
            assertEquals(alterado, grade.value.searchGapDp)
            regra.activity.salvarQuadro(pasta, "gaveta-ajuste-busca")
        }
        botao.assertIsDisplayed().performClick()
        barra.assertDoesNotExist()
        aumentar.assertDoesNotExist()
        regra.runOnIdle { assertFalse(grade.value.showSearchBar) }
        botao.performClick()
        barra.assertExists()
        aumentar.assertIsDisplayed()
        regra.runOnIdle {
            assertTrue(grade.value.showSearchBar)
            assertEquals(alterado, grade.value.searchGapDp)
        }
    }

    @Test
    @Config(qualifiers = "pt-rBR-sw600dp-w960dp-h600dp-land-xhdpi")
    fun barraOcultaNoTabletLiberaAPrimeiraLinhaMesmoComRotulosDesativados() {
        val tablet = GridSpec.default(FormFactor.TABLET, landscape = true)
        val repo = preparar(44)
        grade.value = tablet.copy(showSearchBar = false, showLabels = false, searchGapDp = 64)
        regra.setContent {
            KiriTheme(dark = true) {
                DrawerSurface(
                    apps = dados.value, spec = grade.value, look = DrawerLook(), repository = repo,
                    interactive = true, onLaunch = { app, _ -> log += app.label }, onSearch = { log += "busca" },
                )
            }
        }
        val barra = regra.onNodeWithText("Buscar apps e ajustes")
        barra.assertDoesNotExist()
        val primeiro = regra.onNodeWithContentDescription("App 001")
        val topo = primeiro.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
        primeiro.performClick()
        regra.runOnIdle { grade.value = grade.value.copy(showSearchBar = true) }
        val px = regra.activity.resources.displayMetrics.density
        val visivel = barra.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(topo + 6 * px, visivel.top, 0.5f)
        assertEquals(visivel.bottom + 64 * px, primeiro.fetchSemanticsNode().boundsInRoot.top, 0.5f)
        barra.performClick()
        regra.runOnIdle { assertEquals(listOf("App 001", "busca"), log) }
    }

    @Test fun previaSugereAQuantidadeDeColunasSemAlterarAPreferencia() {
        val original = grade.value.copy(columns = 7, marginHorizontalDp = 160)
        val changes = mutableListOf<GridSpec>()
        val profile = GridProfile(Surface.DRAWER, FormFactor.PHONE, landscape = false)
        val repo = preparar(21)
        regra.setContent {
            KiriTheme(dark = true) {
                Box(Modifier.fillMaxSize().kiriSheet()) {
                    GridSettingsScreen(profile, original, { changes.add(it) }, {}, preview = { draft ->
                        DrawerSurface(
                            apps = dados.value, spec = draft, look = DrawerLook(), repository = repo,
                            interactive = false, onLaunch = { _, _ -> },
                        )
                    })
                }
            }
        }
        regra.waitUntil(timeoutMillis = 12000) {
            repo.cachedIcon(dados.value.first(), 112, IconSettings()) != null
        }
        regra.mainClock.advanceTimeBy(500)
        val hint = regra.onNodeWithText("até 6 colunas", substring = true)
        hint.assertIsDisplayed()
        regra.onNodeWithText("Buscar apps e ajustes", useUnmergedTree = true)
            .assertExists().assert(!hasClickAction()).assert(!hasAnyAncestor(hasClickAction()))
        regra.runOnIdle {
            assertTrue(changes.isEmpty())
            regra.activity.salvarQuadro(pasta, "gaveta-colunas")
        }
        regra.onNodeWithContentDescription("Diminuir Colunas", useUnmergedTree = true).performClick()
        hint.assertDoesNotExist()
        regra.runOnIdle { assertEquals(listOf(original.copy(columns = 6)), changes) }
        regra.onNodeWithContentDescription("Aumentar Colunas", useUnmergedTree = true).performClick()
        hint.assertIsDisplayed()
        regra.runOnIdle { assertEquals(original, changes.last()) }
    }

    @Test fun margemMaximaNaoPodeEsvaziarAGaveta() {
        abrir()
        val normal=quadro("21-gaveta")
        regra.runOnIdle { grade.value=GridField.MARGIN_HORIZONTAL.set(grade.value,GridSpec.MARGIN_DP.last) }
        val extrema=quadro("22-margem-maxima")
        val minimo = 48f * regra.activity.resources.displayMetrics.density
        assertTrue(normal.width >= minimo)
        assertTrue(extrema.width >= minimo)
        val primeiraLinha = regra.onAllNodes(hasClickAction(), useUnmergedTree = true)
            .fetchSemanticsNodes().take(5).map { it.boundsInRoot }
        assertEquals(5, primeiraLinha.size)
        assertTrue(primeiraLinha.all { it.top == extrema.top && it.width >= minimo })
        assertTrue(primeiraLinha.zipWithNext().all { (a, b) -> a.right <= b.left })
        regra.onNodeWithText("App 001").performClick()
        regra.runOnIdle { assertEquals(listOf("App 001"),log) }
    }

    @Test fun nomeNoFimEPrimeiraTela() {
        abrir()
        val antes = quadro("23-curtos")
        regra.runOnIdle {
            val lista=dados.value
            dados.value=lista.dropLast(1)+lista.last().copy(label="Um aplicativo com nome realmente extenso")
        }
        val depois = quadro("24-longo-no-fim")
        assertEquals(177f, antes.height, 0.5f)
        assertEquals(antes, depois)
        regra.onNode(hasScrollToIndexAction()).performScrollToIndex(119)
        quadro("25-ultimo")
        regra.onNodeWithText("Um aplicativo com nome realmente extenso").performClick()
        regra.runOnIdle { assertEquals(listOf("Um aplicativo com nome realmente extenso"),log) }
    }

    @Test fun menorIconeSemNomeMantemUmAlvoInteiro() {
        abrir(10)
        regra.runOnIdle { grade.value = grade.value.copy(iconSizeDp = GridSpec.ICON_SIZE_DP.first, showLabels = false) }
        val minimo = 48f * regra.activity.resources.displayMetrics.density
        val itens = regra.onAllNodes(hasClickAction(), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }
        assertEquals(10, itens.size)
        assertTrue("Alvos da gaveta: $itens", itens.all { it.height >= minimo && it.width >= minimo })
        assertTrue(itens[4].bottom <= itens[5].top)
        regra.onNodeWithContentDescription("App 006").performClick()
        regra.runOnIdle { assertEquals(listOf("App 006"), log) }
    }

    @Test fun textosDeColunasVizinhasDeixamUmIntervaloSemEncolherOAlvo() {
        grade.value = grade.value.copy(marginHorizontalDp = GridSpec.MARGIN_DP.last)
        abrir(10)
        fun limite(rotulo: String) = regra.onNodeWithText(rotulo, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val esquerda = limite("App 001")
        val direita = limite("App 002")
        assertTrue(direita.left - esquerda.right >= 4f * regra.activity.resources.displayMetrics.density)
        val celula = regra.onAllNodes(hasClickAction(), useUnmergedTree = true).fetchSemanticsNodes().first()
        assertTrue(celula.boundsInRoot.width >= 48f * regra.activity.resources.displayMetrics.density)
    }

    @Test fun semNomeContinuaAcessivel() {
        grade.value=grade.value.copy(showLabels=false)
        abrir()
        quadro("26-sem-nomes")
        regra.onNodeWithContentDescription("App 001").assertHasClickAction().performClick()
        regra.runOnIdle { assertEquals(listOf("App 001"),log) }
    }
}

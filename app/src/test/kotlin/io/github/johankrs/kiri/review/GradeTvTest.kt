package io.github.johankrs.kiri.review

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.KeyEvent
import android.view.View
import android.view.KeyEvent.*
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import io.github.johankrs.kiri.data.TvInput
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import io.github.johankrs.kiri.core.AppEntry
import io.github.johankrs.kiri.core.look.GlassLevel
import io.github.johankrs.kiri.core.tv.*
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.tv.TvHome
import io.github.johankrs.kiri.ui.tv.TvHomeActions
import io.github.johankrs.kiri.ui.tv.TvUndo
import io.github.johankrs.kiri.ui.tv.TvHomePreview
import io.github.johankrs.kiri.ui.settings.TvReadingScreen
import io.github.johankrs.kiri.ui.theme.kiriSheet
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/** Dados locais. Exercita TvHome real com o controle, sem abrir apps, rede ou dados pessoais. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="pt-rBR-w960dp-h540dp-land-television-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class GradeTvTest {
    @get:Rule val regra = createAndroidComposeRule<ComponentActivity>()
    private val pasta = File(checkNotNull(System.getProperty("kiri.capturas"))).apply { mkdirs() }
    private val carregando = mutableStateOf(false)
    private val visivel = mutableStateOf(true)
    private val lista = mutableStateOf(emptyList<AppEntry>())
    private val tela = mutableStateOf(TvSettings(home = TvHomeItems.EMPTY, widgets = TvWidgets.NONE,
        look = TvLook(wallpaper = TvWallpaper.AURORA)))
    private val abertos = mutableListOf<String>()
    private val ocultos = mutableListOf<String>()
    private val desfazer = mutableStateOf<TvUndo?>(null)
    private var ajustes = 0
    private var edicoes = 0
    private val acoes = TvHomeActions(
        launch = { app, _ -> abertos += app.label },
        watch = {false}, openSettings = { ajustes++ }, editHome = { _, _ -> edicoes++ },
        setBanner = {_,_->}, setAppName = {_,_->}, setInputName = {_,_->},
        hide = { app -> ocultos += app.label; lista.value = lista.value.filter { it.key != app.key } },
        info = {}, store = {}, uninstall = {}, canUninstall = {false}, editWidgets = {}, openWidgetSettings = {}
    )

    private fun carregar(n: Int = 4, nomes: List<String> = emptyList(), casa: Boolean = false, entradas: List<TvInput> = emptyList()) {
        lista.value = List(n) { i ->
            AppEntry("app.teste$i","app.teste$i.Tela", nomes.getOrNull(i) ?: "Canal "+(i+1).toString().padStart(3,'0'))
        }
        if (casa) {
            val itens = lista.value.map { TvItem.App(it.key) }
            tela.value = tela.value.copy(home=TvHomeItems(itens),widgets=TvWidgets.DEFAULT,
                banners=itens.associate { it.key to TvBanner.Kiri })
        }
        regra.setContent {
            KiriTheme(dark = true) {
                TvHome(apps = if (carregando.value) emptyList() else lista.value, inputs = entradas,
                    tvAppKeys = if (carregando.value) null else emptySet(), tv = tela.value,
                    repository = null, active = true, homeVisible = { visivel.value },
                    homeTick = 0, actions = acoes, marketRows = { null }, undo = desfazer.value)
            }
        }
        regra.waitForIdle()
    }

    private fun tecla(codigo: Int, segurar: Boolean = false) {
        regra.runOnIdle { regra.activity.dispatchKeyEvent(KeyEvent(ACTION_DOWN, codigo)) }
        if (segurar) regra.mainClock.advanceTimeBy(1100)
        regra.runOnIdle { regra.activity.dispatchKeyEvent(KeyEvent(ACTION_UP, codigo)) }
        regra.waitForIdle()
    }

    private fun capturar(nome: String) {
        regra.waitForIdle()
        File(pasta, "$nome.txt").writeText(regra.onRoot(useUnmergedTree = true).printToString(maxDepth = 20))
        regra.runOnIdle { regra.activity.salvarQuadro(pasta,nome) }
    }

    @Test fun leitorNaoAnunciaTodosOsAppsProvisorioAntesDaLista() {
        val manager = regra.activity.getSystemService(android.view.accessibility.AccessibilityManager::class.java)!!
        org.robolectric.Shadows.shadowOf(manager).setTouchExplorationEnabled(true)
        carregando.value = true
        carregar(12, casa = true)
        regra.onAllNodes(hasClickAction()).assertCountEquals(0)
        regra.runOnIdle { carregando.value = false }
        regra.waitForIdle()
        regra.onAllNodes(isFocused() and hasClickAction()).assertCountEquals(1)
        regra.onNodeWithContentDescription("Canal 001, App").assertIsSelected().assertIsFocused()
        regra.onNodeWithContentDescription("Configurações").assertHasClickAction()
    }

    @Test fun leitorEncontraOsControlesSeTodosOsAppsEstiveremOcultos() {
        val manager = regra.activity.getSystemService(android.view.accessibility.AccessibilityManager::class.java)!!
        org.robolectric.Shadows.shadowOf(manager).setTouchExplorationEnabled(true)
        carregando.value = true
        carregar(0)
        regra.onAllNodes(hasClickAction()).assertCountEquals(0)
        regra.runOnIdle { carregando.value = false }
        regra.waitForIdle()
        regra.onNodeWithContentDescription("Todos os apps").assertIsSelected().assertIsFocused().assertHasClickAction()
        regra.onNodeWithContentDescription("Configurações").assertHasClickAction()
    }

    @Test fun leitorEsperaATelaVisivelEAnunciaASelecaoAtual() {
        val manager = regra.activity.getSystemService(android.view.accessibility.AccessibilityManager::class.java)!!
        org.robolectric.Shadows.shadowOf(manager).setTouchExplorationEnabled(true)
        visivel.value = false
        carregar(12, casa = true)
        val grupoPrincipal = hasAnyAncestor(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.TraversalIndex, -1f,
        ))
        regra.onNodeWithContentDescription("Configurações").assert(!grupoPrincipal)
        regra.onNodeWithContentDescription("Canal 001, App").assert(grupoPrincipal).assertIsSelected().assert(!isFocused())
        tecla(KEYCODE_DPAD_RIGHT)
        regra.onNodeWithContentDescription("Canal 002, App").assertIsSelected().assert(!isFocused())
        regra.runOnIdle { visivel.value = true }
        regra.waitForIdle()
        regra.onAllNodes(isFocused() and hasClickAction()).assertCountEquals(1)
        regra.onNodeWithContentDescription("Canal 002, App").assertIsSelected().assertIsFocused()
        assertTrue(abertos.isEmpty())
    }

    @Test fun leitorAcompanhaOCartaoDoControleEMenu() {
        val manager = regra.activity.getSystemService(android.view.accessibility.AccessibilityManager::class.java)!!
        org.robolectric.Shadows.shadowOf(manager).setTouchExplorationEnabled(true)
        carregar(12, casa = true)
        fun foco(nome: String? = null) {
            regra.onAllNodes(isFocused() and hasClickAction()).assertCountEquals(1)
            if (nome != null) regra.onNodeWithContentDescription(nome).assertIsSelected().assertIsFocused()
        }
        foco("Canal 001, App")
        tecla(KEYCODE_DPAD_RIGHT)
        foco("Canal 002, App")
        tecla(KEYCODE_DPAD_CENTER, segurar = true)
        foco()
        regra.onNodeWithText("Mover").assertIsFocused()
        tecla(KEYCODE_DPAD_DOWN)
        foco()
        regra.onNodeWithText("Mover").assert(!isFocused())
        regra.runOnIdle { regra.activity.onBackPressedDispatcher.onBackPressed() }
        regra.waitForIdle()
        foco("Canal 002, App")
        tecla(KEYCODE_DPAD_UP)
        foco()
        tecla(KEYCODE_DPAD_UP)
        foco("Configurações")
        assertTrue(abertos.isEmpty())
    }

    @Test fun leitorAbreMenuEVoltaAoMesmoCartaoSemAcessarFundo() {
        carregar(casa = true)
        regra.runOnIdle { tela.value = tela.value.copy(look = tela.value.look.copy(names = TvNameShow.NEVER)) }
        regra.onNodeWithContentDescription("Configurações").assertHasClickAction()
        regra.onNodeWithContentDescription("Relógio, Widget").assertHasClickAction()
        regra.onNodeWithContentDescription("Canal 001, App")
            .assertIsSelected().assertHasClickAction().assert(hasStateDescription("Selecionado"))
        regra.onNodeWithContentDescription("Canal 002, App").performSemanticsAction(SemanticsActions.OnLongClick)
        regra.waitForIdle()
        regra.onNodeWithContentDescription("Canal 001, App").assertDoesNotExist()
        regra.onNodeWithText("Mover").assertHasClickAction()
        regra.runOnIdle { regra.activity.onBackPressedDispatcher.onBackPressed() }
        regra.waitForIdle()
        regra.onNodeWithContentDescription("Canal 002, App").assertIsSelected().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf("Canal 002"), abertos)
    }

    @Test fun leituraRespeitaAEscolhaAntesDeGravar() {
        var gravado: TvReading? = null
        var cancelado = false
        val app = AppEntry("kiri", "kiri.Main", "Programação de esportes ao vivo")
        val item = TvItem.App(app.key)
        regra.setContent {
            KiriTheme(dark = true) {
                Box(Modifier.fillMaxSize().kiriSheet()) {
                    TvReadingScreen(TvReading(), app.label, { cancelado = true }, { gravado = it }) { draft, modifier ->
                        val tv = TvSettings(
                            look = TvLook(reading = draft, wallpaper = TvWallpaper.AURORA),
                            home = TvHomeItems(listOf(item)), widgets = TvWidgets.NONE,
                            banners = mapOf(item.key to TvBanner.Kiri),
                        )
                        TvHomePreview(listOf(app), emptyList(), tv, null, { null }, modifier)
                    }
                }
            }
        }
        regra.onNodeWithContentDescription("Aumentar Nomes dos apps").performSemanticsAction(SemanticsActions.OnClick)
        regra.onNodeWithText("Alto contraste").performSemanticsAction(SemanticsActions.OnClick)
        regra.onNodeWithContentDescription("Aumentar Margem em cada borda").performSemanticsAction(SemanticsActions.OnClick)
        capturar("tv-leitura")
        assertNull(gravado)
        regra.onNodeWithText("Ver padrão").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        regra.onNodeWithText("100%").assertExists()
        regra.onNodeWithText("Cancelar").performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(cancelado)
        assertNull(gravado)
        regra.onNodeWithText("Alto contraste").performSemanticsAction(SemanticsActions.OnClick)
        regra.onNodeWithText("Aplicar nesta TV").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(TvReading(contrast = true), gravado)
    }

    @Test fun leituraMaximaNaoCortaOsExtremosNemMudaAAcaoDoControle() {
        carregar(20, casa = true)
        regra.runOnIdle {
            tela.value = tela.value.copy(look = TvLook(
                arrangement = TvArrangement.CAROUSEL, align = TvAlign.SPREAD,
                wallpaper = TvWallpaper.AURORA, reading = TvReading(3, true, 5),
                bannerSize = 5, focusZoom = 7, focusRing = 0, carouselHeight = 1,
            ))
        }
        regra.mainClock.advanceTimeBy(1000)
        capturar("tv-leitura-inicio")
        repeat(19) { tecla(KEYCODE_DPAD_RIGHT) }
        regra.mainClock.advanceTimeBy(1000)
        capturar("tv-leitura-fim")
        regra.onNodeWithContentDescription("Canal 020, App").assertIsSelected()
        tecla(KEYCODE_DPAD_RIGHT)
        regra.mainClock.advanceTimeBy(1000)
        regra.onNodeWithContentDescription("Todos os apps").assertIsSelected()
        capturar("tv-leitura-extremo")
        tecla(KEYCODE_DPAD_LEFT)
        tecla(KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Canal 020"), abertos)
    }

    @Test fun leitorIdentificaEntradaESelecionaNaGrade() {
        carregar(entradas = listOf(TvInput("id", "HDMI 1", TvInputKind.HDMI)))
        regra.onNodeWithContentDescription("Todos os apps").assertHasClickAction().performSemanticsAction(SemanticsActions.OnClick)
        regra.waitForIdle()
        regra.onNodeWithContentDescription("Entrada HDMI 1").assertIsSelected().assertIsFocused().assertHasClickAction()
        regra.onNodeWithContentDescription("Canal 003, App").performSemanticsAction(SemanticsActions.OnClick)
        regra.waitForIdle()
        assertEquals(listOf("Canal 003"), abertos)
        regra.onNodeWithContentDescription("Canal 003, App").assertIsSelected().assertIsFocused()
    }

    @Test fun indiceAlcancaFimSemTecladoNemPercorrerTodasAsLinhas() {
        carregar(120)
        tecla(KEYCODE_DPAD_CENTER)
        tecla(KEYCODE_DPAD_UP)
        regra.onNodeWithContentDescription("Início").assertIsSelected().assertIsFocused()
        tecla(KEYCODE_DPAD_LEFT)
        regra.onNodeWithContentDescription("Fim").assertIsSelected().assertIsFocused()
        capturar("indice-fim")
        tecla(KEYCODE_DPAD_CENTER)
        regra.mainClock.advanceTimeBy(400)
        regra.onNodeWithContentDescription("Canal 120, App").assertIsSelected()
        tecla(KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Canal 120"), abertos)
    }

    @Test fun indiceSoContemLetrasVisiveisEVoltarPreservaPosicao() {
        carregar(8, listOf("Água", "Avião", "Bolo", "Café", "Dia", "Jogo", "Sol", "Vídeo"))
        tecla(KEYCODE_DPAD_CENTER)
        tecla(KEYCODE_DPAD_RIGHT)
        tecla(KEYCODE_DPAD_UP)
        regra.onNodeWithContentDescription("A").assertHasClickAction()
        regra.onNodeWithContentDescription("E").assertDoesNotExist()
        regra.runOnIdle { regra.activity.onBackPressedDispatcher.onBackPressed() }
        regra.waitForIdle()
        regra.onNodeWithContentDescription("Avião, App").assertIsSelected()
        tecla(KEYCODE_DPAD_UP)
        regra.onNodeWithContentDescription("S").performSemanticsAction(SemanticsActions.OnClick)
        regra.waitForIdle()
        regra.onNodeWithContentDescription("Sol, App").assertIsSelected()
    }

    @Test fun desfazerDoControleRecuperaUltimoSemRoubarFoco() {
        carregar(8)
        val inicio = lista.value
        tecla(KEYCODE_DPAD_CENTER)
        tecla(KEYCODE_DPAD_DOWN)
        tecla(KEYCODE_DPAD_RIGHT)
        regra.runOnIdle {
            lista.value = inicio.dropLast(1)
            desfazer.value = TvUndo(TvItem.App(inicio.last().key).key, true) { depois ->
                lista.value = inicio
                desfazer.value = null
                depois()
            }
        }
        regra.waitForIdle()
        regra.onNodeWithContentDescription("Canal 007, App").assertIsSelected()
        val notice = regra.onNodeWithText("segure OK", substring = true).assertHasClickAction().fetchSemanticsNode()
        val firstTile = regra.onNodeWithContentDescription("Canal 001, App").fetchSemanticsNode()
        assertTrue(notice.boundsInRoot.bottom < firstTile.boundsInRoot.top)
        capturar("tv-desfazer")
        tecla(KEYCODE_MENU)
        regra.onNodeWithContentDescription("Canal 008, App").assertIsSelected()
        tecla(KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Canal 008"), abertos)
    }

    @Test fun segurarOkMostraAcaoEDesfazerExpiradoNaoDisparaOutroComando() {
        carregar(8)
        tecla(KEYCODE_DPAD_CENTER)
        regra.runOnIdle { desfazer.value = TvUndo("app", true) { error("Já expirou") } }
        regra.onNodeWithText("escolha Desfazer", substring = true).assertExists()
        tecla(KEYCODE_DPAD_CENTER, segurar = true)
        repeat(3) { tecla(KEYCODE_DPAD_DOWN) }
        regra.onNodeWithText("Desfazer").assertIsSelected()
        regra.runOnIdle {
            regra.activity.dispatchKeyEvent(KeyEvent(ACTION_DOWN, KEYCODE_DPAD_CENTER))
            desfazer.value = null
        }
        regra.onNodeWithText("Prazo encerrado", substring = true).assertIsSelected()
        regra.runOnIdle { regra.activity.dispatchKeyEvent(KeyEvent(ACTION_UP, KEYCODE_DPAD_CENTER)) }
        regra.onNodeWithContentDescription("Canal 001, App").assertIsSelected()
        assertEquals(0, edicoes)
        assertTrue(abertos.isEmpty() && ocultos.isEmpty())
    }

    @Test fun soltarMenuDepoisDoPrazoNaoAbreAjustes() {
        carregar(8)
        regra.runOnIdle { desfazer.value = TvUndo("app", false) { error("Já expirou") } }
        regra.runOnIdle {
            regra.activity.dispatchKeyEvent(KeyEvent(ACTION_DOWN, KEYCODE_MENU))
            desfazer.value = null
        }
        regra.runOnIdle { regra.activity.dispatchKeyEvent(KeyEvent(ACTION_UP, KEYCODE_MENU)) }
        assertEquals(0, ajustes)
        tecla(KEYCODE_MENU)
        assertEquals(1, ajustes)
    }

    @Test fun esconderUltimoMantemControle() {
        carregar(nomes = listOf("Cinema","Esportes","Música","Vídeos"))
        tecla(KEYCODE_DPAD_CENTER)
        regra.onNodeWithContentDescription("Vídeos, App").assertHasClickAction()
        repeat(3) { tecla(KEYCODE_DPAD_RIGHT) }
        capturar("01-ultimo")
        tecla(KEYCODE_DPAD_CENTER, true)
        repeat(2) { tecla(KEYCODE_DPAD_DOWN) }
        capturar("02-menu")
        tecla(KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Vídeos"), ocultos)
        capturar("03-apos-ocultar")
        tecla(KEYCODE_DPAD_LEFT)
        capturar("04-esquerda")
        tecla(KEYCODE_DPAD_CENTER)
        println("Escondidos $ocultos, após esquerda e OK abriu $abertos")
        assertEquals(listOf("Esportes"), abertos)
    }

    @Test fun reordenarPreservaMesmoItem() {
        carregar(nomes = listOf("Cinema","Esportes","Música","Vídeos"))
        tecla(KEYCODE_DPAD_CENTER)
        tecla(KEYCODE_DPAD_RIGHT)
        regra.runOnIdle {
            lista.value = lista.value.map {
                if (it.label == "Esportes") it.copy(label="Xilofone") else it
            }.sortedBy { it.label }
        }
        capturar("11-renomeado")
        tecla(KEYCODE_DPAD_CENTER)
        println("Depois de renomear Esportes, esperava Xilofone e abriu $abertos")
        assertEquals(listOf("Xilofone"), abertos)
    }

    /** Um controle pode entregar várias repetições na mesma passagem pela fila de eventos. */
    private fun rajada(vararg teclas: Int) {
        regra.runOnIdle {
            for (codigo in teclas) {
                regra.activity.dispatchKeyEvent(KeyEvent(ACTION_DOWN, codigo))
                regra.activity.dispatchKeyEvent(KeyEvent(ACTION_UP, codigo))
            }
        }
        regra.waitForIdle()
    }

    @Test fun rajadaNaGradeAbreUltimoDestinoMesmoAntesDoQuadro() {
        carregar(120)
        tecla(KEYCODE_DPAD_CENTER)
        rajada(*IntArray(8) { KEYCODE_DPAD_DOWN }, KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Canal 049"), abertos)
        regra.onNodeWithContentDescription("Canal 049, App").assertIsSelected()
    }

    @Test fun rajadaNaTelaInicialAcumulaAsSetasAntesDoOk() {
        carregar(12, casa = true)
        rajada(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Canal 003"), abertos)
        regra.onNodeWithContentDescription("Canal 003, App").assertIsSelected().assertIsFocused()
    }

    @Test fun rajadaAoAbrirOIndiceNaoAcionaAppDaGradeCoberta() {
        carregar(120)
        tecla(KEYCODE_DPAD_CENTER)
        rajada(KEYCODE_DPAD_UP, KEYCODE_DPAD_LEFT, KEYCODE_DPAD_CENTER)
        assertTrue(abertos.isEmpty())
        regra.onNodeWithContentDescription("Canal 120, App").assertIsSelected()
    }

    @Test fun listaGrande() {
        carregar(n = 120)
        tecla(KEYCODE_DPAD_CENTER)
        fun quantos() = regra.onAllNodes(hasText("Canal ", substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes().size
        fun acessiveis() = regra.onAllNodes(hasContentDescription("Canal ", substring = true) and hasClickAction())
            .fetchSemanticsNodes().size
        val inicio = quantos()
        // Prefetched rows have images and labels but must not expose out-of-viewport actions.
        assertEquals(24, acessiveis())
        capturar("05-grade-inicio")
        repeat(8) { tecla(KEYCODE_DPAD_DOWN) }
        val meio = quantos()
        assertEquals(30, acessiveis())
        capturar("06-grade-meio")
        tecla(KEYCODE_DPAD_CENTER)
        // The 960 × 540 test viewport has six columns. Keep the visible rows and their neighbours.
        assertEquals(30, inicio)
        assertEquals(42, meio)
        assertEquals(listOf("Canal 049"), abertos)
    }

    @Test fun primeiroQuadroAoVoltarJaMostraOCartaoSelecionado() {
        carregar(120)
        tecla(KEYCODE_DPAD_CENTER)
        regra.mainClock.advanceTimeBy(750)
        regra.mainClock.autoAdvance = false
        try {
            regra.runOnIdle { regra.activity.onBackPressedDispatcher.onBackPressed() }
            // The back dispatcher may finish on a later frame. Inspect the first frame
            // without the catalog, regardless of how long that callback takes.
            val grade = regra.onAllNodesWithContentDescription("Canal 001, App")
            var quadros = 0
            do {
                regra.mainClock.advanceTimeByFrame()
                quadros++
            } while (quadros < 10 && grade.fetchSemanticsNodes().isNotEmpty())
            grade.assertCountEquals(0)
            capturar("tv-primeiro-retorno")
            regra.onNodeWithContentDescription("Todos os apps").assertIsSelected().assertHasClickAction()
        } finally {
            regra.mainClock.autoAdvance = true
        }
        tecla(KEYCODE_DPAD_CENTER)
        regra.onNodeWithContentDescription("Canal 001, App").assertIsSelected()
    }

    @Test fun gradeNaoApareceAtrasDosWidgetsDuranteARolagem() {
        carregar(n = 12, casa = true)
        tecla(KEYCODE_DPAD_DOWN)
        regra.mainClock.advanceTimeBy(800)
        val activity = regra.activity
        fun faixaSuperior(): IntArray = regra.runOnIdle {
            val root = activity.findViewById<View>(android.R.id.content)
            val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            // Capture a stable strip through the translucent market widget, clear of clock digits.
            IntArray(360 * 95).also {
                bitmap.getPixels(it, 0, 360, 290, 125, 360, 95)
                bitmap.recycle()
            }
        }
        val antes = faixaSuperior()
        regra.mainClock.autoAdvance = false
        try {
            for (codigo in listOf(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_UP)) {
                tecla(codigo)
                repeat(10) { passo ->
                    regra.mainClock.advanceTimeBy(48)
                    if (passo == 3) capturar("rolagem-widgets-$codigo")
                    assertArrayEquals("Tecla $codigo, passo $passo", antes, faixaSuperior())
                }
            }
        } finally {
            regra.mainClock.autoAdvance = true
        }
        tecla(KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Canal 006"), abertos)
    }

    @Test fun soONomeEmFocoDeslizaAposUmaPausaETerminaParado() {
        tela.value = tela.value.copy(look = tela.value.look.copy(names = TvNameShow.ALWAYS))
        val nome = "Programação de esportes internacionais"
        val vizinho = "Atividades culturais de toda a região"
        val root = regra.activity.findViewById<View>(android.R.id.content)
        fun faixa(x: Int): IntArray = regra.runOnIdle {
            val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            IntArray(148 * 50).also {
                bitmap.getPixels(it, 0, 148, x, 350, 148, 50)
                bitmap.recycle()
            }
        }
        regra.mainClock.autoAdvance = false
        try {
            carregar(4, nomes = listOf(nome, vizinho), casa = true)
            regra.mainClock.advanceTimeBy(400)
            capturar("tv-nome-inicio")
            regra.onNodeWithContentDescription("$nome, App").assertIsSelected()
            val inicio = faixa(56)
            val aoLado = faixa(230)
            regra.mainClock.advanceTimeBy(600)
            assertArrayEquals(inicio, faixa(56))
            regra.mainClock.advanceTimeBy(2500)
            capturar("tv-nome-meio")
            assertFalse(inicio.contentEquals(faixa(56)))
            assertArrayEquals(aoLado, faixa(230))
            regra.mainClock.advanceTimeBy(16000)
            assertArrayEquals(inicio, faixa(56))
            regra.mainClock.advanceTimeBy(900)
            assertArrayEquals(inicio, faixa(56))
            tecla(KEYCODE_DPAD_RIGHT)
            regra.mainClock.advanceTimeBy(1200)
            val segundo = faixa(230)
            regra.mainClock.advanceTimeBy(2200)
            assertFalse(segundo.contentEquals(faixa(230)))
            tecla(KEYCODE_DPAD_LEFT)
            regra.mainClock.advanceTimeBy(1200)
            assertArrayEquals(aoLado, faixa(230))
        } finally {
            regra.mainClock.autoAdvance = true
        }
        tecla(KEYCODE_DPAD_CENTER)
        assertEquals(listOf(nome), abertos)
    }

    @Test fun estadosVisuais() {
        carregar(nomes=listOf("Cinema em casa", "Rádio", "Meus vídeos", "Jogos"), casa=true)
        capturar("07-inicial")
        regra.runOnIdle {
            val antes = tela.value
            tela.value = antes.copy(look=antes.look.copy(focusRing=0,focusZoom=0,shadow=GlassLevel.OFF,names=TvNameShow.NEVER))
        }
        capturar("08-foco-a")
        tecla(KEYCODE_DPAD_RIGHT)
        capturar("09-foco-b")
        tecla(KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Rádio"),abertos)
        regra.runOnIdle {
            val antes = tela.value
            tela.value = antes.copy(look = TvLook(wallpaper=TvWallpaper.AURORA, names=TvNameShow.ALWAYS))
            lista.value = lista.value.mapIndexed { i,v -> v.copy(label = "Aplicativo número ${i+1} com nome bem longo") }
        }
        capturar("10-nomes-longos")
    }
}

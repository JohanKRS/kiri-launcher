package io.github.johankrs.kiri.review

import android.view.KeyEvent
import androidx.compose.ui.input.key.KeyEvent as ComposeKey
import io.github.johankrs.kiri.ui.tv.TvRest
import io.github.johankrs.kiri.widgets.market.MarketRow
import io.github.johankrs.kiri.widgets.market.Trend
import android.view.KeyEvent.*
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import io.github.johankrs.kiri.core.AppEntry
import io.github.johankrs.kiri.core.look.GlassLevel
import io.github.johankrs.kiri.core.tv.*
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.tv.TvHome
import io.github.johankrs.kiri.ui.tv.TvHomeActions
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
class MaisTvTest {
    @get:Rule val regra = createAndroidComposeRule<ComponentActivity>()
    private val pasta = File(checkNotNull(System.getProperty("kiri.capturas"))).apply { mkdirs() }
    private val lista = mutableStateOf(emptyList<AppEntry>())
    private val tela = mutableStateOf(TvSettings(home = TvHomeItems.EMPTY, widgets = TvWidgets.NONE,
        look = TvLook(wallpaper = TvWallpaper.AURORA)))
    private val abertos = mutableListOf<String>()
    private val ocultos = mutableListOf<String>()
    private val acoes = TvHomeActions(
        launch = { app, _ -> abertos += app.label },
        watch = {false}, openSettings = {}, editHome = {_,_->},
        setBanner = {_,_->}, setAppName = {_,_->}, setInputName = {_,_->},
        hide = { app -> ocultos += app.label; lista.value = lista.value.filter { it.key != app.key } },
        info = {}, store = {}, uninstall = {}, canUninstall = {false}, editWidgets = {}, openWidgetSettings = {}
    )

    private fun capturar(nome: String) {
        regra.waitForIdle()
        File(pasta, "$nome.txt").writeText(regra.onRoot(useUnmergedTree = true).printToString(maxDepth = 20))
        regra.runOnIdle { regra.activity.salvarQuadro(pasta,nome) }
    }


    private val ativa = mutableStateOf(true)
    private val voltarParaCasa = mutableStateOf(0)
    private val precos = mutableStateOf<List<MarketRow>?>(null)
    private fun abrir() {
        val apps = listOf("Cinema","Esportes","Música","Vídeos").mapIndexed { i,nome ->
            AppEntry("app.teste$i","app.teste$i.Tela",nome)
        }
        val itens = apps.map { TvItem.App(it.key) }
        tela.value = tela.value.copy(home=TvHomeItems(itens),widgets=TvWidgets.DEFAULT,
            banners=itens.associate { it.key to TvBanner.Kiri })
        regra.setContent {
            KiriTheme(dark = true) {
                TvHome(apps=apps, inputs=emptyList(), tvAppKeys=emptySet(), tv=tela.value,
                    repository=null, active=ativa.value, homeTick=voltarParaCasa.value, actions=acoes,
                    marketRows={precos.value})
            }
        }
        regra.waitForIdle()
    }

    private fun ok(acao:Int, flags:Int=0) {
        regra.runOnIdle {
            regra.activity.dispatchKeyEvent(KeyEvent(0L,10L,acao,KEYCODE_DPAD_CENTER,0,0,-1,0,flags))
        }
        regra.waitForIdle()
    }

    @Test fun okCanceladoNaoAbreApp() {
        abrir()
        ok(ACTION_DOWN)
        ok(ACTION_UP, FLAG_CANCELED)
        println("OK com FLAG_CANCELED abriu $abertos")
        assertTrue(abertos.isEmpty())
    }

    @Test fun homeCancelaLongo() {
        abrir()
        regra.runOnIdle {
            regra.activity.dispatchKeyEvent(KeyEvent(ACTION_DOWN, KEYCODE_DPAD_CENTER))
            voltarParaCasa.value++
        }
        regra.mainClock.advanceTimeBy(1100)
        regra.waitForIdle()
        capturar("16-home-durante-ok")
        regra.onNodeWithText("Esconder app",useUnmergedTree=true).assertDoesNotExist()
    }

    @Test fun inativarCancelaLongo() {
        abrir()
        regra.runOnIdle {
            regra.activity.dispatchKeyEvent(KeyEvent(ACTION_DOWN, KEYCODE_DPAD_CENTER))
            ativa.value=false
        }
        regra.mainClock.advanceTimeBy(1100)
        regra.runOnIdle { ativa.value=true }
        regra.waitForIdle()
        capturar("17-inativa-durante-ok")
        regra.onNodeWithText("Esconder app",useUnmergedTree=true).assertDoesNotExist()
    }

    @Test fun repousoDeveConsumirASequenciaInteira() {
        val repouso = TvRest()
        repouso.rest()
        fun evento(acao:Int, repeticao:Int=0) = repouso.wake(ComposeKey(KeyEvent(1L,2L,acao,KEYCODE_DPAD_RIGHT,repeticao)))
        val resultado = listOf(evento(ACTION_DOWN), evento(ACTION_DOWN,1), evento(ACTION_DOWN,2), evento(ACTION_UP), evento(ACTION_DOWN))
        println("Repouso, foram consumidos (baixo, 2 repetições, cima, novo baixo) $resultado")
        assertEquals(listOf(true,true,true,true,false),resultado)
    }

    @Test fun mercadoSemConexao() {
        fun falha(simbolo:String, nota:String="Sem conexão") = MarketRow(simbolo, simbolo,"","—", nota, Trend.UNKNOWN, emptyList())
        val falhas = listOf(falha("USD"),falha("PETR4"),falha("VALE3"))
        precos.value = falhas
        abrir()
        capturar("18-sem-rede")
        regra.runOnIdle { precos.value = listOf(MarketRow("USD","Dólar americano","R$","5,28","+0,50%",Trend.UP,emptyList(),currency="USD"),
            falha("PETR4"),falha("VALE3","Não encontrado")) }
        capturar("19-queda-parcial")
        regra.runOnIdle { tela.value = tela.value.copy(widgets=TvWidgets.NONE) }
        capturar("20-sem-relogio")
        val relogios = regra.onAllNodes(hasText(":", substring=true), useUnmergedTree=true).fetchSemanticsNodes()
        assertEquals(1,relogios.size)
    }
}

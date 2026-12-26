package io.github.johankrs.kiri.review

import android.view.KeyEvent
import androidx.compose.ui.graphics.asAndroidBitmap
import android.content.pm.ActivityInfo
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.data.AppRepository
import org.robolectric.Shadows.shadowOf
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

/** Dados locais. TvHome e AppRepository reais. Atividades locais simuladas com a arte vetorial do Kiri. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="pt-rBR-w960dp-h540dp-land-television-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class BordasTest {
    @get:Rule val regra = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val caso = org.junit.rules.TestName()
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


    private val desenhos = listOf(R.drawable.tv_banner_lilac, R.drawable.tv_banner_blue,
        R.drawable.tv_banner_smoke, R.drawable.tv_banner_mist, R.drawable.tv_banner_night, R.drawable.tv_banner_rose)
    private val repositorio by lazy { AppRepository.of(regra.activity) }

    private fun carregar(n: Int, casa:Boolean) {
        val a = regra.activity
        val pm = shadowOf(a.packageManager)
        lista.value = List(n) { i ->
            // The repository is process-scoped. Separate test activities so the large
            // version cached by one test cannot satisfy the smaller requests in another.
            val nome = "${a.packageName}.${caso.methodName}.Canal$i"
            pm.addOrUpdateActivity(ActivityInfo().apply {
                applicationInfo = a.applicationInfo
                packageName = a.packageName
                name = nome
                banner = desenhos[i%desenhos.size]
                exported = true
            })
            AppEntry(a.packageName, nome, "Canal "+(i+1).toString().padStart(3,'0'))
        }
        if (casa) {
            val itens = lista.value.map { TvItem.App(it.key) }
            tela.value = tela.value.copy(home=TvHomeItems(itens),
                look=TvLook(arrangement=TvArrangement.CAROUSEL, bannerSize=5, focusZoom=7, focusRing=6,align=TvAlign.SPREAD,wallpaper=TvWallpaper.AURORA))
        }
        regra.setContent {
            KiriTheme(dark = true) {
                TvHome(apps=lista.value, inputs=emptyList(), tvAppKeys=emptySet(), tv=tela.value,
                    repository=repositorio, active=true, homeTick=0, actions=acoes, marketRows={null})
            }
        }
        regra.waitForIdle()
    }

    private fun entradas(tamanhos: IntRange) = lista.value.mapNotNull { app ->
        repositorio.cachedBanner(app, tamanhos.first)?.takeIf { (it.picture?.width ?: 0) in tamanhos }
    }

    private fun mostrar(tamanhos:IntRange, etapa:String, quantos:Int) {
        val cache = entradas(tamanhos)
        val imagens = cache.mapNotNull { it.picture }
        println("$etapa, nós $quantos, cache acumulado ${cache.size}, com arte ${imagens.size}, pixels ${imagens.sumOf{it.width*it.height}}, larguras ${imagens.map{it.width}.toSet()}")
        assertEquals(cache.size, imagens.size)
    }

    @Test fun carrosselJustificadoRespeitaZoomNasDuasPontas() {
        carregar(4,true)
        val visual=tela.value.look.copy(align=TvAlign.SPREAD, bannerSize=5, focusZoom=7, focusRing=6)
        regra.runOnIdle { tela.value=tela.value.copy(look=visual) }
        regra.waitForIdle()
        regra.waitUntil(timeoutMillis=25000) { entradas(258..310).size>=4 }
        regra.mainClock.advanceTimeBy(1400)
        capturar("27-carrossel-esquerda")
        repeat(4) { tecla(KEYCODE_DPAD_RIGHT) }
        regra.mainClock.advanceTimeBy(1400)
        capturar("28-carrossel-direita")
        fun margem(i:Int):Float {
            val pos=TvArrange.place(5,visual,540f,i,0f)
            val box=pos.boxes[i]
            val fora=box.width*(pos.focusScale-1f)*0.5f
            val livre=minOf(box.left,TvArrange.WIDTH-box.right)-fora
            val sobra=livre-visual.ringWidth*pos.focusScale
            println("Justificado item ${i+1}, arte $livre, incluindo contorno $sobra")
            return sobra
        }
        val limites=listOf(margem(0),margem(4))
        var casos=0
        var fora=0
        // Verifica as duas extremidades em todos os ajustes de tamanho, zoom, linha e distância.
        for (tam in TvLook.SIZES) for (zoom in TvLook.ZOOMS) for (anel in TvLook.RINGS)
            for (gap in TvLook.GAPS) for (i in listOf(0,11)) {
                val aparencia=visual.copy(bannerSize=tam,focusZoom=zoom,focusRing=anel,gap=gap)
                val p=TvArrange.place(12,aparencia,540f,i,0f)
                val b=p.boxes[i]
                val largura=b.width*(p.focusScale-1f)*0.5f+aparencia.ringWidth*p.focusScale
                if (minOf(b.left,TvArrange.WIDTH-b.right) < largura-0.001f) fora++
                casos++
            }
        println("Casos de borda $casos, ultrapassam $fora")
        assertEquals(3920,casos)
        if (limites.all { it >= 0 }) assertEquals(0,fora)
        assertTrue("O contorno não deve ser cortado. Margem restante $limites", limites.all { it >= 0 })
    }
}

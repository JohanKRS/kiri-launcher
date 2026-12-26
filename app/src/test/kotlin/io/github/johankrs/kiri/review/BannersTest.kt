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
class BannersTest {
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
                look=TvLook(arrangement=TvArrangement.CAROUSEL, bannerSize=2, focusZoom=0,wallpaper=TvWallpaper.AURORA))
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

    @Test fun catalogoComImagens() {
        carregar(120,false)
        tecla(KEYCODE_DPAD_CENTER)
        fun quantos() = regra.onAllNodes(hasText("Canal ", substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes().size
        val inicio = quantos()
        regra.waitUntil(timeoutMillis=25000) { entradas(135..139).size >= inicio }
        regra.mainClock.advanceTimeBy(600)
        capturar("12-arte-inicio")
        mostrar(135..139,"abertura",inicio)
        // Guarda a primeira linha após a carga, para distinguir variações do vetor das da grade.
        entradas(135..139).take(6).forEachIndexed { i, arte ->
            val bitmap = checkNotNull(arte.picture).asAndroidBitmap()
            File(pasta,"12-bitmap-$i.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
            }
        }
        repeat(8) { tecla(KEYCODE_DPAD_DOWN) }
        val meio = quantos()
        regra.waitUntil(timeoutMillis=25000) { entradas(135..139).size >= minOf(120, inicio+meio) }
        regra.mainClock.advanceTimeBy(600)
        capturar("13-arte-meio")
        mostrar(135..139,"oito descidas",meio)
        tecla(KEYCODE_DPAD_CENTER)
        println("Seleção $abertos")
        assertEquals(listOf("Canal 049"),abertos)
    }

    @Test fun saltoPedePrimeiroOCartaoDeDestinoEDepoisOsVisiveis() {
        carregar(120, false)
        tecla(KEYCODE_DPAD_CENTER)
        regra.waitUntil(timeoutMillis = 25_000) { entradas(135..139).size >= 30 }
        tecla(KEYCODE_DPAD_UP)
        tecla(KEYCODE_DPAD_LEFT)
        regra.onNodeWithContentDescription("Fim").assertIsFocused()

        val mapa = TvAllPlacement.place(0, 120)
        val topo = mapa.scrollFor(119, 436f)
        val janela = mapa.renderRange(topo, 436f)
        val visiveis = janela.filter { mapa.tiles[it].bottom > topo && mapa.tiles[it].top < topo + 436f }
        // Warm the destination page so LRU access order reflects requests, not thread completion.
        val imagens = kotlinx.coroutines.runBlocking {
            janela.associateWith { repositorio.loadBanner(lista.value[it], 137) }
        }
        val field = AppRepository::class.java.getDeclaredField("banners").apply { isAccessible = true }
        val cache = field.get(repositorio) as android.util.LruCache<*, *>
        tecla(KEYCODE_DPAD_CENTER)
        regra.onNodeWithContentDescription("Canal 120, App").assertIsFocused()
        val ordem = cache.snapshot().values.mapNotNull { arte -> imagens.entries.firstOrNull { it.value === arte }?.key }
        println("Pedidos no salto para o fim = $ordem")
        assertEquals(janela.toSet(), ordem.toSet())
        assertEquals(119, ordem.first())
        assertEquals(visiveis.toSet(), ordem.take(visiveis.size).toSet())
        tecla(KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Canal 120"), abertos)
    }

    @Test fun arteMaiorDaTelaInicialServeParaAGradeSemNovoBitmap() {
        carregar(4, true)
        regra.waitUntil(timeoutMillis = 25_000) { lista.value.all { repositorio.cachedBanner(it, 171)?.picture != null } }
        val app = lista.value.first()
        val artes = lista.value.map { checkNotNull(repositorio.cachedBanner(it, 171)) }
        val inicial = artes.first()
        repeat(4) { tecla(KEYCODE_DPAD_RIGHT) }
        tecla(KEYCODE_DPAD_CENTER)
        regra.onNodeWithContentDescription("Canal 001, App").assertIsSelected()
        lista.value.forEachIndexed { i, canal -> assertSame(artes[i], repositorio.cachedBanner(canal, 137)) }
        capturar("grade-arte-reutilizada")
        // The smaller grid entry is ready immediately. It must never be enlarged for more zoom.
        assertSame(inicial, repositorio.cachedBanner(app, 137))
        assertSame(inicial, kotlinx.coroutines.runBlocking { repositorio.loadBanner(app, 137) })
        assertNull(repositorio.cachedBanner(app, 198))
        val maior = kotlinx.coroutines.runBlocking { repositorio.loadBanner(app, 198) }
        assertEquals(198, checkNotNull(maior.picture).width)
        assertSame(maior, repositorio.cachedBanner(app, 137))
        assertSame(maior, repositorio.cachedBanner(app, 171))
        assertNotSame(maior, repositorio.cachedBanner(lista.value[1], 137))
    }

    @Test fun mudarOFocoNaMesmaLinhaNaoPrecisaConsultarOCache() {
        carregar(12, false)
        tecla(KEYCODE_DPAD_CENTER)
        regra.waitUntil(timeoutMillis = 25_000) { entradas(135..139).size >= 12 }
        regra.mainClock.advanceTimeBy(600)
        regra.waitForIdle()

        // Inspect platform counters only in this test. No per-frame logging in the app.
        val field = AppRepository::class.java.getDeclaredField("banners").apply { isAccessible = true }
        val cache = field.get(repositorio) as android.util.LruCache<*, *>
        val antes = cache.hitCount() + cache.missCount()
        repeat(4) { tecla(KEYCODE_DPAD_RIGHT) }
        val consultas = cache.hitCount() + cache.missCount() - antes
        tecla(KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Canal 005"), abertos)
        assertEquals("Consultas para 4 movimentos sem mudar o conjunto de cartões", 0, consultas)
    }

    @Test fun carrosselCom120FavoritosMontaApenasOsProximos() {
        carregar(120, true)
        val faixa = 170..173
        regra.waitUntil(timeoutMillis = 25000) { entradas(faixa).size >= 4 }
        regra.waitForIdle()
        assertTrue(entradas(faixa).size in 4..12)
        repeat(14) { tecla(KEYCODE_DPAD_RIGHT) }
        regra.mainClock.advanceTimeBy(1000)
        val destino = lista.value[14]
        regra.waitUntil(timeoutMillis = 25000) { faixa.any { repositorio.cachedBanner(destino, it) != null } }
        assertTrue(entradas(faixa).size < 32)
        capturar("carrossel-120")
        tecla(KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Canal 015"), abertos)
    }

    @Test fun atualizarSomenteArteRecarregaCartaoVisivel() {
        carregar(1, true)
        val app = lista.value.first()
        val tamanhos = 170..173
        regra.waitUntil(timeoutMillis = 25000) { entradas(tamanhos).isNotEmpty() }
        val antes = checkNotNull(entradas(tamanhos).first().picture).asAndroidBitmap()
        val outro = repositorio.revision("nao.alterado")
        regra.runOnIdle {
            val a = regra.activity
            shadowOf(a.packageManager).addOrUpdateActivity(ActivityInfo().apply {
                applicationInfo = a.applicationInfo
                packageName = app.packageName
                name = app.activityName
                banner = R.drawable.tv_banner_rose
                exported = true
            })
            repositorio.invalidatePackage(app.packageName)
        }
        // Let the package event reach Compose and restart the artwork request before polling the IO cache.
        regra.waitForIdle()
        assertEquals(1, repositorio.revision(app.packageName))
        regra.waitUntil(timeoutMillis = 25000) { entradas(tamanhos).isNotEmpty() }
        val depois = checkNotNull(entradas(tamanhos).first().picture).asAndroidBitmap()
        assertFalse(antes.sameAs(depois))
        assertEquals(outro, repositorio.revision("nao.alterado"))
    }

    @Test fun zoomDoCarrosselPedeImagemMaior() {
        carregar(4,true)
        regra.waitUntil(timeoutMillis=25000) { entradas(170..173).size >= 4 }
        regra.mainClock.advanceTimeBy(600)
        assertTrue(lista.value.all { repositorio.cachedBanner(it, 171)?.picture != null })
        mostrar(170..173,"zoom 0",4)
        capturar("14-zoom-0")
        regra.runOnIdle { tela.value = tela.value.copy(look = tela.value.look.copy(focusZoom=7)) }
        regra.waitForIdle()
        val largura = TvArrange.place(5,tela.value.look,540f,0,0f,withWidgets=false).let { it.focusScale*it.bannerWidth }
        val minimo = kotlin.math.ceil(largura).toInt()
        regra.waitUntil(timeoutMillis = 25_000) { entradas(minimo..minimo+2).size >= 4 }
        regra.mainClock.advanceTimeBy(1000)
        mostrar(170..203,"zoom 7, mínimo $minimo",4)
        capturar("15-zoom-7")
        assertEquals(198, minimo)
        assertTrue("Faltou um banner de $minimo px no zoom 7", lista.value.all {
            repositorio.cachedBanner(it, minimo)?.picture != null
        })
    }
}

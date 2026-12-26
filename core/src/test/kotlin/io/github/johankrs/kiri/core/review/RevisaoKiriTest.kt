package io.github.johankrs.kiri.core.review

import io.github.johankrs.kiri.core.AppNames
import io.github.johankrs.kiri.core.FormFactor
import io.github.johankrs.kiri.core.HiddenApps
import io.github.johankrs.kiri.core.backup.*
import io.github.johankrs.kiri.core.layout.*
import io.github.johankrs.kiri.core.tv.*
import kotlin.test.*

/** Testes de contrato para Kiri 0.8.0. Usam somente dados fictícios. */
class RevisaoKiriTest {
    private val a = "br.exemplo.filmes/Tela"
    private val b = "br.exemplo.musica/Tela"
    private val entrada = TvItem.Input("hdmi1")
    private val inicial = TvHomeItems(listOf(entrada, TvItem.App(a), TvItem.App(b)))
    private val tv = mapOf(TvHomeItems.KEY to StoredValue.Text(TvHomeItems.encode(inicial)))
    private val celular = "home.phone.portrait.layout"
    private val pagina = HomeLayout().add(ItemContent.App(a), GridSize(4, 5))
    private val dadosCelular = mapOf(celular to StoredValue.Text(HomeLayoutCodec.encode(pagina)))

    @Test fun restaurarOcultosDeveRemoverDaTVComoAoEsconderPeloMenu() {
        val ocultos = mapOf(HiddenApps.storageKey(a) to StoredValue.Flag(true))
        val novo = BackupPlan.restore(tv, ocultos, setOf(BackupPart.HIDDEN))
        val salvo = TvHomeItems.decode((novo.getValue(TvHomeItems.KEY) as StoredValue.Text).value)
        assertEquals(inicial.without(TvItem.App(a)), salvo)
    }

    @Test fun restaurarTelaNaoDeveRecolocarOcultoNaListaPersistidaDaTV() {
        val ocultos = mapOf(HiddenApps.storageKey(a) to StoredValue.Flag(true))
        val novo = BackupPlan.restore(ocultos, tv, setOf(BackupPart.HOME))
        val salvo = TvHomeItems.decode((novo.getValue(TvHomeItems.KEY) as StoredValue.Text).value)
        assertEquals(inicial.without(TvItem.App(a)), salvo)
    }

    @Test fun restaurarTVComWidgetsPadraoDeveDesfazerRemocaoDosWidgets() {
        // Uma TV sem personalizar os widgets guarda os itens, mas não grava tv.home.widgets.
        val semWidgets = tv + (TvWidgets.KEY to StoredValue.Text(TvWidgets.encode(TvWidgets.NONE)))
        val novo = BackupPlan.restore(semWidgets, tv, setOf(BackupPart.HOME))
        val widgets = TvWidgets.decode((novo[TvWidgets.KEY] as? StoredValue.Text)?.value)
        assertEquals(TvWidgets.DEFAULT, widgets)
    }

    @Test fun resumoDaTVDevePermitirApontarAplicativosAusentes() {
        assertEquals(listOf(a, b), BackupSummary.appsOnHome(tv, FormFactor.TV))
    }

    @Test fun resumoDaTVDeveDistinguirAplicativosDeEntradas() {
        val resumo = BackupSummary.of(tv, emptyMap(), FormFactor.TV)
        assertEquals(2, resumo.home?.apps)
    }

    @Test fun nomeTruncadoDeveContinuarValidoEmUTF8() {
        val nome = AppNames.clean("A".repeat(AppNames.MAX_LENGTH - 1) + "🎮", "Jogos")!!
        assertTrue(nome.toByteArray(Charsets.UTF_8).toString(Charsets.UTF_8) == nome,
            "Última unidade UTF-16 isolada U+" + nome.last().code.toString(16))
    }

    @Test fun controleRestaurarOcultosJaFuncionaNoCelular() {
        val ocultos = mapOf(HiddenApps.storageKey(a) to StoredValue.Flag(true))
        val novo = BackupPlan.restore(dadosCelular, ocultos, setOf(BackupPart.HIDDEN))
        val salvo = HomeLayoutCodec.decode((novo.getValue(celular) as StoredValue.Text).value)!!
        assertFalse(salvo.contains(ItemContent.App(a)))
    }

    @Test fun controleRestaurarCelularNaoDeveApagarATV() {
        val novo = BackupPlan.restore(tv, dadosCelular, setOf(BackupPart.HOME))
        assertEquals(tv[TvHomeItems.KEY], novo[TvHomeItems.KEY])
    }

    @Test fun controleTrocaManualDeNomeComEmojiCurto() {
        assertEquals("Jogos 🎮", AppNames.clean(" Jogos 🎮 ", "Jogos"))
    }
}

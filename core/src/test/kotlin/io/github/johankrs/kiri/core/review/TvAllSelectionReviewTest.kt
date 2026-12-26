package io.github.johankrs.kiri.core.review

import io.github.johankrs.kiri.core.tv.*
import kotlin.test.*

/** Regressões da proposta de foco e janela para Todos os apps. */
class TvAllSelectionReviewTest {
    private val ultima = TvAllSelection("app:C", 2)
    private val itens = listOf("app:A", "app:B", "app:C")

    @Test fun esconderUltimoEscolheVizinhoValido() {
        assertEquals(TvAllSelection("app:B", 1), ultima.resolved(itens.dropLast(1)))
    }

    @Test fun aoRenomearOuInserirUmaEntradaSegueAChave() {
        assertEquals(TvAllSelection("app:C", 0), ultima.resolved(itens.reversed()))
        assertEquals(TvAllSelection("app:C", 3), ultima.resolved(listOf("input:HDMI") + itens))
    }

    @Test fun zerarEDepoisRepopular() {
        val vazia = ultima.resolved(emptyList())
        assertNull(vazia.key)
        assertEquals(TvAllSelection("app:A", 0), vazia.resolved(itens))
    }

    @Test fun nenhumBuracoNaJanelaDeRolagem() {
        var total = 0
        for (inputs in listOf(0, 1, 6, 8, 12)) for (apps in listOf(0, 1, 6, 7, 12, 120, 240)) {
            val p = TvAllPlacement.place(inputs, apps)
            if (p.tiles.isEmpty()) {
                assertTrue(p.renderRange(0f, 436f).isEmpty())
                continue
            }
            // Passo geométrico medido na primeira seção dos aplicativos.
            val regua = TvAllPlacement.place(0,7).tiles
            val passo = regua[6].top - regua[0].top
            for (room in listOf(242f, 436f, 626f)) {
                for (i in -2..102) {
                    val scroll = i * p.height / 100f
                    val esperado = p.tiles.indices.filter {
                        p.tiles[it].bottom > scroll - passo && p.tiles[it].top < scroll + room + passo
                    }
                    assertEquals(esperado, p.renderRange(scroll,room).toList(),
                        "inputs=$inputs apps=$apps room=$room y=$scroll")
                    total++
                }
            }
        }
        println("Janelas intermediárias verificadas = $total")
    }

    @Test fun focoVisivelEmTodosOsDestinos() {
        for (inputs in listOf(0, 4, 9)) for (apps in listOf(1, 12, 120, 240)) {
            val p = TvAllPlacement.place(inputs, apps)
            for (i in p.tiles.indices) {
                assertTrue(i in p.renderRange(p.scrollFor(i, 436f),436f))
            }
        }
    }

    @Test fun quantidadeDeItensNaJanelaCom120Apps() {
        val p = TvAllPlacement.place(0,120)
        val contagens = p.tiles.indices.map { p.renderRange(p.scrollFor(it,436f),436f).count() }
        assertEquals(30, contagens.min())
        assertEquals(42, contagens.max())
    }
}

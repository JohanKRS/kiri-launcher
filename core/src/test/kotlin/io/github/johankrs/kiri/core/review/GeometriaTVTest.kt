package io.github.johankrs.kiri.core.review

import io.github.johankrs.kiri.core.tv.*
import kotlin.math.*
import kotlin.test.*

/** Mede cardinalidade e geometria. Não mede FPS, memória alocada nem tempo de GPU. */
class GeometriaTVTest {
    @Test fun janelaDeComposicao() {
        val altura = TvArrange.HEIGHT - 104f // ALL_TOP, em TvHome.kt
        for (n in listOf(12, 36, 60, 120, 240)) {
            val grade = TvAllPlacement.place(0, n)
            val passo = grade.tiles[6].top - grade.tiles[0].top
            val visiveis = mutableListOf<Int>()
            val comMargem = mutableListOf<Int>()
            for (foco in grade.tiles.indices) {
                val y = grade.scrollFor(foco, altura)
                fun janela(extra: Float) = grade.tiles.count { it.bottom > y - extra && it.top < y + altura + extra }
                visiveis += janela(0f)
                comMargem += janela(passo)
                assertEquals(janela(passo), grade.renderRange(y, altura).count())
                assertTrue(grade.tiles[foco].top >= y && grade.tiles[foco].bottom <= y + altura)
            }
            println("apps=$n, visiveis=${visiveis.min()}..${visiveis.max()}, com_1_linha=${comMargem.min()}..${comMargem.max()}")
        }
    }

    @Test fun resolucaoDosBanners() {
        val largura = 1920f / TvArrange.WIDTH
        for (tipo in TvArrangement.entries) for (zoom in TvLook.ZOOMS) {
            val look = TvLook(arrangement=tipo, focusZoom=zoom)
            val p = TvArrange.place(24, look, TvArrange.HEIGHT, 0, 0f, true)
            val w = largura * p.bannerWidth
            val solicitada = TvArrange.bannerPixels(w, p.focusScale)
            assertTrue(solicitada >= ceil(w * p.focusScale).toInt(), "$tipo zoom=$zoom")
            assertTrue(solicitada >= (w.toInt() * 1.16f).toInt())
        }
    }
}

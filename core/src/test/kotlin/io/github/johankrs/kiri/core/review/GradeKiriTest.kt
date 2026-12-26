package io.github.johankrs.kiri.core.review

import io.github.johankrs.kiri.core.layout.*
import io.github.johankrs.kiri.core.tv.*
import kotlin.random.Random
import kotlin.test.*

/** Amostra determinística para encontrar problemas ao mover, redimensionar e trocar a grade. */
class GradeKiriTest {
    @Test fun gradesDoCelularETablet() {
        val random = Random(26_12_2026)
        repeat(60) { caso ->
            var grade = GridSize(5, 7)
            var tela = HomeLayout(grid=grade)
            repeat(24) { i ->
                tela = if (i % 8 == 0) tela.add(ItemContent.Widget("exemplo$i"), grade, CellSpan(2, 2))
                else tela.add(ItemContent.App("app$i/Tela"), grade)
            }
            val conteudo = tela.items.associate { it.id to it.content }
            repeat(100) { passo ->
                val item = tela.items.random(random)
                val destino = CellPosition(random.nextInt(tela.pageCount),random.nextInt(grade.columns),random.nextInt(grade.rows))
                tela = when (random.nextInt(6)) {
                    0 -> {
                        grade = GridSize(random.nextInt(2,10), random.nextInt(2,10))
                        tela.fitTo(grade)
                    }
                    1 -> tela.resize(tela.items.first { it.content is ItemContent.Widget }.id,
                        CellSpan(random.nextInt(1,6), random.nextInt(1,6)), grade)
                    2 -> tela.movePage(random.nextInt(tela.pageCount),random.nextInt(tela.pageCount))
                    3 -> tela.withMainPage(random.nextInt(tela.pageCount))
                    else -> tela.move(item.id, destino, grade)
                }
                val contexto = "caso=$caso passo=$passo grade=$grade"
                assertEquals(conteudo, tela.items.associate { it.id to it.content }, contexto)
                assertEquals(conteudo.size,tela.items.size,contexto)
                assertTrue(tela.items.all { tela.isFree(it.position,it.span,grade,it.id) },contexto)
                assertTrue(tela.startPage in 0 until tela.pageCount,contexto)
                val decodificada = HomeLayoutCodec.decode(HomeLayoutCodec.encode(tela))!!
                assertEquals(tela,decodificada,contexto)
                assertEquals(tela.grid,decodificada.grid,contexto)
            }
        }
    }

    @Test fun controlePercorreTVComSetas() {
        val tamanhos = listOf(1,2,5,7,12,13,31,60)
        for (tipo in TvArrangement.entries) for (alinha in TvAlign.entries) for (n in tamanhos)
            for (tam in TvLook.SIZES) for (gap in TvLook.GAPS) for (widgets in listOf(false,true)) {
                val look = TvLook(arrangement=tipo,align=alinha,bannerSize=tam,gap=gap)
                val fila = ArrayDeque<Int>().apply { add(0) }
                val vistos = mutableSetOf<Int>()
                while (fila.isNotEmpty()) {
                    val i = fila.removeFirst()
                    if (!vistos.add(i)) continue
                    val p = TvArrange.place(n,look,TvArrange.HEIGHT,i,0f,widgets)
                    val de = p.boxes[i]
                    assertTrue(de.left >= -0.01f && de.right <= TvArrange.WIDTH+0.01f &&
                        de.top >= p.shownFrom && de.bottom <= TvArrange.HEIGHT)
                    for (dir in TvDirection.entries) {
                        val proximo = TvFocus.nearest(de,p.boxes,dir,sameRow=true)
                        if (proximo>=0 && proximo !in vistos) fila.add(proximo)
                    }
                }
                assertEquals(n,vistos.size,"$tipo $alinha $n $tam $gap $widgets")
            }
    }
}

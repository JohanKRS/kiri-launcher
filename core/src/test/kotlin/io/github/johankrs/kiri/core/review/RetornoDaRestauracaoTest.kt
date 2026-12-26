package io.github.johankrs.kiri.core.review

import io.github.johankrs.kiri.core.backup.*
import io.github.johankrs.kiri.core.layout.*
import io.github.johankrs.kiri.core.tv.*
import kotlin.test.*

/**
 * Controles do modelo, sem Android ou I/O. O comportamento abaixo está correto para mesclar
 * dispositivos. A v0.8.0 reaplica a mesma regra em Desfazer, o que deixa chaves importadas.
 */
class RetornoDaRestauracaoTest {
    @Test fun guardarUmPerfilAusenteEImportanteNaMesclagemMasAfetaDesfazer() {
        val grid = HomeLayout().add(ItemContent.App("br.filmes/A"), GridSize(4,5))
        val deFora = mapOf(
            "home.phone.portrait.layout" to StoredValue.Text(HomeLayoutCodec.encode(grid)),
            TvHomeItems.KEY to StoredValue.Text("app:br.filmes/A")
        )
        val original = emptyMap<String, StoredValue>()
        val atual = BackupPlan.restore(original, deFora, setOf(BackupPart.HOME))
        val partes = BackupPart.entries.toSet() - BackupPart.WALLPAPER
        val mesclado = BackupPlan.restore(atual, original, partes)
        println("Início = ${original.keys}, depois de importar = ${atual.keys}, ao mesclar o estado anterior = ${mesclado.keys}")
        assertEquals(deFora, mesclado)
    }

    @Test fun mapaVazioApagaMercadoEnquantoAusenciaDeTrocaDeChavesAsPreserva() {
        val sintetico = mapOf("key.exemplo" to StoredValue.Text("ficticio"), "lista" to StoredValue.Text("USD"))
        val retorno = BackupPlan.restoreMarket(sintetico, emptyMap(), emptyMap())
        assertTrue(retorno.isEmpty())
        assertEquals(setOf("key.exemplo"), BackupPlan.restoreMarket(sintetico, emptyMap(), null).keys)
    }
}

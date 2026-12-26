package io.github.johankrs.kiri.widgets.market

import io.github.johankrs.kiri.market.*
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import kotlin.test.*

/** Exercita o controlador compilado do app, sem rede, chaves, Android ou cotações reais. */
class MercadoComFontesLocaisTest {
    private val usd = Instrument(Market.FX, "USD")
    private val eur = Instrument(Market.FX, "EUR")
    private val a = Fonte("testeA")
    private val b = Fonte("testeB")
    private val controller = MarketController(MarketRepository(complete = { listOf(a, b) }))

    private class Fonte(override val key: String) : CompleteSource {
        val chamadas = AtomicInteger()
        var falhar: Set<Instrument> = emptySet()
        override fun name(locale: Locale) = key
        override fun note(locale: Locale) = key
        override fun quote(instrument: Instrument): QuoteResult {
            chamadas.incrementAndGet()
            if (instrument in falhar) return QuoteResult.Failed(instrument, FailReason.NETWORK)
            val valor = if (key == "testeA") 5.0 else 6.0
            return QuoteResult.Ok(Quote(instrument, null, valor, null, "BRL", 1L))
        }
        override fun series(instrument: Instrument, range: ChartRange) = SeriesResult.Failed(FailReason.NETWORK)
    }

    private suspend fun atualizar(fonte: Fonte, vararg itens: Instrument) {
        controller.refresh(itens.toList(), MarketSource(fonte.key), ApiKeys(), 30)
    }

    @Test fun removerEuroRetiraTaxaDoConversor() = runBlocking {
        atualizar(a, usd, eur)
        atualizar(a, usd)
        val moedas = CurrencyRates.from(controller.quotes.value).codes
        println("Lista visível USD, conversor $moedas")
        assertEquals(listOf("BRL","USD"), moedas)
    }

    @Test fun fonteNovaIndisponivelNaoDeveHerdarPrecoDaAnterior() = runBlocking {
        atualizar(a, usd)
        b.falhar = setOf(usd)
        atualizar(b, usd)
        val taxa = CurrencyRates.from(controller.quotes.value).convert(1.0, "USD", "BRL")
        println("Fonte A 5,00, B sem resposta, valor do conversor $taxa")
        assertNull(taxa)
    }

    @Test fun listaVaziaInvalidaUltimaAtualizacao() = runBlocking {
        atualizar(a, usd)
        atualizar(a)
        assertNull(controller.updatedAt.value)
    }

    @Test fun controleMantemIntervaloSemChamadaDuplicada() = runBlocking {
        atualizar(a, usd, eur)
        atualizar(a, usd, eur)
        assertEquals(2, a.chamadas.get())
    }

    @Test fun controleUsaValorDaFonteNovaQuandoEstaResponde() = runBlocking {
        atualizar(a, usd)
        atualizar(b, usd)
        assertEquals(6.0, CurrencyRates.from(controller.quotes.value).convert(1.0, "USD", "BRL"))
    }
}

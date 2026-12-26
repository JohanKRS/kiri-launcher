package io.github.johankrs.kiri.widgets.market

import io.github.johankrs.kiri.market.*
import java.util.Locale
import kotlinx.coroutines.runBlocking
import kotlin.test.*

class MercadoParcialTest {
    private val dolar = Instrument(Market.FX, "USD")
    private val euro = Instrument(Market.FX, "EUR")
    private var falha = false
    private val fonte = object : CompleteSource {
        override val key = "local"
        override fun name(locale: Locale) = key
        override fun note(locale: Locale) = key
        override fun quote(instrument: Instrument): QuoteResult {
            if (falha && instrument == dolar) return QuoteResult.Failed(instrument, FailReason.NETWORK)
            return QuoteResult.Ok(Quote(instrument, null, 5.0, null, "BRL", 1L))
        }
        override fun series(instrument: Instrument, range: ChartRange) = SeriesResult.Failed(FailReason.NETWORK)
    }
    private val controle = MarketController(MarketRepository(complete = { listOf(fonte) }))
    // Intervalo zero somente no teste para simular duas atualizações vencidas sem esperar 30 min.
    private suspend fun rodada(vararg lista: Instrument) =
        controle.refresh(lista.toList(), MarketSource(fonte.key), ApiKeys(), 0)

    @Test fun erroPassageiroPreservaMesmoPrecoMasAvisa() = runBlocking {
        rodada(dolar,euro)
        falha = true
        rodada(dolar,euro)
        assertTrue(controle.hasFailures.value)
        assertEquals(5.0, CurrencyRates.from(controle.quotes.value).convert(1.0,"USD","BRL"))
        falha = false
        rodada(dolar,euro)
        assertFalse(controle.hasFailures.value)
    }
    @Test fun aoRetirarOItemComErroOIndicadorSome() = runBlocking {
        falha = true
        rodada(dolar,euro)
        assertTrue(controle.hasFailures.value)
        rodada(euro)
        assertFalse(controle.hasFailures.value)
        assertEquals(listOf("BRL","EUR"), CurrencyRates.from(controle.quotes.value).codes)
    }
}

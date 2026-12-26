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
    private var hora = 1000L
    private val controle = MarketController(MarketRepository(complete = { listOf(fonte) })) { hora }
    // Intervalo zero somente no teste para simular duas atualizações vencidas sem esperar 30 min.
    private suspend fun rodada(vararg lista: Instrument) =
        controle.refresh(lista.toList(), MarketSource(fonte.key), ApiKeys(), 0)

    @Test fun erroPassageiroPreservaMesmoPrecoMasAvisa() = runBlocking {
        rodada(dolar,euro)
        hora = 9000L
        falha = true
        rodada(dolar,euro)
        assertTrue(controle.hasFailures.value)
        val antigo = controle.quotes.value.getValue(dolar) as QuoteResult.Ok
        val novo = controle.quotes.value.getValue(euro) as QuoteResult.Ok
        assertTrue(antigo.retained)
        assertFalse(novo.retained)
        assertEquals(1000L, antigo.receivedAt)
        assertEquals(9000L, novo.receivedAt)
        assertEquals(fonte.key, antigo.provider)
        assertEquals(5.0, CurrencyRates.from(controle.quotes.value).convert(1.0,"USD","BRL"))
        falha = false
        hora = 12000L
        rodada(dolar,euro)
        assertFalse(controle.hasFailures.value)
        val atual = controle.quotes.value.getValue(dolar) as QuoteResult.Ok
        assertFalse(atual.retained)
        assertEquals(12000L, atual.receivedAt)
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

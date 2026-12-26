package io.github.johankrs.kiri.core.review

import io.github.johankrs.kiri.market.ConverterAmount
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class ValoresDeMercadoTest {
    private fun lido(valor: String, idioma: String) =
        ConverterAmount.parse(ConverterAmount.clean(valor, Locale.forLanguageTag(idioma)))

    @Test fun colarValorBrasileiroAgrupado() {
        assertEquals(1234.56, lido("R$ 1.234,56", "pt-BR"))
    }

    @Test fun colarValorAmericanoAgrupado() {
        assertEquals(1234.56, lido("1,234.56", "en-US"))
    }

    @Test fun controleEntradaSimples() {
        assertEquals(1234.56, lido("1234,56", "pt-BR"))
        assertEquals(1234.56, lido("1234.56", "pt-BR"))
        assertEquals(0.5, lido(",5", "pt-BR"))
    }
}

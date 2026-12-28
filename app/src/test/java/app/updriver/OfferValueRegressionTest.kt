package app.updriver

import app.updriver.core.OfferRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class OfferValueRegressionTest {
    private fun lines(texts: List<String>) =
        texts.mapIndexed { i, t -> OfferRules.OcrLine(t, 0, i * 40, 1000, i * 40 + 30) }

    // OCR engoliu o decimal da tarifa ("17,61" vira "1761"): o R$/km estimado da tela denuncia.
    @Test
    fun swallowedFareDecimalIsRecovered() {
        val d = OfferRules.parseOcr(
            lines(
                listOf(
                    "2 UberX", "R$ 1761", "Est. de R$1,42/km", "4,94 (242)",
                    "7 min (3.6 km)", "Rua das Pitangueiras, Vila Vianelo, Jundiaí",
                    "11 minutos (8.8 km)", "Rua da Mina, 14, Jardim Tamoio, Várzea Paulista",
                    "Tenho interesse", "X"
                )
            ),
            "Uber"
        )
        assertNotNull(d)
        d!!
        assertEquals(17.61, d.value, 1e-9)
        assertEquals(3.6, d.kmPickup, 1e-9)
        assertEquals(8.8, d.kmTrip, 1e-9)
        assertEquals(1.42, d.estPerKm!!, 1e-9)
    }

    // Duas leituras da mesma oferta com tarifas diferentes: fica a que bate com a estimativa.
    @Test
    fun bestOfPrefersEstConsistentFrame() {
        val stages = listOf(
            "4 min (3.7 km)", "Rua Florentino Martins, Várzea Paulista, Várzea Paulista",
            "43 minutos (34.5 km)", "Avenida Comend. Gumercindo Barranqueiros, 60, Jundiaí"
        )
        val bad = OfferRules.parseOcr(lines(listOf("2 UberX", "R$ 250", "Est. de R$1,56/km") + stages), "Uber")
        val good = OfferRules.parseOcr(lines(listOf("2 UberX", "R$ 59,86", "Est. de R$1,56/km") + stages), "Uber")
        assertNotNull(bad)
        assertNotNull(good)
        val best = OfferRules.bestOf(listOf(bad!!, good!!))
        assertNotNull(best)
        assertEquals(59.86, best!!.value, 1e-9)
    }

    // Sem estimativa na tela o valor não é mexido: melhor manter a leitura do que inventar.
    @Test
    fun fareUntouchedWithoutEstimate() {
        val d = OfferRules.parseOcr(
            lines(
                listOf(
                    "2 UberX", "R$ 1761",
                    "7 min (3.6 km)", "Rua das Pitangueiras, Vila Vianelo, Jundiaí",
                    "11 minutos (8.8 km)", "Rua da Mina, 14, Jardim Tamoio, Várzea Paulista",
                    "Tenho interesse", "X"
                )
            ),
            "Uber"
        )
        assertNotNull(d)
        assertEquals(1761.0, d!!.value, 1e-9)
    }
}
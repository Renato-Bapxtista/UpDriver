package app.updriver

import app.updriver.core.OfferRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelaxedGeometryTest {
    @Test
    fun relaxedWindowRecoversAddressFarBelowStage() {
        fun line(t: String, top: Int) = OfferRules.OcrLine(t, 0, top, 1000, top + 30)
        val lines = listOf(
            line("R$ 20,00", 0),
            line("Est. de R$2,00/km", 40),
            line("10 min (5.0 km)", 100),
            line("+15% de ganhos Uber Pro", 140),
            line("Rua Alpha, 100, Centro", 300),
            line("10 min (5.0 km)", 360),
            line("Rua Beta, 200, Jardim", 560)
        )
        val d = OfferRules.parseOcr(lines, "Uber")
        assertNotNull(d)
        assertEquals(20.0, d!!.value, 1e-9)
        assertEquals("Rua Alpha, 100, Centro", d.origin)
        assertEquals("Rua Beta, 200, Jardim", d.destination)
    }

    @Test
    fun chromeAndButtonsAreNeverAddresses() {
        assertTrue(OfferRules.addressScore("Tenho interesse") < 0)
        assertTrue(OfferRules.addressScore("+15% de ganhos Uber Pro") < 0)
        assertTrue(OfferRules.addressScore("A Viagem longa (mais de 30 min)") < 0)
        assertTrue(OfferRules.addressScore(") Destino extra") < 0)
        assertTrue(OfferRules.addressScore("Rua Manduri, 187, Várzea Paulista") > 0)
    }
}
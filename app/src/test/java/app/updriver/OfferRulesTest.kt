package app.updriver

import app.updriver.core.OfferRules
import app.updriver.core.RideRules
import app.updriver.data.Offer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfferRulesTest {
    @Test
    fun parsesUberOfferScreen() {
        val d = OfferRules.parse(OfferRules.SAMPLE_UBER_TEXTS, "Uber")!!
        assertEquals(15.06, d.value, 1e-9)
        assertEquals(7.8, d.kmPickup, 1e-9)
        assertEquals(2.9, d.kmTrip, 1e-9)
        assertEquals(8, d.minPickup)
        assertEquals(7, d.minTrip)
        assertEquals("Av. Alfried Krupp, Jardim Europa, Campo Limpo Paulista", d.origin)
        assertEquals("Rua Diamante, 270, Campo Limpo Paulista, Campo Limpo Paulista", d.destination)
        assertEquals(4.96, d.rating!!, 1e-9)
    }

    @Test
    fun perKmEstimateIsNotTheFare() {
        val texts = listOf("Est. de R$1,41/km", "R$ 24,73", "8 min (7.8 km)", "Origem X", "7 min (2.9 km)", "Destino Y")
        assertEquals(24.73, OfferRules.parse(texts, "Uber")!!.value, 1e-9)
    }

    @Test
    fun thousandsSeparatorAndComma() {
        val texts = listOf("R$ 1.234,56", "8 min (7.8 km)", "Origem X", "7 min (2.9 km)", "Destino Y")
        assertEquals(1234.56, OfferRules.parse(texts, "99")!!.value, 1e-9)
    }

    @Test
    fun reverseStageLayoutKmBeforeMin() {
        val texts = listOf("R$ 15,06", "7.8 km · 8 min", "Origem X", "2.9 km · 7 min", "Destino Y")
        val d = OfferRules.parse(texts, "99")!!
        assertEquals(8, d.minPickup)
        assertEquals(7.8, d.kmPickup, 1e-9)
        assertEquals(7, d.minTrip)
        assertEquals(2.9, d.kmTrip, 1e-9)
    }

    @Test
    fun requiresFareAndTwoStages() {
        assertNull(OfferRules.parse(listOf("8 min (7.8 km)", "Origem X", "7 min (2.9 km)", "Destino Y"), "Uber"))
        assertNull(OfferRules.parse(listOf("R$ 15,06", "8 min (7.8 km)", "Origem X"), "Uber"))
        assertNull(OfferRules.parse(listOf("R$ 15,06", "8 min (7.8 km)", "Aceitar", "7 min (2.9 km)", "Destino Y"), "Uber"))
    }

    @Test
    fun splitNodesAcrossAccessibilityTree() {
        val texts = listOf("R$", "15,06", "8 min", "(7.8 km)", "Origem X", "7 minutos", "(2.9 km)", "Destino Y", "Aceitar")
        val d = OfferRules.parse(texts, "Uber")!!
        assertEquals(15.06, d.value, 1e-9)
        assertEquals(8, d.minPickup)
        assertEquals(7.8, d.kmPickup, 1e-9)
        assertEquals(7, d.minTrip)
        assertEquals(2.9, d.kmTrip, 1e-9)
        assertEquals("Origem X", d.origin)
        assertEquals("Destino Y", d.destination)
    }

    @Test
    fun nonBreakingSpaceInFareAndStages() {
        val texts = listOf("R$ 15,06", "8 min (7.8 km)", "Origem X", "7 min (2.9 km)", "Destino Y")
        val d = OfferRules.parse(texts, "Uber")!!
        assertEquals(15.06, d.value, 1e-9)
        assertEquals(8, d.minPickup)
        assertEquals(7.8, d.kmPickup, 1e-9)
    }

    @Test
    fun addressAfterSeparatorNode() {
        val texts = listOf("R$ 15,06", "8 min (7.8 km)", "·", "Origem X", "7 min (2.9 km)", "Destino Y")
        val d = OfferRules.parse(texts, "Uber")!!
        assertEquals("Origem X", d.origin)
        assertEquals("Destino Y", d.destination)
    }

    @Test
    fun rideFromOfferSumsStagesAndAnchorsTimestamps() {
        val o = Offer(
            id = 1, shiftId = 9, platform = "Uber", value = 15.06,
            kmPickup = 7.8, kmTrip = 2.9, minPickup = 8, minTrip = 7,
            origin = "Origem X", destination = "Destino Y", at = 1_000_000L
        )
        val r = OfferRules.rideFromOffer(o)
        assertEquals(RideRules.CONCLUIDA, r.status)
        assertEquals(10.7, r.km, 1e-9)
        assertEquals(15, r.minutes)
        assertEquals(1_000_000L, r.at)
        assertEquals(1_480_000L, r.boardedAt)
        assertEquals(1_900_000L, r.endedAt)
        assertEquals(9L, r.shiftId)
    }

    private fun line(t: String, l: Int, tp: Int, r: Int, b: Int) = OfferRules.OcrLine(t, l, tp, r, b)

    @Test
    fun ocrUsesPositionNotReadingOrder() {
        val lines = listOf(
            line("5G", 900, 0, 960, 40),
            line("R$ 15,06", 40, 100, 300, 150),
            line("4,96 (99)", 40, 160, 200, 200),
            line("8 min (7.8 km)", 40, 240, 340, 280),
            line("Verificado", 40, 290, 240, 325),
            line("Av. Alfried Krupp, Jardim Europa", 40, 330, 600, 365),
            line("7 min (2.9 km)", 40, 420, 340, 460),
            line("Rua Diamante, 270, Campo Limpo", 40, 470, 600, 505),
            line("Aceitar", 40, 600, 900, 660)
        )
        val d = OfferRules.parseOcr(lines, "Uber")!!
        assertEquals(15.06, d.value, 1e-9)
        assertEquals("Av. Alfried Krupp, Jardim Europa", d.origin)
        assertEquals("Rua Diamante, 270, Campo Limpo", d.destination)
        assertEquals(4.96, d.rating!!, 1e-9)
    }

    @Test
    fun ocrJoinsWrappedAddressLine() {
        val lines = listOf(
            line("R$ 44,80", 40, 100, 300, 150),
            line("12 min (4.5 km)", 40, 240, 340, 280),
            line("Rua Artibano Murari, Várzea", 40, 290, 600, 325),
            line("Paulista, Várzea Paulista", 40, 328, 600, 363),
            line("29 min (10.3 km)", 40, 420, 360, 460),
            line("Rua Ricardo César Favaro, 278", 40, 470, 600, 505)
        )
        val d = OfferRules.parseOcr(lines, "Uber")!!
        assertEquals("Rua Artibano Murari, Várzea Paulista, Várzea Paulista", d.origin)
        assertEquals("Rua Ricardo César Favaro, 278", d.destination)
    }

    @Test
    fun ocrWithoutAddressBelowStageReturnsNull() {
        val lines = listOf(
            line("R$ 10,00", 40, 100, 300, 150),
            line("7 min (2.1 km)", 40, 240, 340, 280),
            line("Lucro", 40, 290, 200, 325),
            line("10 min (4.2 km)", 40, 420, 360, 460),
            line("Nota", 40, 470, 200, 505)
        )
        assertNull(OfferRules.parseOcr(lines, "Uber"))
    }

    @Test
    fun addressScoreRejectsChromeAndPrefersFullAddress() {
        assertTrue(OfferRules.addressScore("5G") < 0)
        assertTrue(OfferRules.addressScore("Lucro") < 0)
        assertTrue(OfferRules.addressScore("Verificado") < 0)
        assertTrue(OfferRules.addressScore("Rua Diamante, 270, Campo Limpo") > OfferRules.addressScore("Paulista"))
        assertTrue(OfferRules.addressScore("Rua A, 1, B") > OfferRules.addressScore("Vár"))
    }

    @Test
    fun kmWithoutDecimalSeparatorRecoveredViaPerKmEstimate() {
        val texts = listOf(
            "R$ 27,24", "Est. de R$1,32/km", "8 min (3.3 km)",
            "Maxi Shopping Jundiaí, Saída - C&A, Vila", "21 minutos (174 km)",
            "Estrada Municipal do Varjão, 5803, Novo"
        )
        val d = OfferRules.parse(texts, "Uber")!!
        assertEquals(17.4, d.kmTrip, 1e-9)
        assertEquals(3.3, d.kmPickup, 1e-9)
    }

    @Test
    fun kmWithoutEstimateStillRecoveredWhenImplausible() {
        val texts = listOf(
            "R$ 27,24", "8 min (3.3 km)", "Origem X", "21 minutos (174 km)", "Destino Y"
        )
        assertEquals(17.4, OfferRules.parse(texts, "Uber")!!.kmTrip, 1e-9)
    }

    @Test
    fun genuineLongTripKmIsNotDivided() {
        val texts = listOf(
            "R$ 230,00", "Est. de R$1,32/km", "8 min (3.3 km)", "Origem X", "21 minutos (174 km)", "Destino Y"
        )
        assertEquals(174.0, OfferRules.parse(texts, "Uber")!!.kmTrip, 1e-9)
    }

    @Test
    fun bonusLineBeforeFareIsNotTheFare() {
        val texts = listOf(
            "+R$ 1,77 incluído", "R$ 10,48", "Est. de R$1,28/km",
            "12 min (5.3 km)", "Origem X", "6 min (2.9 km)", "Destino Y"
        )
        assertEquals(10.48, OfferRules.parse(texts, "Uber")!!.value, 1e-9)
    }

    @Test
    fun bonusWithoutPlusSignIsNotTheFare() {
        val texts = listOf(
            "R$ 4,25 incluído", "R$ 20,48", "9 min (3.4 km)", "Origem X", "14 min (13.4 km)", "Destino Y"
        )
        assertEquals(20.48, OfferRules.parse(texts, "Uber")!!.value, 1e-9)
    }

    @Test
    fun twoDigitKmWithoutSeparatorRecovered() {
        val texts = listOf(
            "R$ 14,45", "Est. de R$1,49/km", "16 min (75 km)",
            "R. 4, Jardim Bahia, Várzea Paulista", "6 min (2.2 km)",
            "r. francisco pereira de lima, 141, Jardim Brasil"
        )
        val d = OfferRules.parse(texts, "Uber")!!
        assertEquals(7.5, d.kmPickup, 1e-9)
        assertEquals(2.2, d.kmTrip, 1e-9)
    }

    @Test
    fun ocrConfusableLetterAsDecimalDigitIsRecovered() {
        val lines = listOf(
            line("R$ 8,91", 40, 100, 300, 150),
            line("Est. de R$1,24/km", 40, 160, 340, 200),
            line("12 min (6.1 km)", 40, 240, 340, 280),
            line("Rua Argenta, Várzea Paulista", 40, 290, 600, 325),
            line("3 minutos (1.l km)", 40, 420, 340, 460),
            line("Avenida Macaúba, 508, Várzea Paulista", 40, 470, 600, 505)
        )
        val d = OfferRules.parseOcr(lines, "Uber")!!
        assertEquals(8.91, d.value, 1e-9)
        assertEquals(6.1, d.kmPickup, 1e-9)
        assertEquals(1.1, d.kmTrip, 1e-9)
    }

    @Test
    fun ocrTrailingConfusableAfterCompleteDecimalIsDropped() {
        val lines = listOf(
            line("R$ 16,16", 40, 100, 300, 150),
            line("Est. de R$2,28/km", 40, 160, 340, 200),
            line("7 min (3.0 km)", 40, 240, 340, 280),
            line("Rua Ruy Camargo Duarte, Colônia, Jundiaí", 40, 290, 600, 325),
            line("9 minutos (4.1l km)", 40, 420, 340, 460),
            line("Rua João Chiaramonte, 70, Caxambú, Jundiaí", 40, 470, 600, 505)
        )
        val d = OfferRules.parseOcr(lines, "Uber")!!
        assertEquals(3.0, d.kmPickup, 1e-9)
        assertEquals(4.1, d.kmTrip, 1e-9)
    }

    @Test
    fun ocrConfusableInFareIsRecovered() {
        val lines = listOf(
            line("R$ l8,34", 40, 100, 300, 150),
            line("Est. de R$1,21/km", 40, 160, 340, 200),
            line("12 min (8.2 km)", 40, 240, 340, 280),
            line("Rua Graça Aranha, Vila Nambi, Jundiaí", 40, 290, 600, 325),
            line("13 minutos (7.0 km)", 40, 420, 340, 460),
            line("Rua Tupi Paulista, 92, Várzea Paulista", 40, 470, 600, 505)
        )
        val d = OfferRules.parseOcr(lines, "Uber")!!
        assertEquals(18.34, d.value, 1e-9)
    }

    @Test
    fun ocrContinuationJoinsCityAfterComma() {
        val lines = listOf(
            line("R$ 29,65", 40, 100, 300, 150),
            line("6 min (2.7 km)", 40, 240, 340, 280),
            line("Avenida São Camilo, Jardim São Camilo,", 40, 290, 600, 325),
            line("Jundiaí", 40, 330, 200, 365),
            line("24 minutos (19.5 km)", 40, 420, 360, 460),
            line("Avenida Benedicto Quirino, 72, Jundiaí (Rural),", 40, 470, 600, 505),
            line("Jundiaí", 40, 510, 200, 545)
        )
        val d = OfferRules.parseOcr(lines, "Uber")!!
        assertEquals("Avenida São Camilo, Jardim São Camilo, Jundiaí", d.origin)
        assertEquals("Avenida Benedicto Quirino, 72, Jundiaí (Rural), Jundiaí", d.destination)
    }
}
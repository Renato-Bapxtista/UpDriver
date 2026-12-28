package app.updriver

import app.updriver.core.OfferRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

class MissedOffersRegressionTest {
    // Oferta real perdida no turno de 2026-12-10 (log do aparelho), geometria idealizada.
    @Test
    fun missedOffer0IsRecovered() {
        val texts = listOf(
            "22:499 G",
            "ssa",
            "nte",
            "Gigu",
            "Associacao de",
            "Educação do",
            "2 UberX",
            "Várzesta",
            "Est. de R$2,28/km",
            "4,93 (407)",
            "R$ 16,16",
            "2.28 60(0 493",
            "9 +R$ 7,75 incluído",
            "oht6m.71ke",
            "7 min (3.0 km)",
            "Verificado",
            "+15%% de ganhos Uber Pro",
            "Est. De Acesso SP 053/332 Km, Bairro do",
            "Mursa, Várzea Paulista",
            "9 minutos (4.1l km)",
            "Rua Manduri, 187, Várzea Paulista, Várzea",
            "Paulista",
            "Tenho interesse",
            "X"
        )
        val lines = texts.mapIndexed { i, t -> OfferRules.OcrLine(t, 0, i * 40, 1000, i * 40 + 30) }
        val d = OfferRules.parseOcr(lines, "Uber")
        assertNotNull(d)
        d!!
        assertEquals(16.16, d.value, 1e-9)
        assertEquals(3.0, d.kmPickup, 1e-9)
        assertEquals(4.1, d.kmTrip, 1e-9)
        assertEquals(7, d.minPickup)
        assertEquals(9, d.minTrip)
        assertFalse(d.origin.contains("Tenho interesse", true))
        assertFalse(d.destination.contains("Tenho interesse", true))
        assertFalse(d.origin.contains("uber pro", true))
        assertFalse(d.destination.contains("uber pro", true))
    }

    // Oferta real perdida no turno de 2026-12-10 (log do aparelho), geometria idealizada.
    @Test
    fun missedOffer1IsRecovered() {
        val texts = listOf(
            "23:13 EG",
            "yant",
            "Jardim",
            "e",
            "iai",
            "Gigu",
            "aróquia Sagrado",
            "Soração de Jesus",
            "VENIDA IMIGRA",
            "2 UberX",
            "ITALIANoS",
            "Belluno",
            "R$ 6,33",
            "4,95 (52)",
            "Est. de R$1,76/km",
            "5 min (2.l km)",
            "Praça Ausílio Pilon",
            "4 minutos (1.5 km)",
            "Escola Barão de",
            "Jundiaí",
            "RUA ATIBY",
            "+15% de ganhos Uber Pro",
            "Rua Atibaia, Jardim Pacaembu, Jundiaí",
            "AyapETd",
            "Rua Tenente José Palermo, 426, Jardim",
            "Tamoio, Jundiaí",
            "Tenho interesse",
            "Memor",
            "P2zeria Bella Italia",
            "Jund",
            "X",
            "Con",
            "Villagg",
            "Al"
        )
        val lines = texts.mapIndexed { i, t -> OfferRules.OcrLine(t, 0, i * 40, 1000, i * 40 + 30) }
        val d = OfferRules.parseOcr(lines, "Uber")
        assertNotNull(d)
        d!!
        assertEquals(6.33, d.value, 1e-9)
        assertEquals(2.1, d.kmPickup, 1e-9)
        assertEquals(1.5, d.kmTrip, 1e-9)
        assertEquals(5, d.minPickup)
        assertEquals(4, d.minTrip)
        assertFalse(d.origin.contains("Tenho interesse", true))
        assertFalse(d.destination.contains("Tenho interesse", true))
        assertFalse(d.origin.contains("uber pro", true))
        assertFalse(d.destination.contains("uber pro", true))
    }

    // Oferta real perdida no turno de 2026-12-10 (log do aparelho), geometria idealizada.
    @Test
    fun missedOffer2IsRecovered() {
        val texts = listOf(
            "23:13 9 AGE",
            "Jundh",
            "Gigu",
            "2 UberX",
            "R$ 30,34",
            "332",
            "Est. de R$1,39/km",
            "4,94 (242) O Verificado",
            "+R$ 4,50 incluído",
            "+15% de ganhos Uber Pro",
            "1l min (5.6 km)",
            "l parada",
            "VárzeaPaulista",
            "R. Prudente De Moraes, Vila Argos Nova, Vila",
            "Argos, Jundiaí",
            "30 minutos (16.2 km)",
            "Cajamar",
            "X",
            "Rua Alcebíades Araújo Maia, 75, Jardim Santa",
            "Gertrudes, Jundiaí",
            "Tenho interesse",
            "332"
        )
        val lines = texts.mapIndexed { i, t -> OfferRules.OcrLine(t, 0, i * 40, 1000, i * 40 + 30) }
        val d = OfferRules.parseOcr(lines, "Uber")
        assertNotNull(d)
        d!!
        assertEquals(30.34, d.value, 1e-9)
        assertEquals(5.6, d.kmPickup, 1e-9)
        assertEquals(16.2, d.kmTrip, 1e-9)
        assertEquals(11, d.minPickup)
        assertEquals(30, d.minTrip)
        assertFalse(d.origin.contains("Tenho interesse", true))
        assertFalse(d.destination.contains("Tenho interesse", true))
        assertFalse(d.origin.contains("uber pro", true))
        assertFalse(d.destination.contains("uber pro", true))
    }

    // Oferta real perdida no turno de 2026-12-10 (log do aparelho), geometria idealizada.
    @Test
    fun missedOffer3IsRecovered() {
        val texts = listOf(
            "23:21 9 G",
            "Jundiaí",
            "GigU",
            "2 UberX",
            "R$ 12,91l",
            "Est. de R$1,37/km",
            "★ 4,84 (298)",
            ") +R$ 1,00 incluído",
            "adio Jainme",
            "Cintra-Jundiai",
            "Verificado",
            "8 min (3.5 km)",
            "S +15% de ganhos Uber Pro",
            "R. das Pitangueiras, Vila Vianelo, Jundiaí",
            "1l minutos (5.9 km)",
            "9 5G",
            "Tenho interesse",
            "X",
            "R. da Mina, 14, Jardim Tamoio, Várzea Paulista",
            "Draça",
            "Ci",
            "ca",
            "m",
            "ar"
        )
        val lines = texts.mapIndexed { i, t -> OfferRules.OcrLine(t, 0, i * 40, 1000, i * 40 + 30) }
        val d = OfferRules.parseOcr(lines, "Uber")
        assertNotNull(d)
        d!!
        assertEquals(12.91, d.value, 1e-9)
        assertEquals(3.5, d.kmPickup, 1e-9)
        assertEquals(5.9, d.kmTrip, 1e-9)
        assertEquals(8, d.minPickup)
        assertEquals(11, d.minTrip)
        assertFalse(d.origin.contains("Tenho interesse", true))
        assertFalse(d.destination.contains("Tenho interesse", true))
        assertFalse(d.origin.contains("uber pro", true))
        assertFalse(d.destination.contains("uber pro", true))
    }

    // Oferta real perdida no turno de 2026-12-10 (log do aparelho), geometria idealizada.
    @Test
    fun missedOffer4IsRecovered() {
        val texts = listOf(
            "23:21 G",
            "Parque",
            "dor",
            "onari",
            "Gigu",
            "UberX",
            "Jundiaí",
            "R$ 12,01l",
            "Est. de R$1,26/km",
            "4,96 (730) 4 +R$ 1,75 incluído",
            "+15% de ganhos Uber Pro",
            "10 min (4.7 km)",
            "Carlos",
            "1l minutos (4.8 km)",
            "Rua Barão de Teffé, Anhangabaú, Jundiaí",
            "Tenho interesse",
            "tádioaime",
            "Cintra - Jundiai",
            "Avenida Brigido Marcassa, 523, Jardim",
            "Pacaembú, Jundiaí",
            "56",
            "X",
            "|os",
            "pni"
        )
        val lines = texts.mapIndexed { i, t -> OfferRules.OcrLine(t, 0, i * 40, 1000, i * 40 + 30) }
        val d = OfferRules.parseOcr(lines, "Uber")
        assertNotNull(d)
        d!!
        assertEquals(12.01, d.value, 1e-9)
        assertEquals(4.7, d.kmPickup, 1e-9)
        assertEquals(4.8, d.kmTrip, 1e-9)
        assertEquals(10, d.minPickup)
        assertEquals(11, d.minTrip)
        assertFalse(d.origin.contains("Tenho interesse", true))
        assertFalse(d.destination.contains("Tenho interesse", true))
        assertFalse(d.origin.contains("uber pro", true))
        assertFalse(d.destination.contains("uber pro", true))
    }

    // Oferta real perdida no turno de 2026-12-10 (log do aparelho), geometria idealizada.
    @Test
    fun missedOffer5IsRecovered() {
        val texts = listOf(
            "23:22 G",
            "GigU",
            "Parque da Cidade",
            "Jundiaí",
            "2 UberX",
            "R$ 23,59",
            "Est. de R$1,23/km",
            "4,98 (224) O Verificado",
            "+15% de ganhos Uber Pro",
            "1l min (7.2 km)",
            "Rua Florentino Martins, Várzea Paulista,",
            "Várzea Paulista",
            "21 minutos (12.0 km)",
            "9 56",
            "VárzeaP",
            "Tenho interesse",
            "X",
            "Avenida Comend. Gumercindo Barranqueiros,",
            "60, Jardim Santa Teresa, Jundiaí"
        )
        val lines = texts.mapIndexed { i, t -> OfferRules.OcrLine(t, 0, i * 40, 1000, i * 40 + 30) }
        val d = OfferRules.parseOcr(lines, "Uber")
        assertNotNull(d)
        d!!
        assertEquals(23.59, d.value, 1e-9)
        assertEquals(7.2, d.kmPickup, 1e-9)
        assertEquals(12.0, d.kmTrip, 1e-9)
        assertEquals(11, d.minPickup)
        assertEquals(21, d.minTrip)
        assertFalse(d.origin.contains("Tenho interesse", true))
        assertFalse(d.destination.contains("Tenho interesse", true))
        assertFalse(d.origin.contains("uber pro", true))
        assertFalse(d.destination.contains("uber pro", true))
    }

    // Oferta real perdida no turno de 2026-12-10 (log do aparelho), geometria idealizada.
    @Test
    fun missedOffer6IsRecovered() {
        val texts = listOf(
            "DES",
            "CAS",
            "23:56 9 %G",
            "GigU",
            "UberX",
            "E.E Mitiharu",
            "Tanaka",
            "R$ 8,91",
            "cereb prof edite",
            "schineider",
            "Est. de R$1,24/km",
            "4,91 (91)",
            "Apae de Varzea",
            "Paulista",
            "Verificado",
            "12 min (6.1 km)",
            "Mercado Mirante",
            "+15% de ganhos Uber Pro",
            "3 minutos (1.l km)",
            "Várzea Paulista",
            "Rua Argenta, Várzea Paulista, Várzea Paulista",
            "Avenida Macaúba, 508, Várzea Paulista,",
            "5G",
            "Clube de Campo",
            "Várzea Paulista",
            "(Periquito)",
            "Tenho interesse",
            "X"
        )
        val lines = texts.mapIndexed { i, t -> OfferRules.OcrLine(t, 0, i * 40, 1000, i * 40 + 30) }
        val d = OfferRules.parseOcr(lines, "Uber")
        assertNotNull(d)
        d!!
        assertEquals(8.91, d.value, 1e-9)
        assertEquals(6.1, d.kmPickup, 1e-9)
        assertEquals(1.1, d.kmTrip, 1e-9)
        assertEquals(12, d.minPickup)
        assertEquals(3, d.minTrip)
        assertFalse(d.origin.contains("Tenho interesse", true))
        assertFalse(d.destination.contains("Tenho interesse", true))
        assertFalse(d.origin.contains("uber pro", true))
        assertFalse(d.destination.contains("uber pro", true))
    }
}

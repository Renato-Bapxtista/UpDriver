package app.updriver

import app.updriver.core.OfferRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Linhas reais do offer_reads.log (turno de 10/12): OCRMISS com geometria.
// Inclui o balão do GigU e o do UpDriver na captura — o parser não pode se confundir com eles.
class ExpiredOfferRegressionTest {
    private fun L(t: String, l: Int, top: Int, r: Int, b: Int) = OfferRules.OcrLine(t, l, top, r, b)

    private fun check(lines: List<OfferRules.OcrLine>, value: Double, kmP: Double, kmT: Double, minP: Int, minT: Int) {
        val d = OfferRules.parseOcr(lines, "Uber")
        assertNotNull(d)
        d!!
        assertEquals(value, d.value, 0.01)
        assertEquals(kmP, d.kmPickup, 0.01)
        assertEquals(kmT, d.kmTrip, 0.01)
        assertEquals(minP, d.minPickup)
        assertEquals(minT, d.minTrip)
        assertTrue(d.origin.isNotBlank())
        assertTrue(d.destination.isNotBlank())
    }

    @Test
    fun expiredBannerAndTruncatedKmUnit_1904() {
        check(
            listOf(
                L("20:03", 59, 47, 145, 71),
                L("R$/Km", 206, 371, 285, 396),
                L("UBER", 207, 512, 238, 519),
                L("ACEITAR- 19,04", 340, 149, 617, 185),
                L("UberX", 160, 1433, 271, 1462),
                L("1,36/km. 43,94/h: lucro 9,14", 351, 200, 737, 228),
                L("R$/Hora", 372, 370, 469, 396),
                L("1,36 |43,94 4,49 |5,00", 229, 409, 874, 468),
                L("Oh26m. 14km", 258, 502, 495, 530),
                L("5,00 (10)", 180, 1713, 324, 1756),
                L("R$ 19,04", 81, 1514, 485, 1607),
                L("Est de RST 36/m", 78, 1632, 438, 1679),
                L("Lucro", 573, 373, 637, 393),
                L("Esta solicitação não está mais", 233, 1779, 850, 1829),
                L("18 min (107 k disponível", 164, 1846, 643, 1892),
                L("8minutos (33 kmi", 159, 1975, 497, 2010),
                L("Nota", 740, 373, 795, 393),
                L("Rua Nápolis, 7lL, Jarinu, Jarinu", 160, 2034, 716, 2078),
                L("Tenho interesse", 382, 2177, 699, 2211),
                L("X", 925, 1448, 962, 1485),
                L("Av. Ver Joao PecoeeBom Retiro, Jarinu", 176, 1911, 975, 1949),
                L("Gigu", 964, 1050, 1057, 1100)
            ),
            19.04, 10.7, 3.3, 18, 8
        )
    }

    @Test
    fun expiredBannerAndLostDecimal_1901() {
        check(
            listOf(
                L("20:19 Ç9G", 67, 42, 316, 76),
                L("R$/Km", 206, 371, 285, 396),
                L("354", 55, 2315, 97, 2333),
                L("UBER", 207, 512, 237, 519),
                L("ACEITAR- 19,01", 340, 153, 616, 185),
                L("2 UberX", 103, 1422, 271, 1458),
                L("1,37/km . 43,87/h lucro 9,18", 343, 199, 736, 228),
                L("R$/Hora", 373, 371, 470, 396),
                L("1,37 |43,87 4,56 |5,00", 229, 411, 875, 470),
                L("Oh26m. 13.9km", 258, 502, 525, 530),
                L("R$ 19,01", 83, 1507, 457, 1603),
                L("* 5,00 (7)", 100, 1709, 313, 1748),
                L("Est. de RSL37/km", 80, 1636, 425, 1675),
                L("Lucro", 573, 373, 637, 393),
                L("O9minutos (34 km)", 99, 1965, 502, 2006),
                L("Nota", 740, 373, 795, 393),
                L("dariu", 666, 597, 801, 642),
                L("Esta solicitação não está mais", 233, 1772, 850, 1819),
                L("o 17 min (105k disponível", 112, 1835, 643, 1885),
                L("Alameda Sao Saeoou darinu", 157, 1904, 833, 1942),
                L("R.Nápolis, 7hl, Dos ivo Jarinu", 177, 2028, 698, 2072),
                L("Tenho interesse", 382, 2170, 699, 2203),
                L("HtA0", 919, 41, 1024, 73),
                L("X", 926, 1441, 961, 1476),
                L("GiqU", 965, 819, 1059, 857)
            ),
            19.01, 10.5, 3.4, 17, 9
        )
    }

    @Test
    fun llMinutosToken_2106() {
        check(
            listOf(
                L("20:19 9G", 69, 42, 300, 77),
                L("RD-MÁXIMO ZAMBOTTO", 125, 892, 331, 1319),
                L("Jarinu", 421, 295, 546, 341),
                L("2 UberX Exclusivo", 131, 1374, 499, 1413),
                L("R$ 21,06", 83, 1460, 484, 1558),
                L("Est. de R$1,32/km", 80, 1590, 428, 1629),
                L("4,97 (36)", 158, 1662, 314, 1701),
                L("Verificado", 436, 1663, 621, 1696),
                L("16 min (10.3 km)", 159, 1796, 455, 1831),
                L("Av. Ernesto de Moraes, Centro, Jarinu", 157, 1860, 834, 1894),
                L("ll minutos (5.7 km)", 159, 1921, 514, 1958),
                L("Estr. Mun. Luiz Pauletto, 1801, Água Preta,", 160, 1982, 915, 2022),
                L("Jarinu", 158, 2039, 269, 2068),
                L("Aceitar", 467, 2178, 613, 2211),
                L("X", 927, 1394, 961, 1429),
                L("Gigu)", 985, 812, 1074, 872)
            ),
            21.06, 10.3, 5.7, 16, 11
        )
    }

    @Test
    fun llMinutosWithUberProLine_1218() {
        check(
            listOf(
                L("MCDonald's", 15, 0, 204, 21),
                L("te", 8, 596, 34, 629),
                L("30", 0, 806, 25, 824),
                L("de", 8, 1205, 38, 1233),
                L("Vila", 9, 1249, 53, 1276),
                L("á", 1, 1293, 24, 1324),
                L("23:22 9", 58, 40, 189, 74),
                L("G", 264, 43, 299, 75),
                L("BOTEQUIMOII", 158, 250, 403, 282),
                L("R$/Km", 206, 371, 285, 396),
                L("ACEITAR 12,18", 358, 148, 615, 184),
                L("Bar e Gastronomia", 127, 297, 429, 324),
                L("UBER", 207, 512, 238, 519),
                L("Y 1,23/km · 34,80/h - lucro 5,18", 286, 199, 735, 229),
                L("2 UberX", 103, 1376, 270, 1411),
                L("1,23 34,80", 228, 413, 540, 472),
                L("R$/Hora", 373, 371, 470, 396),
                L("Oh21m 9.9km", 272, 496, 504, 537),
                L("R$ 12,18", 83, 1460, 472, 1558),
                L("Est. de R$1,23/km", 80, 1590, 428, 1629),
                L("Lucro", 573, 373, 638, 393),
                L("10 min (4.8 km)", 166, 1791, 437, 1833),
                L("1,89 4,95", 597, 419, 873, 470),
                L("Nota", 740, 373, 795, 393),
                L("CemiterioNpe", 659, 712, 897, 757),
                L("Senhora Mlon", 684, 764, 879, 799),
                L("Neto", 746, 806, 858, 841),
                L("332", 657, 1230, 698, 1248),
                L("4,95 (774) S +15% de ganhos Uber Pro", 158, 1659, 921, 1701),
                L("R. Bom Jesus de Pirapora, Vila Rami, Jundiaí", 160, 1860, 959, 1897),
                L("ll minutos (5.1 km)", 159, 1918, 511, 1959),
                L("Avenida Nações Unidas, 2096, Jardim do", 157, 1986, 898, 2021),
                L("Lago, Jundiaí", 159, 2033, 398, 2076),
                L("Tenho interesse", 382, 2178, 699, 2211),
                L("X", 929, 1394, 961, 1429),
                L("Gigu", 966, 820, 1058, 868),
                L("a", 1036, 1367, 1059, 1389),
                L("32", 1036, 1729, 1074, 1755)
            ),
            12.18, 4.8, 5.1, 10, 11
        )
    }

    @Test
    fun llMinutosExclusive_1202() {
        check(
            listOf(
                L("McDonald's", 15, 3, 204, 31),
                L("23:22", 59, 47, 145, 71),
                L("te", 7, 610, 35, 637),
                L("30", -2, 811, 26, 832),
                L("de", 9, 1215, 38, 1243),
                L("Vila", 9, 1259, 53, 1286),
                L("já", 0, 1303, 23, 1334),
                L("G", 264, 42, 300, 75),
                L("R$/Km", 206, 371, 285, 396),
                L("BOTEQuIMO1l", 159, 264, 397, 292),
                L("Bar e Gastronomia", 143, 300, 425, 337),
                L("UBER", 207, 512, 238, 519),
                L("ACEITAR- 12,02", 340, 148, 616, 185),
                L("1,23/km - 34,34/h - lucro 5,09", 343, 203, 738, 227),
                L("1,23 34,34", 228, 414, 540, 471),
                L("2 UberX", 103, 1376, 270, 1411),
                L("R$/Hora", 372, 370, 469, 395),
                L("Oh21m. 9.8km", 258, 502, 504, 530),
                L("Exclusivo", 334, 1379, 500, 1408),
                L("4,95 (774)", 158, 1662, 336, 1701),
                L("R$ 12,02", 81, 1457, 476, 1558),
                L("Est. de R$1,23/km", 80, 1590, 428, 1629),
                L("10 min (4.7 km)", 159, 1795, 436, 1831),
                L("Lucro", 573, 373, 638, 393),
                L("ll minutos (5.1 km)", 159, 1921, 511, 1958),
                L("1,83 4,95", 597, 419, 873, 470),
                L("Nota", 740, 373, 795, 393),
                L("Cemiterio No", 681, 726, 881, 768),
                L("Senhora, on", 670, 766, 876, 811),
                L("Nero", 744, 808, 858, 855),
                L("332", 657, 1240, 698, 1258),
                L("+15% de ganhos Uber Pro", 461, 1666, 922, 1701),
                L("Aceitar", 467, 2178, 613, 2211),
                L("56", 922, 39, 947, 58),
                L("R. Bom Jesus de Pirapora, Vila Rami, Jundiaí", 160, 1860, 959, 1896),
                L("Avenida Nações Unidas, 2096, Jardim do", 157, 1986, 898, 2021),
                L("Lago, Jundiaí", 160, 2033, 398, 2076),
                L("X", 926, 1395, 961, 1430),
                L("$32", 1041, 1744, 1072, 1762)
            ),
            12.02, 4.7, 5.1, 10, 11
        )
    }
}
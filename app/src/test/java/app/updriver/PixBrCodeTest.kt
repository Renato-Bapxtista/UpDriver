package app.updriver

import app.updriver.core.PixBrCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixBrCodeTest {
    // Mesma string congelada no drawable-nodpi/pix_doacao.png. O CRC final veio de uma
    // implementação independente (binascii.crc_hqx), então a igualdade também confere o checksum.
    private val frozen =
        "00020126580014br.gov.bcb.pix013692130816-cd9b-4a89-a667-e6f8c4f9e250" +
        "5204000053039865802BR5914RENATO BATISTA6015VARZEA PAULISTA62070503***6304513D"

    @Test
    fun payloadMatchesThePrintedQrCode() {
        assertEquals(frozen, PixBrCode.payload())
    }

    @Test
    fun merchantFieldsStayInsideTheLimitsOfTheManual() {
        assertTrue(PixBrCode.MERCHANT_NAME.length <= 25)
        assertTrue(PixBrCode.MERCHANT_CITY.length <= 15)
        assertEquals(36, PixBrCode.PIX_KEY.length)
        assertTrue(PixBrCode.MERCHANT_NAME.none { !it.isLetterOrDigit() && it != ' ' })
        assertTrue(PixBrCode.MERCHANT_CITY.none { !it.isLetterOrDigit() && it != ' ' })
    }

    @Test
    fun emvTagsWalkThePayloadWithoutDesyncing() {
        val p = PixBrCode.payload()
        var i = 0
        val seen = mutableListOf<String>()
        while (i < p.length) {
            val id = p.substring(i, i + 2)
            val len = p.substring(i + 2, i + 4).toInt()
            seen.add(id)
            i += 4 + len
        }
        assertEquals("o somatório dos campos estoura o payload", p.length, i)
        assertEquals(listOf("00", "26", "52", "53", "58", "59", "60", "62", "63"), seen)
    }

    @Test
    fun merchantAccountCarriesThePixKey() {
        val p = PixBrCode.payload()
        val mai = p.substring(6, p.indexOf("52040000"))
        assertEquals("2658", mai.take(4))
        assertTrue(mai.contains("br.gov.bcb.pix"))
        assertTrue(mai.endsWith(PixBrCode.PIX_KEY))
    }
}

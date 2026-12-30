package app.updriver.core

/*
 * BR Code do PIX para a doação, no formato do Manual de Padrões para Iniciação do PIX.
 * O QR que aparece na tela Sobre é impresso deste mesmo texto, e o botão "copiar" entrega ele
 * inteiro: se as duas fontes divergissem, quem escaneia pagaria um destinatário diferente de
 * quem cola o código. Por isso o payload é calculado aqui e congelado no teste.
 */
object PixBrCode {
    const val PIX_KEY = "92130816-cd9b-4a89-a667-e6f8c4f9e250"
    const val MERCHANT_NAME = "RENATO BATISTA"
    const val MERCHANT_CITY = "VARZEA PAULISTA"
    const val GITHUB_URL = "https://github.com/Renato-Bapxtista/UpDriver"

    private const val GUI = "br.gov.bcb.pix"

    // Sem campo 54: o doador escolhe o valor no app do banco.
    fun payload(): String {
        val accountInfo = field("00", GUI) + field("01", PIX_KEY)
        val body =
            field("00", "01") +
            field("26", accountInfo) +
            field("52", "0000") +
            field("53", "986") +
            field("58", "BR") +
            field("59", MERCHANT_NAME) +
            field("60", MERCHANT_CITY) +
            field("62", field("05", "***")) +
            "6304"
        return body + crc16(body)
    }

    private fun field(id: String, value: String): String =
        id + value.length.toString().padStart(2, '0') + value

    // CRC16-CCITT-FALSE (polinômio 0x1021, init 0xFFFF, sem reflexão), que é o exigido pelo BACEN.
    private fun crc16(data: String): String {
        var crc = 0xFFFF
        for (b in data.toByteArray(Charsets.UTF_8)) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x1021 else crc shl 1
                crc = crc and 0xFFFF
            }
        }
        return crc.toString(16).uppercase().padStart(4, '0')
    }
}

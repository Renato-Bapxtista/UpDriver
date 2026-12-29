package app.updriver.data

import java.security.SecureRandom

// Código de pareamento do sync LAN. Antes eram 8 hex (2^32): numa rede compartilhada isso era
// força-brutável contra o servidor HTTP. Agora 16 hex (2^64) gerados por SecureRandom.
object PairCode {
    private val strong = Regex("^[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{4}$")

    fun isStrong(raw: String?): Boolean = raw != null && raw.matches(strong)

    fun new(): String {
        val bytes = ByteArray(8)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02X".format(it) }.chunked(4).joinToString("-")
    }

    // Aceita o que o usuário digita com espaço, traço ou minúsculas; rejeita qualquer outra coisa
    // para o pareamento falhar na hora, e não dias depois com "código incorreto".
    fun normalize(raw: String): String? {
        val hex = raw.uppercase().filter { it in "0123456789ABCDEF" }
        if (hex.length != 16) return null
        return hex.chunked(4).joinToString("-")
    }
}

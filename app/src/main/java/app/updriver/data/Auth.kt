package app.updriver.data

import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PBKDF2 no lugar do SHA-256 de passada única. O rótulo gravado junto do digest guarda
 * algoritmo e iterações: o cadastro antigo continua valendo e é reescrito em PBKDF2 no
 * primeiro login correto, sem pedir reset de senha.
 */
object Auth {
    const val ITERATIONS = 210_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val PREFIX = "pbkdf2:"
    private const val HEX_LEN = KEY_BITS / 8 * 2

    private val random = SecureRandom()

    // API 26 e 27 não trazem PBKDF2WithHmacSHA256 em todo lugar; o rótulo no hash evita ambiguidade.
    private val defaultAlgo: String = runCatching {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        "PBKDF2WithHmacSHA256"
    }.getOrDefault("PBKDF2WithHmacSHA1")

    private val defaultLabel: String = if (defaultAlgo.endsWith("SHA256")) "sha256" else "sha1"

    // PBKDF2 custa centenas de milissegundos. viewModelScope herda a main thread, então quem
    // chama de tela usa estas variantes: o cálculo vai para Dispatchers.Default e a UI não congela.
    suspend fun hashAsync(password: String, salt: String): String =
        withContext(Dispatchers.Default) { hash(password, salt) }

    suspend fun verifyAsync(password: String, salt: String, stored: String): Boolean =
        withContext(Dispatchers.Default) { verify(password, salt, stored) }

    fun newSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        random.nextBytes(bytes)
        return bytes.toHex()
    }

    fun hash(password: String, salt: String): String {
        require(password.isNotEmpty()) { "senha vazia" }
        val digest = derive(password, salt, defaultAlgo, ITERATIONS).toHex()
        return "$PREFIX$defaultLabel:$ITERATIONS:$digest"
    }

    fun isLegacy(stored: String): Boolean = !stored.startsWith(PREFIX)

    fun verify(password: String, salt: String, stored: String): Boolean {
        if (password.isEmpty() || stored.isBlank() || salt.isBlank()) return false
        val candidate = if (isLegacy(stored)) legacy(password, salt) else recompute(stored, password, salt)
        candidate ?: return false
        return MessageDigest.isEqual(
            candidate.toByteArray(Charsets.UTF_8),
            stored.toByteArray(Charsets.UTF_8)
        )
    }

    private fun recompute(stored: String, password: String, salt: String): String? {
        val parts = stored.removePrefix(PREFIX).split(":")
        if (parts.size != 3) return null
        val label = parts[0]
        val algo = when (label) {
            "sha256" -> "PBKDF2WithHmacSHA256"
            "sha1" -> "PBKDF2WithHmacSHA1"
            else -> return null
        }
        val iterations = parts[1].toIntOrNull() ?: return null
        if (iterations !in 1_000..2_000_000) return null
        val digest = parts[2]
        if (digest.length != HEX_LEN || digest.any { it !in "0123456789abcdef" }) return null
        return runCatching { "$PREFIX$label:$iterations:${derive(password, salt, algo, iterations).toHex()}" }.getOrNull()
    }

    private fun derive(password: String, salt: String, algo: String, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt.toByteArray(Charsets.UTF_8), iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(algo).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun legacy(password: String, salt: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest("$salt:$password".toByteArray(Charsets.UTF_8))
            .toHex()

    private fun ByteArray.toHex(): String = joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
}

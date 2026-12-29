package app.updriver

import app.updriver.data.Auth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class AuthTest {
    private val salt = Auth.newSalt()

    @Test
    fun newHashCarriesAlgorithmAndCost() {
        val stored = Auth.hash("senha-forte-1", salt)
        assertTrue(stored.startsWith("pbkdf2:"))
        assertFalse(Auth.isLegacy(stored))
        val parts = stored.split(":")
        assertEquals(4, parts.size)
        assertEquals("210000", parts[2])
        assertEquals(64, parts[3].length)
    }

    @Test
    fun correctPasswordVerifiesAndWrongDoesNot() {
        val stored = Auth.hash("senha-forte-1", salt)
        assertTrue(Auth.verify("senha-forte-1", salt, stored))
        assertFalse(Auth.verify("senha-forte-2", salt, stored))
        assertFalse(Auth.verify("senha-forte-1", Auth.newSalt(), stored))
    }

    @Test
    fun saltIsolationKeepsEqualPasswordsApart() {
        assertNotEquals(Auth.hash("mesma-senha", salt), Auth.hash("mesma-senha", Auth.newSalt()))
    }

    @Test
    fun legacySinglePassRecordStillLogsIn() {
        val legacy = MessageDigest.getInstance("SHA-256")
            .digest("$salt:demo123".toByteArray(Charsets.UTF_8))
            .joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
        assertTrue(Auth.isLegacy(legacy))
        assertTrue(Auth.verify("demo123", salt, legacy))
        assertFalse(Auth.verify("demo124", salt, legacy))
    }

    @Test
    fun tamperedStoredValueFailsWithoutThrowing() {
        val stored = Auth.hash("senha-forte-1", salt)
        listOf(
            "pbkdf2:md5:210000:" + "a".repeat(64),
            "pbkdf2:sha256:9:" + "a".repeat(64),
            "pbkdf2:sha256:210000:" + "a".repeat(20),
            "pbkdf2:sha256:abc:" + "a".repeat(64),
            "pbkdf2:",
            "nada-aqui"
        ).forEach {
            assertFalse("aceitou $it", Auth.verify("senha-forte-1", salt, it))
        }
    }

    @Test
    fun emptyInputsNeverAuthenticate() {
        val stored = Auth.hash("senha-forte-1", salt)
        assertFalse(Auth.verify("", salt, stored))
        assertFalse(Auth.verify("senha-forte-1", salt, ""))
        assertFalse(Auth.verify("senha-forte-1", "", stored))
    }
}

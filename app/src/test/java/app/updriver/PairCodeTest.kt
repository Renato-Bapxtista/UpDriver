package app.updriver

import app.updriver.data.PairCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairCodeTest {
    @Test
    fun generatedCodeIsStrongAndGrouped() {
        val code = PairCode.new()
        assertTrue(PairCode.isStrong(code))
        assertEquals(19, code.length)
        assertEquals(listOf(4, 4, 4, 4), code.split("-").map { it.length })
    }

    @Test
    fun codesDifferBetweenDraws() {
        val seen = (1..200).map { PairCode.new() }.toSet()
        assertEquals(200, seen.size)
    }

    @Test
    fun legacyEightCharCodeIsRejected() {
        assertFalse(PairCode.isStrong("AB12-CD34"))
        assertFalse(PairCode.isStrong(null))
    }

    @Test
    fun normalizeAcceptsSloppyTyping() {
        assertEquals("7F2A-9C41-B08D-5E63", PairCode.normalize("7f2a9c41b08d5e63"))
        assertEquals("7F2A-9C41-B08D-5E63", PairCode.normalize("  7f2a 9c41-b08d 5e63 "))
    }

    @Test
    fun normalizeRejectsWrongLength() {
        assertNull(PairCode.normalize("AB12-CD34"))
        assertNull(PairCode.normalize("7F2A9C41B08D5E6"))
        assertNull(PairCode.normalize("7F2A9C41B08D5E631"))
        assertNull(PairCode.normalize(""))
    }
}

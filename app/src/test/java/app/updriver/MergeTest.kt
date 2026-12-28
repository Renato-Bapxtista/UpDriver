package app.updriver

import app.updriver.core.Merge
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MergeTest {
    @Test
    fun newerWriteWins() {
        assertTrue(Merge.localWins(200, 100, "a", "b"))
        assertFalse(Merge.localWins(100, 200, "a", "b"))
    }

    @Test
    fun tieBreaksByDeviceIdRegardlessOfOrder() {
        assertTrue(Merge.localWins(100, 100, "b", "a"))
        assertFalse(Merge.localWins(100, 100, "a", "b"))
        assertTrue(Merge.localWins(100, 100, "a", "a"))
    }

    @Test
    fun convergenceIsOrderIndependent() {
        val devices = listOf("dev-a", "dev-b", "dev-c")
        for (x in devices) for (y in devices) {
            if (x == y) continue
            assertTrue(Merge.localWins(100, 100, x, y) != Merge.localWins(100, 100, y, x))
        }
    }

    @Test
    fun personalRowsOnlyOwnerWrites() {
        assertTrue(Merge.canWrite("shifts", 7, 7, false))
        assertFalse(Merge.canWrite("shifts", 7, 8, true))
        assertTrue(Merge.canWrite("expenses", 7, 7, false))
        assertFalse(Merge.canWrite("expenses", 7, 8, true))
        assertFalse(Merge.canWrite("users", 7, 8, true))
    }

    @Test
    fun sharedVehicleRowsAnyDriverWrites() {
        assertTrue(Merge.canWrite("vehicles", 7, 8, true))
        assertFalse(Merge.canWrite("vehicles", 7, 8, false))
        assertTrue(Merge.canWrite("maintenance", 7, 8, true))
        assertTrue(Merge.canWrite("vehicle_drivers", 7, 8, true))
        assertFalse(Merge.canWrite("points", 7, 7, true))
    }
}
package app.updriver

import app.updriver.core.RideRules
import app.updriver.data.Ride
import app.updriver.data.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RideRulesTest {
    private fun ride(status: String, value: Double) = Ride(
        shiftId = 1, platform = "Uber", origin = "A", destination = "B",
        value = value, km = 5.0, minutes = 10, at = 0L, status = status
    )

    @Test
    fun revenueIncludesCancellationFeeOnly() {
        val rides = listOf(
            ride(RideRules.CONCLUIDA, 32.5),
            ride(RideRules.CANCELADA_PASSAGEIRO, 7.0),
            ride(RideRules.CANCELADA_MOTORISTA, 0.0),
            ride(RideRules.BUSCANDO, 0.0)
        )
        assertEquals(39.5, RideRules.revenueOf(rides), 1e-9)
    }

    @Test
    fun completedCountIgnoresOpenAndCancelled() {
        val rides = listOf(
            ride(RideRules.CONCLUIDA, 30.0),
            ride(RideRules.CONCLUIDA, 20.0),
            ride(RideRules.CANCELADA_PASSAGEIRO, 7.0),
            ride(RideRules.EM_VIAGEM, 0.0)
        )
        assertEquals(2, RideRules.completedCount(rides))
    }

    @Test
    fun openStates() {
        assertTrue(RideRules.isOpen(RideRules.BUSCANDO))
        assertTrue(RideRules.isOpen(RideRules.EM_VIAGEM))
        assertFalse(RideRules.isOpen(RideRules.CONCLUIDA))
        assertFalse(RideRules.isOpen(RideRules.CANCELADA_PASSAGEIRO))
        assertFalse(RideRules.isOpen(RideRules.CANCELADA_MOTORISTA))
    }

    @Test
    fun vehicleFixedDaily() {
        val v = Vehicle(insuranceMonthly = 150.0, financingMonthly = 900.0, docsYearly = 1200.0)
        assertEquals(150.0 / 30 + 900.0 / 30 + 1200.0 / 365, v.fixedDaily(), 1e-9)
        assertEquals(0.0, Vehicle().fixedDaily(), 1e-9)
        assertEquals((150.0 / 30 + 900.0 / 30 + 1200.0 / 365) * 7.0 / 6.0, v.fixedDaily(1), 1e-9)
        assertEquals(v.fixedDaily(6), v.fixedDaily(9), 1e-9)
        val full = 150.0 / 30 + 900.0 / 30 + 1200.0 / 365
        assertEquals(full * 0.6, v.fixedDaily(0, 60), 1e-9)
        assertEquals(0.0, v.fixedDaily(1, 0), 1e-9)
        assertEquals(v.fixedDaily(0, 100), v.fixedDaily(0, 140), 1e-9)
    }

    @Test
    fun legacyRideDefaultsToCompleted() {
        val r = Ride(shiftId = 1, platform = "99", origin = "A", destination = "B", value = 10.0, km = 1.0, minutes = 5, at = 0L)
        assertEquals(RideRules.CONCLUIDA, r.status)
    }
}
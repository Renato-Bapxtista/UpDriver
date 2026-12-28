package app.updriver

import app.updriver.core.GainRules
import app.updriver.data.Offer
import app.updriver.data.Shift
import app.updriver.data.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Test

class GainRulesTest {
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun endedShift(km: Double, ageDays: Long) = Shift(
        userId = 1, date = "2026-12-01", startAt = now - ageDays * day, endAt = now - ageDays * day + 3_600_000, km = km
    )

    private fun offer(value: Double, kmPickup: Double, kmTrip: Double, minPickup: Int, minTrip: Int) = Offer(
        shiftId = 1, platform = "Uber", value = value, kmPickup = kmPickup, kmTrip = kmTrip,
        minPickup = minPickup, minTrip = minTrip, origin = "A", destination = "B", at = now
    )

    @Test
    fun basisUsesVehicleFuelAndFixedSpreadOverRecentShiftKm() {
        val v = Vehicle(consumoKmL = 10.0, fuelPrice = 6.0, insuranceMonthly = 300.0)
        val shifts = listOf(endedShift(100.0, 2), endedShift(200.0, 5), endedShift(999.0, 90))
        val b = GainRules.basis(v, shifts, now)
        assertEquals(150.0, b.avgShiftKm, 1e-9)
        assertEquals(0.6, b.fuelPerKm, 1e-9)
        assertEquals(10.0 / 150.0, b.fixedPerKm, 1e-9)
        assertEquals(0.6 + 10.0 / 150.0, b.perKm, 1e-9)
    }

    @Test
    fun avgFallsBackToAllEndedThenDefaultAndIgnoresOpenShifts() {
        assertEquals(80.0, GainRules.avgShiftKm(listOf(endedShift(80.0, 60)), now), 1e-9)
        assertEquals(GainRules.FALLBACK_SHIFT_KM, GainRules.avgShiftKm(emptyList(), now), 1e-9)
        val open = Shift(userId = 1, date = "2026-12-10", startAt = now, km = 500.0)
        assertEquals(GainRules.FALLBACK_SHIFT_KM, GainRules.avgShiftKm(listOf(open), now), 1e-9)
    }

    @Test
    fun gainComputesPerKmPerHourCostAndProfit() {
        val b = GainRules.basis(Vehicle(consumoKmL = 10.0, fuelPrice = 6.0), emptyList(), now)
        val g = GainRules.gain(offer(15.06, 7.8, 2.9, 8, 7), b)
        assertEquals(15.06 / 10.7, g.perKm, 1e-9)
        assertEquals(15.06 * 60.0 / 15.0, g.perHour, 1e-9)
        assertEquals(10.7 * 0.6, g.cost, 1e-9)
        assertEquals(15.06 - 10.7 * 0.6, g.profit, 1e-9)
    }

    @Test
    fun cheapLongOfferHasNegativeProfit() {
        val b = GainRules.basis(Vehicle(consumoKmL = 10.0, fuelPrice = 7.0), emptyList(), now)
        val g = GainRules.gain(offer(8.0, 12.0, 8.0, 15, 20), b)
        assertEquals(20.0 * 0.7, g.cost, 1e-9)
        assertEquals(8.0 - 14.0, g.profit, 1e-9)
    }

    @Test
    fun zeroKmAndMinutesDoNotDivideByZero() {
        val b = GainRules.basis(null, emptyList(), now)
        val g = GainRules.gain(offer(10.0, 0.0, 0.0, 0, 0), b)
        assertEquals(0.0, g.perKm, 1e-9)
        assertEquals(0.0, g.perHour, 1e-9)
        assertEquals(0.0, g.cost, 1e-9)
        assertEquals(10.0, g.profit, 1e-9)
    }

    @Test
    fun costShareScalesOnlyTheFixedPartOfBasis() {
        val v = Vehicle(consumoKmL = 10.0, fuelPrice = 6.0, insuranceMonthly = 300.0)
        val full = GainRules.basis(v, emptyList(), now)
        val half = GainRules.basis(v, emptyList(), now, costShare = 50)
        assertEquals(full.fixedPerKm / 2.0, half.fixedPerKm, 1e-9)
        assertEquals(full.fuelPerKm, half.fuelPerKm, 1e-9)
        assertEquals(0.0, GainRules.basis(v, emptyList(), now, costShare = 0).fixedPerKm, 1e-9)
        assertEquals(full.perKm, GainRules.basis(v, emptyList(), now, costShare = 100).perKm, 1e-9)
    }

    @Test
    fun weeklyDaysOffSpreadFixedCostOverWorkingDays() {
        val v = Vehicle(consumoKmL = 10.0, fuelPrice = 6.0, insuranceMonthly = 300.0)
        val base = GainRules.basis(v, emptyList(), now)
        val oneOff = GainRules.basis(v, emptyList(), now, daysOffPerWeek = 1)
        assertEquals(base.fixedPerKm * 7.0 / 6.0, oneOff.fixedPerKm, 1e-9)
        assertEquals(base.fuelPerKm, oneOff.fuelPerKm, 1e-9)
    }
}
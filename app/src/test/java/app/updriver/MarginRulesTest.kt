package app.updriver

import app.updriver.core.GainMargin
import app.updriver.core.GainRules
import app.updriver.core.OfferGain
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarginRulesTest {
    private fun gain(perKm: Double, perHour: Double) = OfferGain(perKm, perHour, 0.0, 0.0)

    @Test
    fun bothMinimumsAtBoundaryAccept() {
        assertTrue(GainRules.accept(gain(1.50, 40.0), GainMargin()))
    }

    @Test
    fun kmBelowMinimumRejectsEvenWithGoodHour() {
        assertFalse(GainRules.accept(gain(1.49, 45.0), GainMargin()))
    }

    @Test
    fun hourBelowMinimumRejectsEvenWithGreatKm() {
        assertFalse(GainRules.accept(gain(2.00, 39.9), GainMargin()))
    }

    @Test
    fun greatHourExceptionAcceptsRelaxedKmAtBoundary() {
        assertTrue(GainRules.accept(gain(1.40, 50.0), GainMargin()))
    }

    @Test
    fun greatHourExceptionStillRejectsKmBelowRelaxed() {
        assertFalse(GainRules.accept(gain(1.39, 60.0), GainMargin()))
    }

    @Test
    fun betweenRelaxedAndMinimumNeedsGreatHour() {
        assertFalse(GainRules.accept(gain(1.45, 49.9), GainMargin()))
        assertTrue(GainRules.accept(gain(1.45, 50.0), GainMargin()))
    }

    @Test
    fun customMarginsAreRespected() {
        val m = GainMargin(minPerKm = 2.0, minPerHour = 60.0, greatPerHour = 80.0, relaxPerKm = 1.8)
        assertFalse(GainRules.accept(gain(1.9, 70.0), m))
        assertTrue(GainRules.accept(gain(2.0, 60.0), m))
        assertTrue(GainRules.accept(gain(1.8, 80.0), m))
        assertFalse(GainRules.accept(gain(1.8, 79.0), m))
    }

    @Test
    fun zeroKmOrZeroMinutesNeverAccept() {
        assertFalse(GainRules.accept(gain(0.0, 90.0), GainMargin()))
        assertFalse(GainRules.accept(gain(3.0, 0.0), GainMargin()))
    }
}
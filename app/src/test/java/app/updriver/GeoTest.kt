package app.updriver

import app.updriver.core.Geo
import app.updriver.core.LatLng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoTest {
    @Test
    fun haversineZeroForSamePoint() {
        val p = LatLng(-23.5614, -46.6559)
        assertEquals(0.0, Geo.haversine(p, p), 0.0001)
    }

    @Test
    fun haversineKnownDistance() {
        val a = LatLng(-23.5614, -46.6559)
        val b = LatLng(-23.5629, -46.6544)
        val d = Geo.haversine(a, b)
        assertTrue("distância esperada ~220m, veio $d", d in 180.0..260.0)
    }

    @Test
    fun haversineOneDegreeLatitude() {
        val d = Geo.haversine(LatLng(0.0, 0.0), LatLng(1.0, 0.0))
        assertEquals(111195.0, d, 500.0)
    }

    @Test
    fun acceptStepRejectsBadAccuracy() {
        val a = LatLng(-23.5614, -46.6559)
        val b = LatLng(-23.5620, -46.6550)
        assertFalse(Geo.acceptStep(a, b, 80f, 2.0))
    }

    @Test
    fun acceptStepRejectsJitter() {
        val a = LatLng(-23.5614, -46.6559)
        val b = LatLng(-23.56141, -46.65591)
        assertFalse(Geo.acceptStep(a, b, 10f, 2.0))
    }

    @Test
    fun acceptStepRejectsTeleport() {
        val a = LatLng(-23.5614, -46.6559)
        val b = LatLng(-23.5700, -46.6400)
        assertFalse(Geo.acceptStep(a, b, 10f, 2.0))
    }

    @Test
    fun acceptStepAcceptsNormalMove() {
        val a = LatLng(-23.5614, -46.6559)
        val b = LatLng(-23.5616, -46.6557)
        assertTrue(Geo.acceptStep(a, b, 12f, 2.0))
    }

    @Test
    fun acceptStepFirstPointAlwaysAccepted() {
        assertTrue(Geo.acceptStep(null, LatLng(-23.5614, -46.6559), 55f, 1.0))
    }

    @Test
    fun simPointLoopsContinuously() {
        val p0 = Geo.simPoint(0.0, 9.0)
        assertEquals(-23.5614, p0.lat, 0.0001)
        val period = Geo.routeLengthM / 9.0
        val p1 = Geo.simPoint(period, 9.0)
        val p2 = Geo.simPoint(period * 2, 9.0)
        assertEquals(p1.lat, p2.lat, 0.001)
        assertEquals(p1.lng, p2.lng, 0.001)
        assertEquals(p0.lat, p1.lat, 0.001)
        assertEquals(p0.lng, p1.lng, 0.001)
    }

    @Test
    fun simPointMovesAtExpectedSpeed() {
        val a = Geo.simPoint(100.0, 9.0)
        val b = Geo.simPoint(110.0, 9.0)
        val d = Geo.haversine(a, b)
        assertTrue("esperado ~90m em 10s a 9m/s, veio $d", d in 80.0..100.0)
    }
}
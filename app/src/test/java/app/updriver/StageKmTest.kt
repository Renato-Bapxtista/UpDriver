package app.updriver

import app.updriver.core.Geo
import app.updriver.core.LatLng
import app.updriver.core.RideRules
import app.updriver.data.Ride
import app.updriver.data.RoutePoint
import org.junit.Assert.assertEquals
import org.junit.Test

class StageKmTest {
    private val pts = (0..4).map { RoutePoint(shiftId = 1, lat = it * 0.01, lng = 0.0, t = it * 1000L) }
    private fun step(i: Int) = Geo.haversine(LatLng(pts[i - 1].lat, 0.0), LatLng(pts[i].lat, 0.0)) / 1000.0

    private fun ride(
        status: String, at: Long, boardedAt: Long? = null, endedAt: Long? = null, km: Double = 0.0
    ) = Ride(
        shiftId = 1, platform = "Uber", origin = "A", destination = "B",
        value = 0.0, km = km, minutes = 0, at = at, status = status,
        boardedAt = boardedAt, endedAt = endedAt
    )

    @Test
    fun kmBetweenCountsSegmentsInsideWindow() {
        assertEquals(step(2) + step(3), RideRules.kmBetween(pts, 1000L, 3000L), 1e-9)
    }

    @Test
    fun kmBetweenOpenWindowRunsToLastPoint() {
        assertEquals(step(4), RideRules.kmBetween(pts, 3000L, null), 1e-9)
    }

    @Test
    fun breakdownSplitsLivreBuscandoComPassageiro() {
        val r = ride(RideRules.CONCLUIDA, at = 1000L, boardedAt = 2000L, endedAt = 4000L)
        val total = (1..4).sumOf { step(it) }
        val bd = RideRules.breakdown(total, pts, listOf(r))
        assertEquals(step(1), bd.livre, 1e-9)
        assertEquals(step(2), bd.buscando, 1e-9)
        assertEquals(step(3) + step(4), bd.comPassageiro, 1e-9)
    }

    @Test
    fun openRideCountsUpToNow() {
        val r = ride(RideRules.EM_VIAGEM, at = 1000L, boardedAt = 2000L)
        val (b, c) = RideRules.rideStageKm(pts, r)
        assertEquals(step(2), b, 1e-9)
        assertEquals(step(3) + step(4), c, 1e-9)
    }

    @Test
    fun buscandoRideCountsLiveKm() {
        val r = ride(RideRules.BUSCANDO, at = 2000L)
        val (b, c) = RideRules.rideStageKm(pts, r)
        assertEquals(step(3) + step(4), b, 1e-9)
        assertEquals(0.0, c, 1e-9)
    }

    @Test
    fun cancelBeforeBoardingCountsOnlyBuscando() {
        val r = ride(RideRules.CANCELADA_PASSAGEIRO, at = 1000L, endedAt = 3000L)
        val (b, c) = RideRules.rideStageKm(pts, r)
        assertEquals(step(2) + step(3), b, 1e-9)
        assertEquals(0.0, c, 1e-9)
    }

    @Test
    fun legacyCompletedRideUsesReportedKm() {
        val r = ride(RideRules.CONCLUIDA, at = 0L, km = 7.5)
        val (b, c) = RideRules.rideStageKm(pts, r)
        assertEquals(0.0, b, 1e-9)
        assertEquals(7.5, c, 1e-9)
    }
}
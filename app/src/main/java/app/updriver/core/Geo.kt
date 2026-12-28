package app.updriver.core

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLng(val lat: Double, val lng: Double)

object Geo {
    fun haversine(a: LatLng, b: LatLng): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val la1 = Math.toRadians(a.lat)
        val la2 = Math.toRadians(b.lat)
        val h = sin(dLat / 2) * sin(dLat / 2) + cos(la1) * cos(la2) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * r * atan2(sqrt(h), sqrt(1 - h))
    }

    /** Regras de aceitação de passo GPS: precisão ruim, jitter parado e salto impossível. */
    fun acceptStep(prev: LatLng?, next: LatLng, accuracyM: Float, dtSec: Double): Boolean {
        if (accuracyM > 60f) return false
        if (prev == null) return true
        val d = haversine(prev, next)
        if (d < 3.0) return false
        if (d > 250.0 && dtSec < 10.0) return false
        if (dtSec > 0 && d / dtSec > 60.0) return false
        return true
    }

    private val SIM_ROUTE = listOf(
        LatLng(-23.5614, -46.6559),
        LatLng(-23.5629, -46.6544),
        LatLng(-23.5646, -46.6526),
        LatLng(-23.5662, -46.6508),
        LatLng(-23.5678, -46.6490),
        LatLng(-23.5694, -46.6472),
        LatLng(-23.5707, -46.6455),
        LatLng(-23.5695, -46.6440),
        LatLng(-23.5678, -46.6458),
        LatLng(-23.5660, -46.6477),
        LatLng(-23.5643, -46.6495),
        LatLng(-23.5627, -46.6513),
        LatLng(-23.5610, -46.6531),
        LatLng(-23.5598, -46.6548),
        LatLng(-23.5606, -46.6562)
    )

    private val simCum: DoubleArray
    private val simTotal: Double

    val routeLengthM: Double get() = simTotal

    init {
        val cum = DoubleArray(SIM_ROUTE.size)
        var acc = 0.0
        for (i in 1 until SIM_ROUTE.size) {
            acc += haversine(SIM_ROUTE[i - 1], SIM_ROUTE[i])
            cum[i] = acc
        }
        acc += haversine(SIM_ROUTE.last(), SIM_ROUTE.first())
        simCum = cum
        simTotal = acc
    }

    /** Posição simulada ao longo do circuito da Av. Paulista, looping contínuo. */
    fun simPoint(elapsedSec: Double, speedMs: Double): LatLng {
        val dist = (elapsedSec * speedMs) % simTotal
        for (i in 1 until SIM_ROUTE.size) {
            if (dist <= simCum[i]) {
                val segLen = simCum[i] - simCum[i - 1]
                val f = if (segLen > 0) (dist - simCum[i - 1]) / segLen else 0.0
                val a = SIM_ROUTE[i - 1]
                val b = SIM_ROUTE[i]
                return LatLng(a.lat + (b.lat - a.lat) * f, a.lng + (b.lng - a.lng) * f)
            }
        }
        val a = SIM_ROUTE.last()
        val b = SIM_ROUTE.first()
        val segLen = simTotal - simCum.last()
        val f = if (segLen > 0) (dist - simCum.last()) / segLen else 0.0
        return LatLng(a.lat + (b.lat - a.lat) * f, a.lng + (b.lng - a.lng) * f)
    }
}
package app.updriver.core

import app.updriver.R
import app.updriver.data.Ride
import app.updriver.data.RoutePoint

data class KmBreakdown(val livre: Double, val buscando: Double, val comPassageiro: Double)

object RideRules {
    const val BUSCANDO = "buscando"
    const val EM_VIAGEM = "em_viagem"
    const val CONCLUIDA = "concluida"
    const val CANCELADA_MOTORISTA = "cancelada_motorista"
    const val CANCELADA_PASSAGEIRO = "cancelada_passageiro"

    val ALL = listOf(BUSCANDO, EM_VIAGEM, CONCLUIDA, CANCELADA_MOTORISTA, CANCELADA_PASSAGEIRO)

    fun revenueOf(rides: List<Ride>): Double = rides.sumOf { it.value }
    fun completedCount(rides: List<Ride>): Int = rides.count { it.status == CONCLUIDA }
    fun isOpen(status: String): Boolean = status == BUSCANDO || status == EM_VIAGEM

    // 0 = estado que não é do app: a tela mostra o texto cru em vez de inventar rótulo.
    fun labelId(status: String): Int = when (status) {
        BUSCANDO -> R.string.ride_searching
        EM_VIAGEM -> R.string.status_trip
        CONCLUIDA -> R.string.ride_done
        CANCELADA_MOTORISTA -> R.string.ride_cancelled_driver
        CANCELADA_PASSAGEIRO -> R.string.ride_cancelled_passenger
        else -> 0
    }

    // Soma os passos GPS cujo instante cai em (from, to]; to = null conta até o último ponto.
    fun kmBetween(points: List<RoutePoint>, from: Long, to: Long?): Double {
        var km = 0.0
        for (i in 1 until points.size) {
            val t = points[i].t
            if (t > from && (to == null || t <= to)) {
                km += Geo.haversine(
                    LatLng(points[i - 1].lat, points[i - 1].lng),
                    LatLng(points[i].lat, points[i].lng)
                ) / 1000.0
            }
        }
        return km
    }

    fun rideStageKm(points: List<RoutePoint>, r: Ride): Pair<Double, Double> {
        if (r.boardedAt != null) {
            val to = if (isOpen(r.status)) null else r.endedAt
            return kmBetween(points, r.at, r.boardedAt) to kmBetween(points, r.boardedAt, to)
        }
        if (r.status == BUSCANDO) return kmBetween(points, r.at, null) to 0.0
        if (r.endedAt != null) return kmBetween(points, r.at, r.endedAt) to 0.0
        // Viagem antiga sem timestamps: o km informado é tratado como com passageiro.
        return if (r.status == CONCLUIDA) 0.0 to r.km else 0.0 to 0.0
    }

    fun breakdown(totalKm: Double, points: List<RoutePoint>, rides: List<Ride>): KmBreakdown {
        var buscando = 0.0
        var com = 0.0
        for (r in rides) {
            val (b, c) = rideStageKm(points, r)
            buscando += b
            com += c
        }
        return KmBreakdown(maxOf(0.0, totalKm - buscando - com), buscando, com)
    }
}
package app.updriver.core

import app.updriver.data.Offer
import app.updriver.data.Shift
import app.updriver.data.Vehicle

data class GainBasis(
    val fuelPerKm: Double,
    val fixedPerKm: Double,
    val avgShiftKm: Double
) {
    val perKm: Double get() = fuelPerKm + fixedPerKm
}

data class OfferGain(
    val perKm: Double,
    val perHour: Double,
    val cost: Double,
    val profit: Double
)

data class GainMargin(
    val minPerKm: Double = 1.50,
    val minPerHour: Double = 40.0,
    val greatPerHour: Double = 50.0,
    val relaxPerKm: Double = 1.40
)

object GainRules {
    const val FALLBACK_SHIFT_KM = 100.0
    private const val MONTH_MS = 30L * 86_400_000L

    // O fixo (seguro, financiamento, documentação) é rateado pelo km que o motorista realmente roda por turno.
    fun avgShiftKm(shifts: List<Shift>, now: Long = System.currentTimeMillis()): Double {
        val ended = shifts.filter { it.endAt != null && it.km > 0.01 }
        val recent = ended.filter { now - it.startAt <= MONTH_MS }
        val base = if (recent.isNotEmpty()) recent else ended
        return if (base.isEmpty()) FALLBACK_SHIFT_KM else base.sumOf { it.km } / base.size
    }

    fun basis(
        vehicle: Vehicle?, shifts: List<Shift>, now: Long = System.currentTimeMillis(),
        daysOffPerWeek: Int = 0, costShare: Int = 100
    ): GainBasis {
        val v = vehicle ?: Vehicle()
        val consumo = if (v.consumoKmL > 0.01) v.consumoKmL else 12.5
        val avg = avgShiftKm(shifts, now)
        return GainBasis(v.fuelPrice / consumo, v.fixedDaily(daysOffPerWeek, costShare) / avg, avg)
    }

    fun gain(o: Offer, basis: GainBasis): OfferGain =
        gain(o.value, o.kmPickup, o.kmTrip, o.minPickup, o.minTrip, basis)

    fun gain(value: Double, kmPickup: Double, kmTrip: Double, minPickup: Int, minTrip: Int, basis: GainBasis): OfferGain {
        val km = kmPickup + kmTrip
        val minutes = minPickup + minTrip
        val cost = km * basis.perKm
        return OfferGain(
            perKm = if (km > 0.01) value / km else 0.0,
            perHour = if (minutes > 0) value * 60.0 / minutes else 0.0,
            cost = cost,
            profit = value - cost
        )
    }

    // Regra do motorista: dois mínimos juntos; hora excelente abre exceção para km menor.
    fun accept(gain: OfferGain, m: GainMargin): Boolean =
        (gain.perKm >= m.minPerKm && gain.perHour >= m.minPerHour) ||
            (gain.perHour >= m.greatPerHour && gain.perKm >= m.relaxPerKm)
}
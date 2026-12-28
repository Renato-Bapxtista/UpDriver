package app.updriver.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class User(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gid: String = "",
    val name: String,
    val email: String,
    val phone: String = "",
    val city: String = "",
    val passHash: String,
    val salt: String,
    val goalDaily: Double = 600.0,
    val daysOffPerWeek: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vehicles")
data class Vehicle(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gid: String = "",
    val model: String = "",
    val year: Int = 2020,
    val plate: String = "",
    val fuelType: String = "Gasolina",
    val consumoKmL: Double = 12.5,
    val fuelPrice: Double = 6.29,
    val odometer: Double = 0.0,
    val ownerUserId: Long = 0,
    val insuranceMonthly: Double = 0.0,
    val financingMonthly: Double = 0.0,
    val docsYearly: Double = 0.0,
    val otherMonthly: Double = 0.0
) {
    // Rateio pelos dias trabalhados: com folga semanal, o mês tem menos dias de trabalho.
    // costShare é a fatia do custo fixo que o dono atribuiu a este motorista (0 a 100).
    fun fixedDaily(daysOffPerWeek: Int = 0, costShare: Int = 100): Double {
        val workFraction = (7 - daysOffPerWeek.coerceIn(0, 6)) / 7.0
        val full = (insuranceMonthly / 30.0 + financingMonthly / 30.0 + docsYearly / 365.0 + otherMonthly / 30.0) / workFraction
        return full * costShare.coerceIn(0, 100) / 100.0
    }
}

@Entity(tableName = "vehicle_drivers", primaryKeys = ["vehicleId", "userId"])
data class VehicleDriver(
    val vehicleId: Long,
    val userId: Long,
    val gid: String = "",
    val costShare: Int = 100
)

// Motorista vinculado a um veículo junto com a fatia do custo fixo definida pelo proprietário.
data class DriverShare(@Embedded val user: User, val costShare: Int)

@Entity(tableName = "change_log")
data class ChangeLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tableName: String,
    val rowId: Long,
    val op: String,
    val at: Long = System.currentTimeMillis(),
    val before: String? = null,
    val undone: Boolean = false,
    val batch: String? = null,
    val gid: String = "",
    val device: String = "",
    val actorGid: String = ""
)

@Entity(tableName = "shifts")
data class Shift(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gid: String = "",
    val userId: Long = 0,
    val vehicleId: Long = 0,
    val date: String,
    val startAt: Long,
    val endAt: Long? = null,
    val km: Double = 0.0,
    val revenue: Double = 0.0,
    val fuelCost: Double = 0.0,
    val otherCost: Double = 0.0,
    val rides: Int = 0,
    val onlineSec: Int = 0,
    val tripSec: Int = 0,
    val pausedSec: Int = 0,
    val odoStart: Double? = null,
    val odoEnd: Double? = null,
    val gpsMode: String = "gps",
    val note: String = ""
) {
    val totalSec: Int get() = onlineSec + tripSec + pausedSec
    val profit: Double get() = revenue - fuelCost - otherCost
    val costPerKm: Double get() = if (km > 0.01) (fuelCost + otherCost) / km else 0.0
    val revenuePerKm: Double get() = if (km > 0.01) revenue / km else 0.0
    val isActive: Boolean get() = endAt == null
}

@Entity(tableName = "points")
data class RoutePoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gid: String = "",
    val shiftId: Long,
    val lat: Double,
    val lng: Double,
    val t: Long
)

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gid: String = "",
    val userId: Long = 0,
    val date: String,
    val category: String,
    val description: String,
    val amount: Double,
    val shiftId: Long? = null,
    val liters: Double? = null,
    val pricePerLiter: Double? = null,
    val station: String = ""
)

@Entity(tableName = "rides")
data class Ride(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gid: String = "",
    val shiftId: Long,
    val platform: String,
    val origin: String,
    val destination: String,
    val value: Double,
    val km: Double,
    val minutes: Int,
    val at: Long,
    val status: String = "concluida",
    val boardedAt: Long? = null,
    val endedAt: Long? = null
)

// Captura local da tela de oferta (Uber/99/inDrive); não sincroniza entre aparelhos.
@Entity(tableName = "offers")
data class Offer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val shiftId: Long,
    val platform: String,
    val value: Double,
    val kmPickup: Double,
    val kmTrip: Double,
    val minPickup: Int,
    val minTrip: Int,
    val origin: String,
    val destination: String,
    val rating: Double? = null,
    val at: Long,
    val registeredRideId: Long? = null
)

@Entity(tableName = "maintenance")
data class Maintenance(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gid: String = "",
    val vehicleId: Long = 0,
    val title: String,
    val dueKm: Double? = null,
    val dueDate: String? = null,
    val done: Boolean = false,
    val cost: Double = 0.0
)
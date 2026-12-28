package app.updriver.ui

import android.net.Uri
import app.updriver.core.ActiveState
import app.updriver.core.GainBasis
import app.updriver.core.GainMargin
import app.updriver.core.Peer
import app.updriver.core.SyncUi
import app.updriver.data.ChangeLog
import app.updriver.data.Expense
import app.updriver.data.Maintenance
import app.updriver.data.Offer
import app.updriver.data.PrefsState
import app.updriver.data.Ride
import app.updriver.data.RoutePoint
import app.updriver.data.Shift
import app.updriver.data.User
import app.updriver.data.Vehicle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

// Contrato consumido pelas telas: o ViewModel real e o ViewModel de preview (@Preview) o implementam.
interface ScreenVm {
    val prefs: StateFlow<PrefsState>
    val active: StateFlow<ActiveState?>
    val sync: SyncUi
    fun syncWith(peer: Peer)
    val user: StateFlow<User?>
    val vehicles: StateFlow<List<Vehicle>>
    val vehicle: StateFlow<Vehicle?>
    val drivers: StateFlow<List<User>>
    /** userId -> porcentagem do custo fixo do veículo atual que cada motorista paga (definida pelo dono). */
    val costShares: StateFlow<Map<Long, Int>>
    val shifts: StateFlow<List<Shift>>
    val offers: StateFlow<List<Offer>>
    val gainBasis: StateFlow<GainBasis>
    val gainMargin: StateFlow<GainMargin>
    val expenses: StateFlow<List<Expense>>
    val maintenance: StateFlow<List<Maintenance>>
    val route: StateFlow<String>
    val authError: StateFlow<String?>
    val demoExists: StateFlow<Boolean>
    val snack: SharedFlow<Snack>
    fun navigate(r: String)
    fun pointsFlow(shiftId: Long): Flow<List<RoutePoint>>
    fun ridesFlow(shiftId: Long): Flow<List<Ride>>
    fun toast(msg: String)
    fun hasLocationPermission(): Boolean
    fun login(email: String, password: String)
    fun register(name: String, email: String, city: String, password: String)
    fun logout()
    fun startShift(odoStart: Double?)
    fun ensureShiftService()
    fun setStatus(status: String)
    fun startRide(platform: String, origin: String, destination: String)
    fun advanceRide(rideId: Long)
    fun completeRide(rideId: Long, value: Double, km: Double, minutes: Int)
    fun cancelRide(rideId: Long, byPassenger: Boolean, fee: Double)
    fun registerOffer(o: Offer)
    fun deleteOffer(id: Long)
    fun editRide(r: Ride)
    fun deleteRide(id: Long)
    fun addShiftExpense(category: String, description: String, amount: Double, liters: Double? = null, pricePerLiter: Double? = null, station: String = "")
    fun endShift(revenue: Double, odoEnd: Double?, note: String)
    fun deleteShift(id: Long)
    fun addExpense(date: String, category: String, description: String, amount: Double, shiftId: Long?, liters: Double? = null, pricePerLiter: Double? = null, station: String = "", parcelas: Int = 1)
    fun updateExpense(e: Expense)
    fun deleteExpense(id: Long)
    fun addMaintenance(title: String, dueKm: Double?, dueDate: String?)
    fun toggleMaintenance(m: Maintenance)
    fun deleteMaintenance(id: Long)
    fun selectVehicle(id: Long)
    fun addVehicle(model: String, year: Int, plate: String, fuelType: String, consumoKmL: Double, fuelPrice: Double, odometer: Double, insuranceMonthly: Double = 0.0, financingMonthly: Double = 0.0, docsYearly: Double = 0.0, otherMonthly: Double = 0.0)
    fun updateVehicle(v: Vehicle)
    fun shareVehicle(email: String, percent: Int)
    fun unshareVehicle(userId: Long)
    fun saveCostShares(shares: Map<Long, Int>)
    val history: StateFlow<List<ChangeLog>>
    fun canUndo(e: ChangeLog): Boolean
    fun undo(changeId: Long)
    fun updateProfile(name: String, email: String, city: String, phone: String)
    fun setDaysOffPerWeek(days: Int)
    fun setTheme(dark: Boolean)
    fun setGoal(v: Double)
    fun setNotifications(on: Boolean)
    fun setShiftFilter(f: String)
    fun setExpMonth(offset: Int)
    fun setExpCategory(c: String)
    fun setMargin(perKm: Double, perHour: Double, greatHour: Double, relaxKm: Double)
    fun exportBackup(uri: Uri)
    fun importBackup(uri: Uri)
    fun resetDemo()
}

// Fatia do custo fixo do veículo que cada motorista paga; 100 enquanto o dono não dividir.
fun Map<Long, Int>.shareOf(userId: Long?): Int = (this[userId ?: 0L] ?: 100).coerceIn(0, 100)
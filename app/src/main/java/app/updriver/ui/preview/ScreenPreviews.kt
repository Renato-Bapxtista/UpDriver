package app.updriver.ui.preview

import android.net.Uri
import androidx.compose.runtime.Composable
import app.updriver.core.ActiveState
import app.updriver.core.GainBasis
import app.updriver.core.GainMargin
import app.updriver.core.GainRules
import app.updriver.core.Peer
import app.updriver.core.RideRules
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
import app.updriver.ui.ScreenVm
import app.updriver.ui.Snack
import app.updriver.ui.theme.UpDriverTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate

// Dados de exemplo só para o preview do Android Studio: nada aqui toca banco ou rede.
object PreviewData {
    val now: Long = System.currentTimeMillis()
    val today: String = LocalDate.now().toString()
    val user = User(
        id = 1, name = "Renato Souza", email = "renato@updriver.app", phone = "(11) 98765-4321",
        city = "Várzea Paulista, SP", passHash = "", salt = "", goalDaily = 300.0
    )
    val other = User(id = 2, name = "Ana Lima", email = "ana@updriver.app", city = "Jundiaí, SP", passHash = "", salt = "")
    val vehicle = Vehicle(
        id = 1, model = "Honda Civic", year = 2020, plate = "ABC-1234", fuelType = "Gasolina",
        consumoKmL = 12.5, fuelPrice = 6.29, odometer = 58420.0, ownerUserId = 1,
        insuranceMonthly = 180.0, financingMonthly = 900.0, docsYearly = 1200.0
    )
    val rideDone = Ride(
        id = 1, shiftId = 4, platform = "Uber", origin = "Av. Paulista, 1500", destination = "Rua Augusta, 900",
        value = 23.59, km = 19.2, minutes = 32, at = now - 90 * 60_000,
        status = RideRules.CONCLUIDA, boardedAt = now - 80 * 60_000, endedAt = now - 55 * 60_000
    )
    val rideLive = Ride(
        id = 2, shiftId = 4, platform = "99", origin = "Shopping Jundiaí", destination = "Vila Rami",
        value = 31.40, km = 14.6, minutes = 26, at = now - 25 * 60_000,
        status = RideRules.EM_VIAGEM, boardedAt = now - 18 * 60_000
    )
    val shifts = listOf(
        Shift(id = 4, userId = 1, vehicleId = 1, date = today, startAt = now - 3 * 3_600_000, km = 86.4, revenue = 147.9, fuelCost = 45.2, otherCost = 25.0, rides = 2, onlineSec = 5400, tripSec = 4200, pausedSec = 600, odoStart = 58333.6),
        Shift(id = 3, userId = 1, vehicleId = 1, date = LocalDate.now().minusDays(1).toString(), startAt = now - 27 * 3_600_000, endAt = now - 19 * 3_600_000, km = 244.0, revenue = 412.30, fuelCost = 128.0, otherCost = 32.0, rides = 14, onlineSec = 14400, tripSec = 12600, pausedSec = 1800),
        Shift(id = 2, userId = 1, vehicleId = 1, date = LocalDate.now().minusDays(2).toString(), startAt = now - 51 * 3_600_000, endAt = now - 44 * 3_600_000, km = 198.5, revenue = 356.80, fuelCost = 104.0, otherCost = 28.0, rides = 12, onlineSec = 12600, tripSec = 10800, pausedSec = 1200),
        Shift(id = 1, userId = 1, vehicleId = 1, date = LocalDate.now().minusDays(4).toString(), startAt = now - 99 * 3_600_000, endAt = now - 92 * 3_600_000, km = 176.2, revenue = 298.40, fuelCost = 92.5, otherCost = 22.0, rides = 10, onlineSec = 10800, tripSec = 9000, pausedSec = 900)
    )
    val active = ActiveState(
        shiftId = 4, userId = 1, vehicleId = 1, date = today, startAt = now - 3 * 3_600_000,
        status = "online", km = 86.4, onlineSec = 5400, tripSec = 4200, pausedSec = 600,
        rides = listOf(rideDone, rideLive), revenue = 147.9, fuelSpent = 45.2, otherSpent = 25.0,
        odoStart = 58333.6, accuracy = 8f, gpsAvailable = true
    )
    val offers = listOf(
        Offer(id = 1, shiftId = 4, platform = "Uber", value = 39.85, kmPickup = 4.0, kmTrip = 14.0, minPickup = 8, minTrip = 26, origin = "Av. Nove de Julho, 1200", destination = "Rua do Rosário, 45", rating = 4.95, at = now - 6 * 60_000),
        Offer(id = 2, shiftId = 4, platform = "99", value = 12.18, kmPickup = 4.8, kmTrip = 5.1, minPickup = 10, minTrip = 11, origin = "R. Bom Jesus de Pirapora", destination = "Avenida Nações Unidas, 2096", rating = 4.95, at = now - 14 * 60_000, registeredRideId = null)
    )
    val expenses = listOf(
        Expense(id = 1, userId = 1, date = today, category = "combustivel", description = "Gasolina comum", amount = 45.2, shiftId = 4, liters = 7.18, pricePerLiter = 6.29, station = "Shell Centro"),
        Expense(id = 2, userId = 1, date = today, category = "alimentacao", description = "Almoço", amount = 25.0, shiftId = 4),
        Expense(id = 3, userId = 1, date = LocalDate.now().minusDays(2).toString(), category = "manutencao", description = "Troca de óleo (1/3)", amount = 120.0),
        Expense(id = 4, userId = 1, date = LocalDate.now().minusDays(6).toString(), category = "combustivel", description = "Gasolina comum", amount = 132.0, liters = 21.0, pricePerLiter = 6.29, station = "Ipiranga")
    )
    val maintenance = listOf(
        Maintenance(id = 1, vehicleId = 1, title = "Troca de óleo", dueKm = 60000.0, done = false),
        Maintenance(id = 2, vehicleId = 1, title = "Revisão de freios", dueDate = LocalDate.now().plusDays(20).toString(), done = false),
        Maintenance(id = 3, vehicleId = 1, title = "Alinhamento e balanceamento", done = true)
    )
    val points = listOf(
        RoutePoint(shiftId = 4, lat = -23.2105, lng = -46.8280, t = now - 3 * 3_600_000),
        RoutePoint(shiftId = 4, lat = -23.2140, lng = -46.8320, t = now - 2 * 3_600_000),
        RoutePoint(shiftId = 4, lat = -23.2190, lng = -46.8390, t = now - 3_600_000),
        RoutePoint(shiftId = 4, lat = -23.2230, lng = -46.8450, t = now - 1_800_000)
    )
    // Divisão do custo fixo que o dono definiu para cada motorista do carro.
    val shares = mapOf(1L to 60, 2L to 40)
    val history = listOf(
        ChangeLog(id = 1, tableName = "expenses", rowId = 1, op = "insert", at = now - 40 * 60_000),
        ChangeLog(id = 2, tableName = "rides", rowId = 1, op = "update", at = now - 70 * 60_000),
        ChangeLog(id = 3, tableName = "shifts", rowId = 3, op = "insert", at = now - 19 * 3_600_000, undone = true)
    )
}

class PreviewVm(
    loggedIn: Boolean = true,
    withActive: Boolean = true
) : ScreenVm {
    private val d = PreviewData
    override val prefs = MutableStateFlow(PrefsState(currentUserId = if (loggedIn) 1 else 0, currentVehicleId = 1))
    override val active = MutableStateFlow(if (withActive) d.active else null)
    override val sync = object : SyncUi {
        override val serverOn = MutableStateFlow(true)
        override val peers = MutableStateFlow(listOf(Peer("192.168.0.12", 4567, "Celular da Ana", true)))
        override val status = MutableStateFlow("Servidor ativo · aguardando aparelhos")
        override val pairingCode = "7F2A-9C41-B08D-5E63"
        override val accepting = true
        override val keyRotated = false
        override fun startServer() {}
        override fun stopServer() {}
        override fun setAccepting(on: Boolean) {}
        override fun normalizeCode(raw: String): String? =
            raw.uppercase().filter { it in "0123456789ABCDEF" }.let { if (it.length == 16) it.chunked(4).joinToString("-") else null }
        override fun ackKeyRotation() {}
        override fun startDiscovery() {}
        override fun stopDiscovery() {}
        override fun addManualPeer(host: String, port: Int, key: String, name: String) {}
        override fun forgetPeer(addr: String) {}
    }
    override fun syncWith(peer: Peer) {}
    override val user = MutableStateFlow(if (loggedIn) d.user else null)
    override val vehicles = MutableStateFlow(listOf(d.vehicle))
    override val vehicle = MutableStateFlow(d.vehicle)
    override val drivers = MutableStateFlow(listOf(d.user, d.other))
    override val costShares = MutableStateFlow(d.shares)
    override val shifts = MutableStateFlow(d.shifts)
    override val offers = MutableStateFlow(d.offers)
    override val gainBasis: StateFlow<GainBasis> = MutableStateFlow(
        GainRules.basis(d.vehicle, d.shifts, daysOffPerWeek = d.user.daysOffPerWeek, costShare = d.shares.getValue(1L))
    )
    override val gainMargin = MutableStateFlow(GainMargin())
    override val expenses = MutableStateFlow(d.expenses)
    override val maintenance = MutableStateFlow(d.maintenance)
    override val route = MutableStateFlow("dashboard")
    override val authError = MutableStateFlow<String?>(null)
    override val demoExists = MutableStateFlow(true)
    override val snack: SharedFlow<Snack> = MutableSharedFlow()
    override fun navigate(r: String) { route.value = r }
    override fun pointsFlow(shiftId: Long): Flow<List<RoutePoint>> = flowOf(d.points)
    override fun ridesFlow(shiftId: Long): Flow<List<Ride>> = flowOf(d.active.rides)
    override fun toast(msg: String) {}
    override fun hasLocationPermission(): Boolean = true
    override fun login(email: String, password: String) {}
    override fun register(name: String, email: String, city: String, password: String) {}
    override fun logout() {}
    override fun startShift(odoStart: Double?) {}
    override fun ensureShiftService() {}
    override fun setStatus(status: String) {}
    override fun startRide(platform: String, origin: String, destination: String) {}
    override fun advanceRide(rideId: Long) {}
    override fun completeRide(rideId: Long, value: Double, km: Double, minutes: Int) {}
    override fun cancelRide(rideId: Long, byPassenger: Boolean, fee: Double) {}
    override fun registerOffer(o: Offer) {}
    override fun deleteOffer(id: Long) {}
    override fun editRide(r: Ride) {}
    override fun deleteRide(id: Long) {}
    override fun addShiftExpense(category: String, description: String, amount: Double, liters: Double?, pricePerLiter: Double?, station: String) {}
    override fun endShift(revenue: Double, odoEnd: Double?, note: String) {}
    override fun deleteShift(id: Long) {}
    override fun addExpense(date: String, category: String, description: String, amount: Double, shiftId: Long?, liters: Double?, pricePerLiter: Double?, station: String, parcelas: Int) {}
    override fun updateExpense(e: Expense) {}
    override fun deleteExpense(id: Long) {}
    override fun addMaintenance(title: String, dueKm: Double?, dueDate: String?) {}
    override fun toggleMaintenance(m: Maintenance) {}
    override fun deleteMaintenance(id: Long) {}
    override fun selectVehicle(id: Long) {}
    override fun addVehicle(model: String, year: Int, plate: String, fuelType: String, consumoKmL: Double, fuelPrice: Double, odometer: Double, insuranceMonthly: Double, financingMonthly: Double, docsYearly: Double, otherMonthly: Double) {}
    override fun updateVehicle(v: Vehicle) {}
    override fun shareVehicle(email: String, percent: Int) {}
    override fun unshareVehicle(userId: Long) {}
    override fun saveCostShares(shares: Map<Long, Int>) {}
    override val history = MutableStateFlow(d.history)
    override fun canUndo(e: ChangeLog): Boolean = !e.undone
    override fun undo(changeId: Long) {}
    override fun updateProfile(name: String, email: String, city: String, phone: String) {}
    override fun setDaysOffPerWeek(days: Int) {}
    override fun setTheme(dark: Boolean) { prefs.value = prefs.value.copy(themeDark = dark) }
    override fun setGoal(v: Double) {}
    override fun setNotifications(on: Boolean) { prefs.value = prefs.value.copy(notifications = on) }
    override fun setShiftFilter(f: String) { prefs.value = prefs.value.copy(shiftFilter = f) }
    override fun setExpMonth(offset: Int) { prefs.value = prefs.value.copy(expMonthOffset = offset) }
    override fun setExpCategory(c: String) { prefs.value = prefs.value.copy(expCategory = c) }
    override fun setMargin(perKm: Double, perHour: Double, greatHour: Double, relaxKm: Double) {}
    override fun exportBackup(uri: Uri) {}
    override fun importBackup(uri: Uri) {}
    override fun resetDemo() {}
}

@Composable
internal fun PreviewFrame(content: @Composable () -> Unit) {
    UpDriverTheme(dark = true) { content() }
}

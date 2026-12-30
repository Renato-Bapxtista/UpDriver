package app.updriver.ui
import app.updriver.R
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.updriver.UpDriverApp
import app.updriver.core.ActiveState
import app.updriver.core.CostRules
import app.updriver.core.GainBasis
import app.updriver.core.GainMargin
import app.updriver.core.GainRules
import app.updriver.data.DemoStore
import app.updriver.data.Expense
import app.updriver.data.Maintenance
import app.updriver.data.PrefsState
import app.updriver.data.Repo
import app.updriver.data.RoutePoint
import app.updriver.data.Ride
import app.updriver.data.Shift
import app.updriver.data.User
import app.updriver.data.Vehicle
import app.updriver.service.ShiftService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class Snack(val message: String, val actionLabel: String? = null, val action: (() -> Unit)? = null)

@OptIn(ExperimentalCoroutinesApi::class)
class UpDriverViewModel(private val app: UpDriverApp) : ViewModel(), ScreenVm {
    private val repo = app.repo
    private val engine = app.engine

    override val prefs: StateFlow<PrefsState> = app.prefs.state
    override val active: StateFlow<ActiveState?> = engine.state
    override val sync: app.updriver.core.SyncUi get() = app.sync

    override fun syncWith(peer: app.updriver.core.Peer) {
        app.sync.syncWith(peer) { r ->
            if (r.error != null) toast(app.getString(R.string.msg_sync_failed, r.error))
            else {
                engine.resyncExpenses()
                engine.resyncRides()
                viewModelScope.launch { _demoExists.value = repo.users.userByGid(DemoStore.DEMO_USER_GID) != null }
                toast(app.getString(R.string.msg_sync_done, r.applied, r.sent))
            }
        }
    }

    private val userIdFlow = prefs.map { it.currentUserId }

    override val user: StateFlow<User?> =
        userIdFlow.flatMapLatest { repo.users.userFlow(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    override val vehicles: StateFlow<List<Vehicle>> =
        userIdFlow.flatMapLatest { repo.vehicles.vehiclesFor(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    override val vehicle: StateFlow<Vehicle?> =
        combine(vehicles, prefs.map { it.currentVehicleId }) { list, selected ->
            list.firstOrNull { it.id == selected } ?: list.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    private val linked = vehicle.flatMapLatest { v -> if (v == null) flowOf(emptyList()) else repo.vehicles.driversFor(v.id) }
    override val drivers: StateFlow<List<User>> =
        linked.map { list -> list.map { it.user } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    override val costShares: StateFlow<Map<Long, Int>> =
        linked.map { list -> list.associate { it.user.id to it.costShare } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    override val shifts: StateFlow<List<Shift>> =
        userIdFlow.flatMapLatest { repo.shifts.shiftsFor(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    override val offers: StateFlow<List<app.updriver.data.Offer>> =
        active.flatMapLatest { a ->
            if (a == null) repo.offers.offersFlow(0L)
            else combine(repo.offers.offersFlow(a.shiftId), repo.offers.offersFlow(0L)) { s, o -> (s + o).sortedByDescending { it.at } }
        }
            // Registrada como viagem, a oferta sai da lista: fica só no turno, com o print dela.
            .map { list -> list.filter { it.registeredRideId == null } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    override val gainBasis: StateFlow<GainBasis> =
        combine(vehicle, shifts, user, costShares) { v, s, u, sh ->
            GainRules.basis(v, s, daysOffPerWeek = u?.daysOffPerWeek ?: 0, costShare = sh[u?.id ?: 0L] ?: 100)
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GainRules.basis(null, emptyList()))
    override val gainMargin: StateFlow<GainMargin> =
        prefs.map { GainMargin(it.marginPerKm, it.marginPerHour, it.marginGreatHour, it.marginRelaxKm) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GainMargin())
    override val expenses: StateFlow<List<Expense>> =
        userIdFlow.flatMapLatest { repo.costs.expensesFor(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    override val maintenance: StateFlow<List<Maintenance>> =
        vehicle.flatMapLatest { v -> if (v == null) flowOf(emptyList()) else repo.costs.maintenanceFor(v.id) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _route = MutableStateFlow(if (prefs.value.currentUserId != 0L) "dashboard" else "login")
    override val route: StateFlow<String> = _route.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    override val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _demoExists = MutableStateFlow(false)
    override val demoExists: StateFlow<Boolean> = _demoExists.asStateFlow()

    private val _snack = MutableSharedFlow<Snack>(extraBufferCapacity = 8)
    override val snack = _snack.asSharedFlow()

    init {
        viewModelScope.launch { _demoExists.value = repo.users.userByGid(DemoStore.DEMO_USER_GID) != null }
        viewModelScope.launch {
            engine.events.collect { _snack.emit(Snack(it)) }
        }
    }

    override fun navigate(r: String) {
        _route.value = r
    }

    override fun pointsFlow(shiftId: Long) = repo.shifts.pointsFlow(shiftId)
    override fun ridesFlow(shiftId: Long) = repo.shifts.ridesFlow(shiftId)

    override fun toast(msg: String) {
        viewModelScope.launch { _snack.emit(Snack(msg)) }
    }

    override fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(app, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(app, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    override fun login(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _authError.value = app.getString(R.string.login_err_empty)
            return
        }
        viewModelScope.launch {
            val u = repo.users.authenticate(email, password)
            if (u == null) {
                _authError.value = app.getString(R.string.login_err_invalid)
            } else {
                enterAccount(u.id)
            }
        }
    }

    override fun register(name: String, email: String, city: String, password: String) {
        if (name.isBlank() || email.isBlank() || password.length < 4) {
            _authError.value = app.getString(R.string.login_err_register)
            return
        }
        if (!email.contains("@")) {
            _authError.value = app.getString(R.string.login_err_email)
            return
        }
        viewModelScope.launch {
            val u = repo.users.createUser(name, email, city.ifBlank { app.getString(R.string.login_city_hint) }, "", password)
            if (u == null) {
                _authError.value = app.getString(R.string.login_err_taken)
            } else {
                enterAccount(u.id)
            }
        }
    }

    private suspend fun enterAccount(userId: Long) {
        repo.actorGid = repo.users.userById(userId)?.gid ?: ""
        val firstVehicle = repo.vehicles.vehiclesListFor(userId).firstOrNull()?.id ?: 0
        app.prefs.update { it.copy(currentUserId = userId, currentVehicleId = firstVehicle) }
        _authError.value = null
        navigate("dashboard")
    }

    override fun logout() {
        repo.actorGid = ""
        app.prefs.update { it.copy(currentUserId = 0, currentVehicleId = 0) }
        navigate("login")
    }

    override fun startShift(odoStart: Double?) {
        val v = vehicle.value
        if (v == null) {
            toast(app.getString(R.string.msg_no_vehicle_shift))
            navigate("vehicle")
            return
        }
        engine.start(prefs.value.currentUserId, v.id, odoStart)
        if (hasLocationPermission()) ShiftService.start(app)
        navigate("active")
    }

    override fun ensureShiftService() {
        if (active.value != null && hasLocationPermission()) ShiftService.start(app)
    }

    override fun setStatus(status: String) = engine.setStatus(status)

    override fun startRide(platform: String, origin: String, destination: String) {
        engine.startRide(platform, origin, destination)
        toast(app.getString(R.string.msg_ride_started))
    }

    override fun advanceRide(rideId: Long) {
        engine.advanceRide(rideId)
        toast(app.getString(R.string.msg_ride_boarded))
    }

    override fun completeRide(rideId: Long, value: Double, km: Double, minutes: Int) {
        engine.completeRide(rideId, value, km, minutes)
        toast(app.getString(R.string.msg_ride_done, Fmt.brl(value)))
    }

    override fun cancelRide(rideId: Long, byPassenger: Boolean, fee: Double) {
        engine.cancelRide(rideId, byPassenger, fee)
        toast(
            if (byPassenger) app.getString(R.string.msg_ride_cancelled_by_passenger, Fmt.brl(fee))
            else app.getString(R.string.msg_ride_cancelled_by_driver)
        )
    }

    override fun registerOffer(o: app.updriver.data.Offer) {
        if (active.value == null) {
            toast(app.getString(R.string.msg_open_shift_to_register))
            return
        }
        engine.registerOffer(o.id)
        toast(app.getString(R.string.msg_ride_registered, Fmt.brl(o.value)))
    }

    override fun deleteOffer(id: Long) {
        viewModelScope.launch {
            repo.offers.deleteOffer(id)
            toast(app.getString(R.string.msg_offer_deleted))
        }
    }


    override fun editRide(r: Ride) {
        viewModelScope.launch {
            val cid = repo.shifts.updateRide(r)
            if (active.value?.shiftId == r.shiftId) engine.resyncRides()
            _snack.emit(Snack(app.getString(R.string.msg_ride_updated), app.getString(R.string.common_undo)) { undo(cid) })
        }
    }

    override fun deleteRide(id: Long) {
        viewModelScope.launch {
            val r = repo.shifts.rideById(id) ?: return@launch
            val cid = repo.shifts.deleteRide(id)
            if (active.value?.shiftId == r.shiftId) engine.resyncRides()
            _snack.emit(Snack(app.getString(R.string.msg_ride_deleted), app.getString(R.string.common_undo)) { undo(cid) })
        }
    }

    override fun addShiftExpense(category: String, description: String, amount: Double, liters: Double?, pricePerLiter: Double?, station: String) {
        engine.addShiftExpense(category, description, amount, liters, pricePerLiter, station)
        toast(app.getString(R.string.msg_expense_logged, Fmt.brl(amount)))
    }

    override fun endShift(revenue: Double, odoEnd: Double?, note: String) {
        engine.end(revenue, odoEnd, note) { row ->
            viewModelScope.launch(Dispatchers.Main) {
                ShiftService.stop(app)
                _snack.emit(Snack(app.getString(R.string.msg_shift_ended, Fmt.brl(row.profit))))
                navigate("dashboard")
            }
        }
    }

    override fun deleteShift(id: Long) {
        viewModelScope.launch {
            val s = repo.shifts.shiftById(id) ?: return@launch
            val cid = repo.shifts.deleteShiftCascade(id)
            _snack.emit(
                Snack(app.getString(R.string.msg_shift_deleted, Fmt.dateShort(s.date)), app.getString(R.string.common_undo)) { undo(cid) }
            )
        }
    }

    override fun addExpense(date: String, category: String, description: String, amount: Double, shiftId: Long?, liters: Double?, pricePerLiter: Double?, station: String, parcelas: Int) {
        viewModelScope.launch {
            val cid = if (parcelas > 1) {
                repo.costs.insertExpenses(
                    CostRules.installments(prefs.value.currentUserId, date, category, description, amount, parcelas)
                )
            } else {
                repo.costs.insertExpense(
                    Expense(
                        userId = prefs.value.currentUserId, date = date, category = category,
                        description = description, amount = amount, shiftId = shiftId,
                        liters = liters, pricePerLiter = pricePerLiter, station = station
                    )
                )
            }
            if (parcelas == 1 && category == "combustivel" && pricePerLiter != null && pricePerLiter > 0) {
                vehicle.value?.let { v -> repo.vehicles.updateVehicle(v.copy(fuelPrice = pricePerLiter)) }
            }
            repo.costs.reconcileShiftCosts(date, prefs.value.currentUserId)
            engine.resyncExpenses()
            _snack.emit(
                Snack(
                    if (parcelas > 1) app.getString(R.string.msg_expense_parcelled, parcelas)
                    else app.getString(R.string.msg_expense_added, Fmt.brl(amount)),
                    app.getString(R.string.common_undo)
                ) { undo(cid) }
            )
        }
    }

    override fun updateExpense(e: Expense) {
        viewModelScope.launch {
            val oldDate = repo.costs.expenseById(e.id)?.date
            val cid = repo.costs.updateExpense(e)
            repo.costs.reconcileShiftCosts(e.date, e.userId)
            if (oldDate != null && oldDate != e.date) repo.costs.reconcileShiftCosts(oldDate, e.userId)
            engine.resyncExpenses()
            _snack.emit(Snack(app.getString(R.string.msg_expense_updated), app.getString(R.string.common_undo)) { undo(cid) })
        }
    }

    override fun deleteExpense(id: Long) {
        viewModelScope.launch {
            val e = repo.costs.expenseById(id) ?: return@launch
            val cid = repo.costs.deleteExpense(id)
            repo.costs.reconcileShiftCosts(e.date, e.userId)
            engine.resyncExpenses()
            _snack.emit(Snack(app.getString(R.string.msg_expense_deleted), app.getString(R.string.common_undo)) { undo(cid) })
        }
    }

    override fun addMaintenance(title: String, dueKm: Double?, dueDate: String?) {
        val v = vehicle.value
        if (v == null) {
            toast(app.getString(R.string.msg_no_vehicle_maintenance))
            return
        }
        viewModelScope.launch {
            val cid = repo.costs.insertMaintenance(Maintenance(vehicleId = v.id, title = title, dueKm = dueKm, dueDate = dueDate))
            _snack.emit(Snack(app.getString(R.string.msg_maintenance_added), app.getString(R.string.common_undo)) { undo(cid) })
        }
    }

    override fun toggleMaintenance(m: Maintenance) {
        viewModelScope.launch {
            val cid = repo.costs.updateMaintenance(m.copy(done = !m.done))
            _snack.emit(Snack(app.getString(R.string.msg_maintenance_updated), app.getString(R.string.common_undo)) { undo(cid) })
        }
    }

    override fun deleteMaintenance(id: Long) {
        viewModelScope.launch {
            val cid = repo.costs.deleteMaintenance(id)
            _snack.emit(Snack(app.getString(R.string.msg_maintenance_deleted), app.getString(R.string.common_undo)) { undo(cid) })
        }
    }

    override fun selectVehicle(id: Long) {
        app.prefs.update { it.copy(currentVehicleId = id) }
    }

    override fun addVehicle(model: String, year: Int, plate: String, fuelType: String, consumoKmL: Double, fuelPrice: Double, odometer: Double, insuranceMonthly: Double, financingMonthly: Double, docsYearly: Double, otherMonthly: Double) {
        viewModelScope.launch {
            val (id, cid) = repo.vehicles.createVehicle(
                Vehicle(
                    model = model, year = year, plate = plate, fuelType = fuelType,
                    consumoKmL = consumoKmL, fuelPrice = fuelPrice, odometer = odometer,
                    ownerUserId = prefs.value.currentUserId,
                    insuranceMonthly = insuranceMonthly, financingMonthly = financingMonthly, docsYearly = docsYearly,
                    otherMonthly = otherMonthly
                )
            )
            app.prefs.update { it.copy(currentVehicleId = id) }
            _snack.emit(Snack(app.getString(R.string.msg_vehicle_added), app.getString(R.string.common_undo)) { undo(cid) })
        }
    }

    override fun updateVehicle(v: Vehicle) {
        viewModelScope.launch {
            val cid = repo.vehicles.updateVehicle(v)
            _snack.emit(Snack(app.getString(R.string.msg_vehicle_updated), app.getString(R.string.common_undo)) { undo(cid) })
        }
    }

    override fun shareVehicle(email: String, percent: Int) {
        val v = vehicle.value ?: return
        if (!isVehicleOwner()) {
            toast(app.getString(R.string.msg_only_owner_share))
            return
        }
        viewModelScope.launch {
            val u = repo.users.userByEmail(email)
            if (u == null) {
                _snack.emit(Snack(app.getString(R.string.msg_no_user_email)))
                return@launch
            }
            val cid = repo.vehicles.linkDriver(v.id, u.id, percent)
            if (cid == null) {
                _snack.emit(Snack(app.getString(R.string.msg_already_has_access, u.name)))
            } else {
                // Compartilhar mexe na fatia do dono: os turnos já fechados dele são recalculados.
                repo.costs.reconcileAllCosts()
                _snack.emit(Snack(app.getString(R.string.msg_vehicle_shared_with, u.name), app.getString(R.string.common_undo)) { undo(cid) })
            }
        }
    }

    override fun unshareVehicle(userId: Long) {
        val v = vehicle.value ?: return
        if (!isVehicleOwner()) {
            toast(app.getString(R.string.msg_only_owner_remove))
            return
        }
        viewModelScope.launch {
            val cid = repo.vehicles.unlinkDriver(v.id, userId)
            repo.costs.reconcileAllCosts()
            _snack.emit(Snack(app.getString(R.string.msg_access_removed), app.getString(R.string.common_undo)) { undo(cid) })
        }
    }

    override fun saveCostShares(shares: Map<Long, Int>) {
        val v = vehicle.value ?: return
        if (!isVehicleOwner()) {
            toast(app.getString(R.string.msg_only_owner_split))
            return
        }
        viewModelScope.launch {
            repo.vehicles.setCostShares(v.id, shares)
            repo.costs.reconcileAllCosts()
            _snack.emit(Snack(app.getString(R.string.msg_shares_saved)))
        }
    }

    private fun isVehicleOwner(): Boolean = vehicle.value?.ownerUserId == prefs.value.currentUserId

    override val history: StateFlow<List<app.updriver.data.ChangeLog>> =
        repo.undo.historyFlow().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    override fun canUndo(e: app.updriver.data.ChangeLog): Boolean = repo.undo.undoable(e)

    override fun undo(changeId: Long) {
        viewModelScope.launch {
            val ok = repo.undo.undo(changeId)
            if (ok) {
                engine.resyncExpenses()
                engine.resyncRides()
                _snack.emit(Snack(app.getString(R.string.msg_undo_done)))
            } else {
                _snack.emit(Snack(app.getString(R.string.msg_undo_impossible)))
            }
        }
    }

    override fun updateProfile(name: String, email: String, city: String, phone: String) {
        viewModelScope.launch {
            val u = user.value ?: return@launch
            val normalized = email.trim().lowercase()
            if (normalized != u.email && repo.users.userByEmail(normalized) != null) {
                _snack.emit(Snack(app.getString(R.string.msg_email_in_use)))
                return@launch
            }
            repo.users.updateUser(u.copy(name = name.trim(), email = normalized, city = city.trim(), phone = phone.trim()))
            _snack.emit(Snack(app.getString(R.string.msg_profile_updated)))
        }
    }

    override fun setDaysOffPerWeek(days: Int) {
        viewModelScope.launch {
            val u = user.value ?: return@launch
            repo.users.updateUser(u.copy(daysOffPerWeek = days.coerceIn(0, 6)))
            repo.costs.reconcileAllCosts()
            _snack.emit(Snack(app.getString(R.string.msg_days_off_updated)))
        }
    }

    override fun setTheme(dark: Boolean) = app.prefs.update { it.copy(themeDark = dark) }
    override fun setGoal(v: Double) {
        viewModelScope.launch {
            val u = user.value ?: return@launch
            repo.users.updateUser(u.copy(goalDaily = v))
        }
    }
    override fun setNotifications(on: Boolean) = app.prefs.update { it.copy(notifications = on) }
    override fun setMargin(perKm: Double, perHour: Double, greatHour: Double, relaxKm: Double) {
        app.prefs.update {
            it.copy(marginPerKm = perKm, marginPerHour = perHour, marginGreatHour = greatHour, marginRelaxKm = relaxKm)
        }
        toast(app.getString(R.string.margin_saved))
    }
    override fun setShiftFilter(f: String) = app.prefs.update { it.copy(shiftFilter = f) }
    override fun setExpMonth(offset: Int) = app.prefs.update { it.copy(expMonthOffset = offset) }
    override fun setExpCategory(c: String) = app.prefs.update { it.copy(expCategory = c) }

    override fun exportBackup(uri: android.net.Uri) {
        viewModelScope.launch {
            val ok = repo.backup.exportJson(app, uri)
            _snack.emit(Snack(if (ok) app.getString(R.string.msg_backup_ok) else app.getString(R.string.msg_backup_fail)))
        }
    }

    override fun importBackup(uri: android.net.Uri) {
        if (active.value != null) {
            toast(app.getString(R.string.msg_backup_restore_shift))
            return
        }
        viewModelScope.launch {
            val ok = repo.backup.importJson(app, uri, app.prefs)
            _snack.emit(Snack(if (ok) app.getString(R.string.msg_backup_restored) else app.getString(R.string.msg_backup_invalid)))
        }
    }

    override fun resetDemo() {
        if (active.value != null) {
            toast(app.getString(R.string.msg_reset_demo_shift))
            return
        }
        viewModelScope.launch {
            repo.demo.resetDemo(app.prefs)
            _snack.emit(Snack(app.getString(R.string.msg_demo_restored)))
        }
    }
}
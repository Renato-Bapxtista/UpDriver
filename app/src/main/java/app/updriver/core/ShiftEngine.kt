package app.updriver.core
import app.updriver.R
import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import app.updriver.data.Repo
import app.updriver.data.Ride
import app.updriver.data.RoutePoint
import app.updriver.data.Shift
import app.updriver.data.Vehicle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher

data class ActiveState(
    val shiftId: Long,
    val userId: Long = 0,
    val vehicleId: Long = 0,
    val date: String,
    val startAt: Long,
    val status: String = "online",
    val km: Double = 0.0,
    val track: List<RoutePoint> = emptyList(),
    val onlineSec: Int = 0,
    val tripSec: Int = 0,
    val pausedSec: Int = 0,
    val rides: List<Ride> = emptyList(),
    val revenue: Double = 0.0,
    val fuelSpent: Double = 0.0,
    val otherSpent: Double = 0.0,
    val odoStart: Double? = null,
    val accuracy: Float? = null,
    val gpsAvailable: Boolean = true
) {
    val totalSec: Int get() = onlineSec + tripSec + pausedSec
    val points: List<LatLng> get() = track.map { LatLng(it.lat, it.lng) }
}

class ShiftEngine(
    context: Context,
    private val repo: Repo,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    private val _state = MutableStateFlow<ActiveState?>(null)
    val state: StateFlow<ActiveState?> = _state.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<String> = _events

    private var ticker: Job? = null
    private var tickCount = 0
    private var lastFixAt = 0L
    private var lastPointT = 0L
    private var pendingPoints = ArrayList<RoutePoint>()
    private var lastFlushKm = 0.0
    private var vehicle: Vehicle? = null

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(loc: Location) = onLocation(loc)
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    fun start(userId: Long, vehicleId: Long, odoStart: Double?) {
        scope.launch(dispatcher) {
            if (_state.value != null) return@launch
            val now = System.currentTimeMillis()
            vehicle = repo.vehicles.vehicleById(vehicleId)
            val shift = Shift(
                userId = userId,
                vehicleId = vehicleId,
                date = LocalDate.now().toString(),
                startAt = now,
                odoStart = odoStart
            )
            val id = repo.shifts.insertShift(shift)
            _state.value = ActiveState(
                shiftId = id, userId = userId, vehicleId = vehicleId,
                date = shift.date, startAt = now,
                odoStart = odoStart,
                gpsAvailable = gpsAvailable()
            )
            lastFixAt = now
            beginTracking()
            startTicker()
        }
    }

    fun resume() {
        scope.launch(dispatcher) {
            if (_state.value != null) return@launch
            val open = repo.shifts.openShift() ?: return@launch
            vehicle = repo.vehicles.vehicleById(open.vehicleId)
            val pts = repo.shifts.pointsForShift(open.id)
            val rides = repo.shifts.ridesListForShift(open.id)
            val linked = repo.costs.expensesForShift(open.id)
            _state.value = ActiveState(
                shiftId = open.id, userId = open.userId, vehicleId = open.vehicleId,
                date = open.date, startAt = open.startAt,
                status = "online", km = open.km,
                track = pts,
                onlineSec = open.onlineSec, tripSec = open.tripSec, pausedSec = open.pausedSec,
                rides = rides, revenue = open.revenue,
                fuelSpent = linked.filter { it.category == "combustivel" }.sumOf { it.amount },
                otherSpent = linked.filter { it.category != "combustivel" }.sumOf { it.amount },
                odoStart = open.odoStart, gpsAvailable = gpsAvailable()
            )
            lastFixAt = System.currentTimeMillis()
            lastPointT = pts.lastOrNull()?.t ?: 0L
            beginTracking()
            startTicker()
        }
    }

    fun setStatus(status: String) {
        scope.launch(dispatcher) {
            val s = _state.value ?: return@launch
            _state.value = s.copy(status = status)
            flush(force = true)
        }
    }

    fun startRide(platform: String, origin: String, destination: String) {
        scope.launch(dispatcher) {
            val s = _state.value ?: return@launch
            val ride = Ride(
                shiftId = s.shiftId, platform = platform, origin = origin, destination = destination,
                value = 0.0, km = 0.0, minutes = 0, at = System.currentTimeMillis(),
                status = RideRules.BUSCANDO
            )
            val id = repo.shifts.insertRide(ride)
            val next = s.copy(rides = s.rides + ride.copy(id = id))
            _state.value = next
            flush(force = true)
        }
    }

    fun advanceRide(rideId: Long) = mutateRide(
        rideId,
        { it.copy(status = RideRules.EM_VIAGEM, boardedAt = System.currentTimeMillis()) },
        { s, _ -> if (s.status == "pausado") s.status else "viagem" }
    )

    fun completeRide(rideId: Long, value: Double, km: Double, minutes: Int) = mutateRide(
        rideId,
        { it.copy(status = RideRules.CONCLUIDA, value = value, km = km, minutes = minutes, endedAt = System.currentTimeMillis()) },
        ::statusAfterClose
    )

    fun cancelRide(rideId: Long, byPassenger: Boolean, fee: Double) = mutateRide(
        rideId,
        {
            it.copy(
                status = if (byPassenger) RideRules.CANCELADA_PASSAGEIRO else RideRules.CANCELADA_MOTORISTA,
                value = if (byPassenger) fee else 0.0,
                endedAt = System.currentTimeMillis()
            )
        },
        ::statusAfterClose
    )

    private fun statusAfterClose(s: ActiveState, rides: List<Ride>): String =
        if (s.status == "pausado" || rides.any { RideRules.isOpen(it.status) }) s.status else "online"

    private fun mutateRide(rideId: Long, transform: (Ride) -> Ride, nextStatus: ((ActiveState, List<Ride>) -> String)? = null) {
        scope.launch(dispatcher) {
            val s = _state.value ?: return@launch
            val current = s.rides.firstOrNull { it.id == rideId } ?: return@launch
            val updated = transform(current)
            repo.shifts.updateRide(updated)
            val rides = s.rides.map { if (it.id == rideId) updated else it }
            _state.value = s.copy(
                rides = rides, revenue = RideRules.revenueOf(rides),
                status = nextStatus?.invoke(s, rides) ?: s.status
            )
            flush(force = true)
        }
    }

    fun resyncRides() {
        scope.launch(dispatcher) {
            val s = _state.value ?: return@launch
            val rides = repo.shifts.ridesListForShift(s.shiftId)
            _state.value = s.copy(rides = rides, revenue = RideRules.revenueOf(rides))
            flush(force = true)
        }
    }

    fun registerOffer(offerId: Long) {
        scope.launch(dispatcher) {
            val s = _state.value ?: return@launch
            val found = repo.offers.offerById(offerId) ?: return@launch
            if (found.registeredRideId != null && repo.shifts.rideById(found.registeredRideId) != null) return@launch
            // Oferta capturada sem turno aberto entra no turno atual ao ser registrada.
            val o = if (found.shiftId == 0L) found.copy(shiftId = s.shiftId).also { repo.offers.attachOffer(it.id, s.shiftId) } else found
            val ride = OfferRules.rideFromOffer(o)
            val id = repo.shifts.insertRide(ride)
            repo.offers.markOfferRegistered(o.id, id)
            OfferShots.promote(o.id, id)
            val rides = (s.rides + ride.copy(id = id)).sortedBy { it.at }
            _state.value = s.copy(
                rides = rides, revenue = RideRules.revenueOf(rides),
                status = statusAfterClose(s, rides)
            )
            flush(force = true)
        }
    }

    fun addShiftExpense(category: String, description: String, amount: Double, liters: Double? = null, pricePerLiter: Double? = null, station: String = "") {
        scope.launch(dispatcher) {
            val s = _state.value ?: return@launch
            repo.costs.insertExpense(
                app.updriver.data.Expense(
                    userId = s.userId,
                    date = LocalDate.now().toString(), category = category,
                    description = description, amount = amount, shiftId = s.shiftId,
                    liters = liters, pricePerLiter = pricePerLiter, station = station
                )
            )
            if (category == "combustivel" && pricePerLiter != null && pricePerLiter > 0) {
                vehicle?.let { v ->
                    val updated = v.copy(fuelPrice = pricePerLiter)
                    repo.vehicles.updateVehicle(updated)
                    vehicle = updated
                }
            }
            _state.value = if (category == "combustivel") {
                s.copy(fuelSpent = s.fuelSpent + amount)
            } else {
                s.copy(otherSpent = s.otherSpent + amount)
            }
        }
    }

    fun resyncExpenses() {
        scope.launch(dispatcher) {
            val s = _state.value ?: return@launch
            val linked = repo.costs.expensesForShift(s.shiftId)
            _state.value = s.copy(
                fuelSpent = linked.filter { it.category == "combustivel" }.sumOf { it.amount },
                otherSpent = linked.filter { it.category != "combustivel" }.sumOf { it.amount }
            )
        }
    }

    fun end(revenue: Double, odoEnd: Double?, note: String, onDone: (Shift) -> Unit) {
        scope.launch(dispatcher) {
            val s = _state.value ?: return@launch
            flush(force = true)
            stopLocation()
            ticker?.cancel()
            ticker = null
            val v = vehicle
            repo.costs.reconcileShiftCosts(s.date, s.userId)
            val linked = repo.costs.expensesForShift(s.shiftId)
            val fuelManual = linked.filter { it.category == "combustivel" }.sumOf { it.amount }
            val other = linked.filter { it.category != "combustivel" }.sumOf { it.amount }
            val fuel = if (fuelManual > 0) fuelManual
            else if (v != null) s.km / v.consumoKmL * v.fuelPrice
            else s.km / 12.5 * 6.29
            val daysOff = repo.users.userById(s.userId)?.daysOffPerWeek ?: 0
            val share = repo.vehicles.costShareOf(s.vehicleId, s.userId)
            val fixedDaily = v?.fixedDaily(daysOff, share) ?: 0.0
            val row = currentShiftRow(s).copy(
                endAt = System.currentTimeMillis(),
                revenue = revenue,
                fuelCost = fuel,
                otherCost = other + fixedDaily,
                rides = RideRules.completedCount(s.rides),
                odoEnd = odoEnd,
                note = note
            )
            repo.shifts.updateShift(row)
            repo.offers.purgeUnregisteredOffers()
            if (v != null && odoEnd != null && odoEnd > v.odometer) {
                val updated = v.copy(odometer = odoEnd)
                repo.vehicles.updateVehicle(updated)
                vehicle = updated
            }
            _state.value = null
            pendingPoints.clear()
            onDone(row)
        }
    }

    private fun currentShiftRow(s: ActiveState): Shift = Shift(
        id = s.shiftId, userId = s.userId, vehicleId = s.vehicleId,
        date = s.date, startAt = s.startAt, endAt = null,
        km = s.km, revenue = s.revenue, fuelCost = 0.0, otherCost = s.otherSpent,
        rides = RideRules.completedCount(s.rides), onlineSec = s.onlineSec, tripSec = s.tripSec, pausedSec = s.pausedSec,
        odoStart = s.odoStart, gpsMode = "gps"
    )

    private fun startTicker() {
        ticker?.cancel()
        tickCount = 0
        ticker = scope.launch(dispatcher) {
            while (isActive) {
                delay(1000)
                val s = _state.value ?: continue
                tickCount++
                val next = when (s.status) {
                    "viagem" -> s.copy(tripSec = s.tripSec + 1)
                    "pausado" -> s.copy(pausedSec = s.pausedSec + 1)
                    else -> s.copy(onlineSec = s.onlineSec + 1)
                }
                _state.value = next
                if (s.status != "pausado" && s.gpsAvailable &&
                    System.currentTimeMillis() - lastFixAt > 15_000 && tickCount > 15
                ) {
                    _state.value = s.copy(gpsAvailable = false)
                    _events.tryEmit(appContext.getString(R.string.msg_gps_lost))
                }
                if (tickCount % 5 == 0) flush(force = false)
            }
        }
    }

    private fun addPoint(p: LatLng, accuracy: Float, t: Long) {
        val s = _state.value ?: return
        val prev = s.points.lastOrNull()
        val dt = if (prev == null || lastPointT == 0L) 1.0 else maxOf(0.001, (t - lastPointT) / 1000.0)
        if (!Geo.acceptStep(prev, p, accuracy, dt)) return
        val stepKm = if (prev == null) 0.0 else Geo.haversine(prev, p) / 1000.0
        val rp = RoutePoint(shiftId = s.shiftId, lat = p.lat, lng = p.lng, t = t)
        val next = s.copy(km = s.km + stepKm, track = s.track + rp, accuracy = accuracy)
        _state.value = next
        pendingPoints.add(rp)
        lastFixAt = t
        lastPointT = t
    }

    private fun onLocation(loc: Location) {
        scope.launch(dispatcher) {
            val s = _state.value ?: return@launch
            if (s.status == "pausado") return@launch
            lastFixAt = System.currentTimeMillis()
            if (!s.gpsAvailable) _state.value = s.copy(gpsAvailable = true)
            addPoint(LatLng(loc.latitude, loc.longitude), loc.accuracy, loc.time)
        }
    }

    private suspend fun flush(force: Boolean) {
        val s = _state.value ?: return
        if (pendingPoints.isNotEmpty()) {
            repo.shifts.insertPoints(pendingPoints.toList())
            pendingPoints.clear()
        }
        if (force || s.km != lastFlushKm) {
            repo.shifts.updateShift(currentShiftRow(s))
            lastFlushKm = s.km
        }
    }

    private fun gpsAvailable(): Boolean =
        lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)

    @SuppressLint("MissingPermission")
    private fun beginLocation() {
        if (!hasLocationPermission()) return
        runCatching {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, locationListener, android.os.Looper.getMainLooper())
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 3000L, 0f, locationListener, android.os.Looper.getMainLooper())
            }
        }
    }

    private fun stopLocation() {
        runCatching { lm.removeUpdates(locationListener) }
    }

    private fun beginTracking() {
        beginLocation()
    }

    private fun hasLocationPermission(): Boolean =
        androidx.core.content.ContextCompat.checkSelfPermission(
            appContext, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
}
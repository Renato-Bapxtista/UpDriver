package app.updriver.data

import app.updriver.core.Geo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

/*
 * Conta e dados de demonstração: cria o Carlos Silva com turnos, rotas e custos de exemplo
 * e refaz o cenário do zero quando o motorista pede para restaurar a demonstração.
 */
class DemoStore internal constructor(private val db: AppDatabase, private val journal: SyncJournal) {

    suspend fun seedIfEmpty(prefs: Prefs) {
        ensureLegacy(prefs)
        journal.repairWipedGids(prefs.longMap("syncCursors").values.maxOrNull() ?: 0L)
        if (prefs.state.value.seeded) return
        if (db.users().allList().isNotEmpty()) {
            prefs.update { it.copy(seeded = true) }
            return
        }
        val (userId, vehicleId) = createDemoAccount()
        seedDemo(userId, vehicleId)
        journal.ensureGids()
        prefs.update { it.copy(seeded = true) }
    }

    private suspend fun ensureLegacy(prefs: Prefs) {
        val legacy = prefs.legacy ?: return
        val salt = Auth.newSalt()
        val userId = db.users().insert(
            User(
                name = legacy.userName, email = legacy.userEmail.trim().lowercase(),
                phone = legacy.userPhone, city = legacy.userCity,
                passHash = Auth.hashAsync("demo123", salt), salt = salt, goalDaily = legacy.goalDaily
            )
        )
        val lv = legacy.vehicle
        val vehicleId = db.vehicles().insert(
            Vehicle(
                model = lv.model, year = lv.year, plate = lv.plate, fuelType = lv.fuelType,
                consumoKmL = lv.consumoKmL, fuelPrice = lv.fuelPrice, odometer = lv.odometer,
                ownerUserId = userId
            )
        )
        db.vehicleDrivers().insert(VehicleDriver(vehicleId = vehicleId, userId = userId))
        db.shifts().assignLegacy(userId, vehicleId)
        db.expenses().assignLegacy(userId)
        db.maintenance().assignLegacy(vehicleId)
        journal.ensureGids()
        prefs.update {
            it.copy(
                currentUserId = if (legacy.loggedIn) userId else 0,
                currentVehicleId = if (legacy.loggedIn) vehicleId else 0,
                seeded = true
            )
        }
    }

    private suspend fun createDemoAccount(): Pair<Long, Long> {
        val salt = Auth.newSalt()
        val userId = db.users().insert(
            User(
                gid = DEMO_USER_GID,
                name = "Carlos Silva", email = DEMO_EMAIL,
                phone = "(11) 98765-4321", city = "São Paulo, SP",
                passHash = Auth.hashAsync(DEMO_PASS, salt), salt = salt, goalDaily = 600.0
            )
        )
        val vehicleId = db.vehicles().insert(
            Vehicle(
                gid = DEMO_VEHICLE_GID,
                model = "Honda Civic", year = 2020, plate = "ABC-1234", fuelType = "Gasolina",
                consumoKmL = 12.5, fuelPrice = 6.29, odometer = 58420.0, ownerUserId = userId,
                insuranceMonthly = 150.0, financingMonthly = 900.0, docsYearly = 1200.0
            )
        )
        db.vehicleDrivers().insert(VehicleDriver(vehicleId = vehicleId, userId = userId, gid = demoGid("link")))
        return userId to vehicleId
    }

    suspend fun resetDemo(prefs: Prefs) = withContext(Dispatchers.IO) {
        db.clearAllTables()
        val (userId, vehicleId) = createDemoAccount()
        seedDemo(userId, vehicleId)
        journal.ensureGids()
        prefs.update {
            it.copy(
                currentUserId = userId, currentVehicleId = vehicleId, seeded = true,
                expMonthOffset = 0, expCategory = "todas", shiftFilter = "todos"
            )
        }
    }

    private suspend fun seedDemo(userId: Long, vehicleId: Long) {
        val rnd = Random(42)
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val consumo = 12.5
        val fuelPrice = 6.29
        val odometer = 58420.0

        for (i in 1..14) {
            if (i % 7 == 0) continue
            val date = today.minusDays(i.toLong())
            val startHour = 6 + rnd.nextInt(3)
            val startAt = date.atTime(LocalTime.of(startHour, rnd.nextInt(60))).atZone(zone).toInstant().toEpochMilli()
            val durH = 6.0 + rnd.nextDouble() * 3.0
            val endAt = startAt + (durH * 3600_000).toLong()
            val km = 120.0 + rnd.nextDouble() * 140.0
            val rides = 12 + rnd.nextInt(14)
            val revenue = km * (2.1 + rnd.nextDouble() * 1.1) + rides * 2.5
            val fuel = km / consumo * fuelPrice
            val other = 15.0 + rnd.nextDouble() * 45.0
            val totalSec = (durH * 3600).toInt()
            val tripSec = (totalSec * (0.42 + rnd.nextDouble() * 0.15)).toInt()
            val pausedSec = (totalSec * (0.06 + rnd.nextDouble() * 0.05)).toInt()
            val shift = Shift(
                gid = demoGid("shift-$i"),
                userId = userId,
                vehicleId = vehicleId,
                date = date.toString(),
                startAt = startAt,
                endAt = endAt,
                km = km,
                revenue = revenue,
                fuelCost = fuel,
                otherCost = other,
                rides = rides,
                onlineSec = totalSec - tripSec - pausedSec,
                tripSec = tripSec,
                pausedSec = pausedSec,
                odoStart = odometer - i * 180.0,
                odoEnd = odometer - i * 180.0 + km,
                gpsMode = "gps"
            )
            val id = db.shifts().insert(shift)
            val pts = ArrayList<RoutePoint>()
            val steps = (durH * 12).toInt()
            for (s in 0..steps) {
                val p = Geo.simPoint(s * 300.0, 9.0)
                pts.add(RoutePoint(gid = demoGid("point-$i-$s"), shiftId = id, lat = p.lat, lng = p.lng, t = startAt + s * 300_000L))
            }
            db.points().insertAll(pts)
            val rideList = ArrayList<Ride>()
            for (r in 0 until minOf(rides, 6)) {
                val at = startAt + ((r + 1) * (durH * 3600_000 / (minOf(rides, 6) + 1))).toLong()
                rideList.add(
                    Ride(
                        gid = demoGid("ride-$i-$r"),
                        shiftId = id,
                        platform = listOf("Uber", "99", "inDrive")[r % 3],
                        origin = listOf("Av. Paulista", "Pinheiros", "Vila Mariana", "Moema", "Itaim Bibi", "Centro")[r % 6],
                        destination = listOf("GRU Airport", "Barra Funda", "Brooklin", "Santana", "Lapa", "Tatuapé")[r % 6],
                        value = 18.0 + rnd.nextDouble() * 55.0,
                        km = 4.0 + rnd.nextDouble() * 18.0,
                        minutes = 8 + rnd.nextInt(35),
                        at = at
                    )
                )
            }
            db.rides().insertAll(rideList)
        }

        data class SeedExp(val day: Int, val cat: String, val desc: String, val amount: Double, val liters: Double? = null, val price: Double? = null, val station: String = "")
        val schedule = listOf(
            SeedExp(1, "combustivel", "Posto Ipiranga Radial", 179.70, 30.0, 5.99, "Ipiranga Radial"),
            SeedExp(2, "alimentacao", "Almoço — restaurante por kg", 28.0),
            SeedExp(2, "combustivel", "Posto Shell Marginal", 236.25, 37.5, 6.30, "Shell Marginal"),
            SeedExp(3, "lavagem", "Lava-rápido Jardins", 30.0),
            SeedExp(6, "manutencao", "Troca de filtro de ar", 120.0),
            SeedExp(9, "alimentacao", "Lanche da tarde", 32.0),
            SeedExp(12, "combustivel", "Posto Ale Jardins", 209.10, 34.0, 6.15, "Ale Jardins"),
            SeedExp(15, "outros", "Estacionamento shopping", 45.0),
            SeedExp(18, "aluguel", "Aluguel do veículo (semana)", 450.0),
            SeedExp(21, "alimentacao", "Jantar pós-turno", 26.0),
            SeedExp(24, "combustivel", "Posto BR Vila Olímpia", 195.0, 30.0, 6.50, "BR Vila Olímpia")
        )
        for (offset in -1..0) {
            val month = today.withDayOfMonth(1).plusMonths(offset.toLong())
            for ((idx, s) in schedule.withIndex()) {
                if (s.day > month.lengthOfMonth()) continue
                if (offset == 0 && s.day > today.dayOfMonth) continue
                db.expenses().insert(
                    Expense(
                        gid = demoGid("exp-$offset-$idx"),
                        userId = userId, date = month.withDayOfMonth(s.day).toString(),
                        category = s.cat, description = s.desc, amount = s.amount,
                        liters = s.liters, pricePerLiter = s.price, station = s.station
                    )
                )
            }
        }

        db.maintenance().insertAll(
            listOf(
                Maintenance(gid = demoGid("maint-0"), vehicleId = vehicleId, title = "Troca de óleo e filtro", dueKm = odometer + 1200),
                Maintenance(gid = demoGid("maint-1"), vehicleId = vehicleId, title = "Revisão de freios", dueDate = today.plusDays(18).toString()),
                Maintenance(gid = demoGid("maint-2"), vehicleId = vehicleId, title = "Rodízio de pneus", dueKm = odometer + 3400),
                Maintenance(gid = demoGid("maint-3"), vehicleId = vehicleId, title = "Alinhamento e balanceamento", dueKm = odometer - 2000, done = true, cost = 140.0)
            )
        )
    }

    companion object {
        const val DEMO_EMAIL = "carlos.silva@email.com"
const val DEMO_PASS = "demo123"
const val DEMO_USER_GID = "00000000-0000-4000-8000-000000000001"
        const val DEMO_VEHICLE_GID = "00000000-0000-4000-8000-000000000002"
        fun demoGid(key: String): String = java.util.UUID.nameUUIDFromBytes("updriver-demo:$key".toByteArray()).toString()
    }
}

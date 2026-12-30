package app.updriver.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/*
 * Backup em JSON exportável. A versão 2 traz usuário, veículo e vínculos; a 1, só o que o
 * app antigo guardava. Reimportar reconstrói as chaves locais e refaz o baseline do journal.
 */
class BackupStore internal constructor(private val db: AppDatabase, private val journal: SyncJournal) {

    suspend fun exportJson(context: Context, uri: Uri): Boolean = runCatching {
        val root = JSONObject()
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("users", JSONArray().apply { db.users().allList().forEach { put(userJson(it)) } })
        root.put("vehicles", JSONArray().apply { db.vehicles().allList().forEach { put(vehicleJson(it)) } })
        root.put("links", JSONArray().apply { db.vehicleDrivers().allList().forEach { put(linkJson(it)) } })
        root.put("shifts", JSONArray().apply { db.shifts().allList().forEach { put(shiftJson(it)) } })
        root.put("points", JSONArray().apply { db.points().allList().forEach { put(pointJson(it)) } })
        root.put("expenses", JSONArray().apply { db.expenses().allList().forEach { put(expenseJson(it)) } })
        root.put("rides", JSONArray().apply { db.rides().allList().forEach { put(rideJson(it)) } })
        root.put("maintenance", JSONArray().apply { db.maintenance().allList().forEach { put(maintenanceJson(it)) } })
        context.contentResolver.openOutputStream(uri)?.use { it.write(root.toString().toByteArray()) }
            ?: error("Não foi possível abrir o arquivo")
        true
    }.getOrElse { false }

    suspend fun importJson(context: Context, uri: Uri, prefs: Prefs): Boolean = runCatching {
        withContext(Dispatchers.IO) {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Não foi possível ler o arquivo")
            val root = JSONObject(text)
            val version = root.optInt("version", 0)
            require(version == 1 || version == 2) { "Arquivo de backup inválido" }
            db.clearAllTables()

            val userIdMap = HashMap<Long, Long>()
            val vehicleIdMap = HashMap<Long, Long>()
            val shiftIdMap = HashMap<Long, Long>()

            if (version == 2) {
                val usersArr = root.getJSONArray("users")
                for (i in 0 until usersArr.length()) {
                    val j = usersArr.getJSONObject(i)
                    val u = User(
                        name = j.getString("name"), email = j.getString("email"),
                        phone = j.optString("phone", ""), city = j.optString("city", ""),
                        passHash = j.getString("passHash"), salt = j.getString("salt"),
                        goalDaily = j.optDouble("goalDaily", 600.0),
                        daysOffPerWeek = j.optInt("daysOffPerWeek", 0),
                        createdAt = j.optLong("createdAt", System.currentTimeMillis())
                    )
                    userIdMap[j.getLong("id")] = db.users().insert(u)
                }
                val vehArr = root.getJSONArray("vehicles")
                for (i in 0 until vehArr.length()) {
                    val j = vehArr.getJSONObject(i)
                    val v = Vehicle(
                        model = j.getString("model"), year = j.getInt("year"), plate = j.getString("plate"),
                        fuelType = j.getString("fuelType"), consumoKmL = j.getDouble("consumoKmL"),
                        fuelPrice = j.getDouble("fuelPrice"), odometer = j.getDouble("odometer"),
                        ownerUserId = userIdMap[j.getLong("ownerUserId")] ?: 0,
                        insuranceMonthly = j.optDouble("insuranceMonthly", 0.0),
                        financingMonthly = j.optDouble("financingMonthly", 0.0),
                        docsYearly = j.optDouble("docsYearly", 0.0),
                        otherMonthly = j.optDouble("otherMonthly", 0.0)
                    )
                    vehicleIdMap[j.getLong("id")] = db.vehicles().insert(v)
                }
                val linksArr = root.getJSONArray("links")
                for (i in 0 until linksArr.length()) {
                    val j = linksArr.getJSONObject(i)
                    val vid = vehicleIdMap[j.getLong("vehicleId")] ?: continue
                    val uid = userIdMap[j.getLong("userId")] ?: continue
                    db.vehicleDrivers().insert(VehicleDriver(vehicleId = vid, userId = uid, costShare = j.optInt("costShare", 100)))
                }
            } else {
                val salt = Auth.newSalt()
                val uid = db.users().insert(
                    User(
                        name = "Conta importada", email = "importado@updriver.app",
                        passHash = Auth.hashAsync(DemoStore.DEMO_PASS, salt), salt = salt
                    )
                )
                userIdMap[0] = uid
                val shiftsArr = root.getJSONArray("shifts")
                var maxOdo = 0.0
                for (i in 0 until shiftsArr.length()) {
                    val j = shiftsArr.getJSONObject(i)
                    if (!j.isNull("odoEnd")) maxOdo = maxOf(maxOdo, j.getDouble("odoEnd"))
                }
                val vid = db.vehicles().insert(Vehicle(model = "Veículo importado", odometer = maxOdo, ownerUserId = uid))
                vehicleIdMap[0] = vid
                db.vehicleDrivers().insert(VehicleDriver(vehicleId = vid, userId = uid))
            }

            val fallbackUser = userIdMap.values.firstOrNull() ?: 0
            val fallbackVehicle = vehicleIdMap.values.firstOrNull() ?: 0

            val shiftsArr = root.getJSONArray("shifts")
            for (i in 0 until shiftsArr.length()) {
                val j = shiftsArr.getJSONObject(i)
                val s = Shift(
                    userId = if (version == 2) userIdMap[j.optLong("userId", 0)] ?: fallbackUser else fallbackUser,
                    vehicleId = if (version == 2) vehicleIdMap[j.optLong("vehicleId", 0)] ?: fallbackVehicle else fallbackVehicle,
                    date = j.getString("date"),
                    startAt = j.getLong("startAt"),
                    endAt = if (j.isNull("endAt")) null else j.getLong("endAt"),
                    km = j.getDouble("km"), revenue = j.getDouble("revenue"),
                    fuelCost = j.getDouble("fuelCost"), otherCost = j.getDouble("otherCost"),
                    rides = j.getInt("rides"), onlineSec = j.getInt("onlineSec"),
                    tripSec = j.getInt("tripSec"), pausedSec = j.getInt("pausedSec"),
                    odoStart = if (j.isNull("odoStart")) null else j.getDouble("odoStart"),
                    odoEnd = if (j.isNull("odoEnd")) null else j.getDouble("odoEnd"),
                    gpsMode = j.optString("gpsMode", "gps"), note = j.optString("note", "")
                )
                shiftIdMap[j.getLong("id")] = db.shifts().insert(s)
            }
            val ptsArr = root.getJSONArray("points")
            val pts = ArrayList<RoutePoint>()
            for (i in 0 until ptsArr.length()) {
                val j = ptsArr.getJSONObject(i)
                val sid = shiftIdMap[j.getLong("shiftId")] ?: continue
                pts.add(RoutePoint(shiftId = sid, lat = j.getDouble("lat"), lng = j.getDouble("lng"), t = j.getLong("t")))
            }
            if (pts.isNotEmpty()) db.points().insertAll(pts)
            val expArr = root.getJSONArray("expenses")
            for (i in 0 until expArr.length()) {
                val j = expArr.getJSONObject(i)
                db.expenses().insert(
                    Expense(
                        userId = if (version == 2) userIdMap[j.optLong("userId", 0)] ?: fallbackUser else fallbackUser,
                        date = j.getString("date"), category = j.getString("category"),
                        description = j.getString("description"), amount = j.getDouble("amount"),
                        shiftId = if (j.isNull("shiftId")) null else shiftIdMap[j.getLong("shiftId")],
                        liters = if (j.isNull("liters")) null else j.optDouble("liters"),
                        pricePerLiter = if (j.isNull("pricePerLiter")) null else j.optDouble("pricePerLiter"),
                        station = j.optString("station", "")
                    )
                )
            }
            val ridesArr = root.getJSONArray("rides")
            val rideList = ArrayList<Ride>()
            for (i in 0 until ridesArr.length()) {
                val j = ridesArr.getJSONObject(i)
                val sid = shiftIdMap[j.getLong("shiftId")] ?: continue
                rideList.add(
                    Ride(
                        shiftId = sid, platform = j.getString("platform"), origin = j.getString("origin"),
                        destination = j.getString("destination"), value = j.getDouble("value"),
                        km = j.getDouble("km"), minutes = j.getInt("minutes"), at = j.getLong("at"),
                        status = j.optString("status", "concluida"),
                        boardedAt = if (j.isNull("boardedAt")) null else j.optLong("boardedAt"),
                        endedAt = if (j.isNull("endedAt")) null else j.optLong("endedAt")
                    )
                )
            }
            if (rideList.isNotEmpty()) db.rides().insertAll(rideList)
            val mArr = root.getJSONArray("maintenance")
            val mList = ArrayList<Maintenance>()
            for (i in 0 until mArr.length()) {
                val j = mArr.getJSONObject(i)
                mList.add(
                    Maintenance(
                        vehicleId = if (version == 2) vehicleIdMap[j.optLong("vehicleId", 0)] ?: fallbackVehicle else fallbackVehicle,
                        title = j.getString("title"),
                        dueKm = if (j.isNull("dueKm")) null else j.getDouble("dueKm"),
                        dueDate = if (j.isNull("dueDate")) null else j.getString("dueDate"),
                        done = j.optBoolean("done", false), cost = j.optDouble("cost", 0.0)
                    )
                )
            }
            if (mList.isNotEmpty()) db.maintenance().insertAll(mList)

            journal.ensureGids()
            val firstUser = userIdMap.values.firstOrNull() ?: 0
            val firstVehicle = vehicleIdMap.values.firstOrNull() ?: 0
            prefs.update {
                it.copy(currentUserId = firstUser, currentVehicleId = firstVehicle, seeded = true)
            }
            true
        }
    }.getOrElse { false }
}

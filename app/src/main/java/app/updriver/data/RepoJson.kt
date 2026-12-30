package app.updriver.data

import org.json.JSONObject

/*
 * Tradutores entidade <-> JSON que servem as três saídas de dados: o protocolo de sync,
 * o desfazer (que grava o "before" no journal) e o backup. Ficam no mesmo pacote para os
 * agregados chamarem sem import e sem duplicar campo a campo.
 */

internal fun expenseJson(e: Expense) = JSONObject().apply {
    put("id", e.id); put("userId", e.userId); put("date", e.date); put("category", e.category)
    put("description", e.description); put("amount", e.amount); put("shiftId", e.shiftId ?: JSONObject.NULL)
    put("liters", e.liters ?: JSONObject.NULL); put("pricePerLiter", e.pricePerLiter ?: JSONObject.NULL)
    put("station", e.station)
}

internal fun expenseFrom(j: JSONObject) = Expense(
    id = j.getLong("id"), userId = j.optLong("userId", 0), date = j.getString("date"),
    category = j.getString("category"), description = j.getString("description"),
    amount = j.getDouble("amount"), shiftId = if (j.isNull("shiftId")) null else j.getLong("shiftId"),
    liters = if (j.isNull("liters")) null else j.optDouble("liters"),
    pricePerLiter = if (j.isNull("pricePerLiter")) null else j.optDouble("pricePerLiter"),
    station = j.optString("station", "")
)

internal fun maintenanceJson(m: Maintenance) = JSONObject().apply {
    put("id", m.id); put("vehicleId", m.vehicleId); put("title", m.title)
    put("dueKm", m.dueKm ?: JSONObject.NULL); put("dueDate", m.dueDate ?: JSONObject.NULL)
    put("done", m.done); put("cost", m.cost)
}

internal fun maintenanceFrom(j: JSONObject) = Maintenance(
    id = j.getLong("id"), vehicleId = j.optLong("vehicleId", 0), title = j.getString("title"),
    dueKm = if (j.isNull("dueKm")) null else j.getDouble("dueKm"),
    dueDate = if (j.isNull("dueDate")) null else j.getString("dueDate"),
    done = j.optBoolean("done", false), cost = j.optDouble("cost", 0.0)
)

internal fun vehicleJson(v: Vehicle) = JSONObject().apply {
    put("id", v.id); put("model", v.model); put("year", v.year); put("plate", v.plate)
    put("fuelType", v.fuelType); put("consumoKmL", v.consumoKmL)
    put("fuelPrice", v.fuelPrice); put("odometer", v.odometer); put("ownerUserId", v.ownerUserId)
    put("insuranceMonthly", v.insuranceMonthly); put("financingMonthly", v.financingMonthly); put("docsYearly", v.docsYearly)
    put("otherMonthly", v.otherMonthly)
}

internal fun vehicleFrom(j: JSONObject) = Vehicle(
    id = j.getLong("id"), model = j.getString("model"), year = j.getInt("year"), plate = j.getString("plate"),
    fuelType = j.getString("fuelType"), consumoKmL = j.getDouble("consumoKmL"),
    fuelPrice = j.getDouble("fuelPrice"), odometer = j.getDouble("odometer"),
    ownerUserId = j.optLong("ownerUserId", 0),
    insuranceMonthly = j.optDouble("insuranceMonthly", 0.0),
    financingMonthly = j.optDouble("financingMonthly", 0.0),
    docsYearly = j.optDouble("docsYearly", 0.0),
    otherMonthly = j.optDouble("otherMonthly", 0.0)
)

internal fun linkJson(l: VehicleDriver) = JSONObject().apply {
    put("vehicleId", l.vehicleId); put("userId", l.userId); put("costShare", l.costShare)
}

internal fun linkFrom(j: JSONObject) = VehicleDriver(
    vehicleId = j.getLong("vehicleId"), userId = j.getLong("userId"), costShare = j.optInt("costShare", 100)
)

internal fun shiftJson(s: Shift) = JSONObject().apply {
    put("id", s.id); put("userId", s.userId); put("vehicleId", s.vehicleId)
    put("date", s.date); put("startAt", s.startAt)
    put("endAt", s.endAt ?: JSONObject.NULL); put("km", s.km); put("revenue", s.revenue)
    put("fuelCost", s.fuelCost); put("otherCost", s.otherCost); put("rides", s.rides)
    put("onlineSec", s.onlineSec); put("tripSec", s.tripSec); put("pausedSec", s.pausedSec)
    put("odoStart", s.odoStart ?: JSONObject.NULL); put("odoEnd", s.odoEnd ?: JSONObject.NULL)
    put("gpsMode", s.gpsMode); put("note", s.note)
}

internal fun shiftFrom(j: JSONObject) = Shift(
    id = j.getLong("id"), userId = j.optLong("userId", 0), vehicleId = j.optLong("vehicleId", 0),
    date = j.getString("date"), startAt = j.getLong("startAt"),
    endAt = if (j.isNull("endAt")) null else j.getLong("endAt"),
    km = j.getDouble("km"), revenue = j.getDouble("revenue"),
    fuelCost = j.getDouble("fuelCost"), otherCost = j.getDouble("otherCost"),
    rides = j.getInt("rides"), onlineSec = j.getInt("onlineSec"),
    tripSec = j.getInt("tripSec"), pausedSec = j.getInt("pausedSec"),
    odoStart = if (j.isNull("odoStart")) null else j.getDouble("odoStart"),
    odoEnd = if (j.isNull("odoEnd")) null else j.getDouble("odoEnd"),
    gpsMode = j.optString("gpsMode", "gps"), note = j.optString("note", "")
)

internal fun pointJson(p: RoutePoint) = JSONObject().apply {
    put("id", p.id); put("shiftId", p.shiftId); put("lat", p.lat); put("lng", p.lng); put("t", p.t)
}

internal fun pointFrom(j: JSONObject) = RoutePoint(
    id = j.getLong("id"), shiftId = j.getLong("shiftId"), lat = j.getDouble("lat"),
    lng = j.getDouble("lng"), t = j.getLong("t")
)

internal fun rideJson(r: Ride) = JSONObject().apply {
    put("id", r.id); put("shiftId", r.shiftId); put("platform", r.platform); put("origin", r.origin)
    put("destination", r.destination); put("value", r.value); put("km", r.km)
    put("minutes", r.minutes); put("at", r.at); put("status", r.status)
    put("boardedAt", r.boardedAt ?: JSONObject.NULL); put("endedAt", r.endedAt ?: JSONObject.NULL)
}

internal fun rideFrom(j: JSONObject) = Ride(
    id = j.getLong("id"), shiftId = j.getLong("shiftId"), platform = j.getString("platform"),
    origin = j.getString("origin"), destination = j.getString("destination"),
    value = j.getDouble("value"), km = j.getDouble("km"), minutes = j.getInt("minutes"), at = j.getLong("at"),
    status = j.optString("status", "concluida"),
    boardedAt = if (j.isNull("boardedAt")) null else j.optLong("boardedAt"),
    endedAt = if (j.isNull("endedAt")) null else j.optLong("endedAt")
)

internal fun userJson(u: User) = JSONObject().apply {
    put("id", u.id); put("name", u.name); put("email", u.email)
    put("phone", u.phone); put("city", u.city)
    put("passHash", u.passHash); put("salt", u.salt)
    put("goalDaily", u.goalDaily); put("createdAt", u.createdAt)
    put("daysOffPerWeek", u.daysOffPerWeek)
}

package app.updriver.data

import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

/*
 * Agregado do turno: a jornada em si, a rota GPS e as viagens registradas dentro dela.
 * Os três se desfazem e se sincronizam juntos, por isso vivem no mesmo módulo.
 */
class ShiftStore internal constructor(private val db: AppDatabase, private val journal: SyncJournal) {

    fun shiftsFor(userId: Long): Flow<List<Shift>> = db.shifts().allForUser(userId)

    fun pointsFlow(shiftId: Long): Flow<List<RoutePoint>> = db.points().forShift(shiftId)
    fun ridesFlow(shiftId: Long): Flow<List<Ride>> = db.rides().forShift(shiftId)

    suspend fun shiftById(id: Long): Shift? = db.shifts().byId(id)
    suspend fun openShift(): Shift? = db.shifts().openShift()

    suspend fun insertShift(s: Shift): Long {
        val id = db.shifts().insert(s.copy(gid = s.gid.ifEmpty { journal.newGid() }))
        journal.record("shifts", id, "upsert")
        return id
    }

    suspend fun updateShift(s: Shift) {
        // O tick do GPS monta um Shift parcial: sem merge, gid/note/odoEnd/custos eram zerados a cada segundo.
        val old = db.shifts().byId(s.id)
        val merged = s.copy(
            gid = (old?.gid ?: s.gid).ifEmpty { journal.newGid() },
            note = s.note.ifEmpty { old?.note ?: "" },
            odoEnd = s.odoEnd ?: old?.odoEnd,
            fuelCost = if (s.fuelCost == 0.0) old?.fuelCost ?: 0.0 else s.fuelCost
        )
        db.shifts().update(merged)
        journal.record("shifts", s.id, "upsert")
    }

    suspend fun insertPoints(points: List<RoutePoint>, batch: String? = null) {
        if (points.isEmpty()) return
        db.points().insertAll(points.map { it.copy(gid = it.gid.ifEmpty { journal.newGid() }) }).forEach { journal.record("points", it, "upsert", batch = batch) }
    }

    suspend fun pointsForShift(id: Long): List<RoutePoint> = db.points().listForShift(id)

    // Rota vai em bloco por turno: ponto a ponto no journal são centenas de milhares de linhas.
    suspend fun routeJson(shiftGid: String): JSONArray {
        val shift = db.shifts().byGid(shiftGid) ?: return JSONArray()
        return JSONArray().apply {
            db.points().listForShift(shift.id).forEach { put(pointJson(it).put("gid", it.gid)) }
        }
    }

    suspend fun replaceRoute(shiftGid: String, points: List<RoutePoint>): Boolean {
        val shift = db.shifts().byGid(shiftGid) ?: return false
        db.points().deleteForShift(shift.id)
        db.points().insertAll(points.map { it.copy(id = 0, shiftId = shift.id) })
        return true
    }
    suspend fun ridesListForShift(id: Long): List<Ride> = db.rides().listForShift(id)

    suspend fun insertRide(r: Ride): Long {
        val id = db.rides().insert(r.copy(gid = r.gid.ifEmpty { journal.newGid() }))
        journal.record("rides", id, "upsert")
        return id
    }

    suspend fun rideById(id: Long): Ride? = db.rides().byId(id)

    suspend fun updateRide(r: Ride): Long {
        val before = db.rides().byId(r.id)?.let { rideJson(it).toString() }
        db.rides().update(r)
        val cid = journal.record("rides", r.id, "upsert", before = before)
        recalcShiftFromRides(r.shiftId)
        return cid
    }

    suspend fun deleteRide(id: Long): Long {
        val r = db.rides().byId(id) ?: return 0L
        val before = rideJson(r).toString()
        db.rides().deleteById(id)
        val cid = journal.record("rides", id, "delete", before = before)
        recalcShiftFromRides(r.shiftId)
        return cid
    }

    suspend fun recalcShiftFromRides(shiftId: Long) {
        val s = db.shifts().byId(shiftId) ?: return
        val rides = db.rides().listForShift(shiftId)
        val revenue = app.updriver.core.RideRules.revenueOf(rides)
        val count = app.updriver.core.RideRules.completedCount(rides)
        if (s.revenue != revenue || s.rides != count) {
            updateShift(s.copy(revenue = revenue, rides = count))
        }
    }

    suspend fun deleteShiftCascade(id: Long): Long {
        val batch = java.util.UUID.randomUUID().toString()
        val before = db.shifts().byId(id)?.let { shiftJson(it).toString() }
        db.points().listForShift(id).forEach { journal.record("points", it.id, "delete", before = pointJson(it).toString(), batch = batch) }
        db.rides().listForShift(id).forEach { journal.record("rides", it.id, "delete", before = rideJson(it).toString(), batch = batch) }
        db.points().deleteForShift(id)
        db.rides().deleteForShift(id)
        db.offers().deleteForShift(id)
        db.shifts().delete(id)
        return journal.record("shifts", id, "delete", before = before, batch = batch)
    }
}

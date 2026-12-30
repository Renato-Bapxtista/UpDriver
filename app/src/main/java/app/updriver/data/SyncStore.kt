package app.updriver.data

import org.json.JSONObject

/*
 * Página do journal que o outro aparelho puxa e aplicação das mudanças que chegam.
 * A regra é por dono: cada linha só se move se o actor for quem manda nela.
 */
class SyncStore internal constructor(
    private val db: AppDatabase,
    private val device: String,
    private val journal: SyncJournal,
    private val shifts: ShiftStore
) {

    suspend fun maxJournalId(): Long = db.changeLog().maxId() ?: 0L

    // Página do journal: devolve o maior id lido (cursor da próxima página) e as mudanças deduplicadas.
    // Sem limite, o histórico inteiro de pontos GPS estoura a heap do aparelho que serve.
    suspend fun changesPage(since: Long, mineOnly: Boolean, limit: Int): Pair<Long, List<JSONObject>> {
        val raw = db.changeLog().listSince(since, limit)
        val pageMax = raw.lastOrNull()?.id ?: since
        val entries = raw.filter { it.gid.isNotEmpty() && it.tableName != "points" && (!mineOnly || it.device == device) }
        val latest = entries.groupBy { it.tableName to it.gid }.mapValues { (_, v) -> v.maxByOrNull { it.id }!! }
        return pageMax to latest.values.sortedBy { it.id }.map { e ->
            JSONObject().apply {
                put("table", e.tableName); put("gid", e.gid); put("op", e.op); put("at", e.at)
                put("device", e.device); put("actor", e.actorGid)
                put("row", if (e.op == "delete") JSONObject.NULL else syncRowJson(e.tableName, e.gid) ?: JSONObject.NULL)
            }
        }
    }

    private suspend fun syncRowJson(table: String, gid: String): JSONObject? = when (table) {
        "users" -> db.users().byGid(gid)?.let { userJson(it).put("gid", it.gid) }
        "vehicles" -> db.vehicles().byGid(gid)?.let { vehicleJson(it).put("gid", it.gid).put("ownerGid", journal.userGidOf(it.ownerUserId)) }
        "vehicle_drivers" -> db.vehicleDrivers().byGid(gid)?.let {
            linkJson(it).put("gid", it.gid).put("vehicleGid", journal.vehicleGidOf(it.vehicleId)).put("userGid", journal.userGidOf(it.userId))
        }
        "shifts" -> db.shifts().byGid(gid)?.let { shiftJson(it).put("gid", it.gid).put("userGid", journal.userGidOf(it.userId)).put("vehicleGid", journal.vehicleGidOf(it.vehicleId)) }
        "expenses" -> db.expenses().byGid(gid)?.let {
            expenseJson(it).put("gid", it.gid).put("userGid", journal.userGidOf(it.userId))
                .put("shiftGid", it.shiftId?.let { s -> journal.shiftGidOf(s) } ?: JSONObject.NULL)
        }
        "maintenance" -> db.maintenance().byGid(gid)?.let { maintenanceJson(it).put("gid", it.gid).put("vehicleGid", journal.vehicleGidOf(it.vehicleId)) }
        "rides" -> db.rides().byGid(gid)?.let { rideJson(it).put("gid", it.gid).put("shiftGid", journal.shiftGidOf(it.shiftId)) }
        "points" -> db.points().byGid(gid)?.let { pointJson(it).put("gid", it.gid).put("shiftGid", journal.shiftGidOf(it.shiftId)) }
        else -> null
    }

    suspend fun applyRemoteChange(j: JSONObject): Boolean {
        val table = j.getString("table")
        val gid = j.getString("gid")
        val op = j.getString("op")
        val at = j.getLong("at")
        val remoteDevice = j.getString("device")
        val actor = j.getString("actor")
        val row = if (j.isNull("row")) null else j.getJSONObject("row")
        if (remoteDevice == device) return false

        val allowed = when (table) {
            "users" -> actor == gid
            "shifts" -> journal.ownerGidOfShift(gid, row) == actor
            "expenses" -> journal.ownerGidOfExpense(gid, row) == actor
            "points", "rides" -> journal.ownerGidOfChild(table, gid, row) == actor
            "vehicles" -> {
                val owner = if (row != null) row.optString("ownerGid")
                else db.vehicles().byGid(gid)?.let { journal.userGidOf(it.ownerUserId) } ?: ""
                owner == actor && db.users().byGid(actor) != null
            }
            "vehicle_drivers" -> {
                val vGid = if (row != null) row.optString("vehicleGid")
                else db.vehicleDrivers().byGid(gid)?.let { journal.vehicleGidOf(it.vehicleId) } ?: ""
                val v = db.vehicles().byGid(vGid)
                v != null && journal.userGidOf(v.ownerUserId) == actor
            }
            "maintenance" -> {
                val vGid = when {
                    row != null -> row.optString("vehicleGid")
                    else -> db.maintenance().byGid(gid)?.let { journal.vehicleGidOf(it.vehicleId) } ?: ""
                }
                val v = db.vehicles().byGid(vGid)
                val u = db.users().byGid(actor)
                v != null && u != null && db.vehicleDrivers().byKey(v.id, u.id) != null
            }
            else -> false
        }
        if (!allowed) return false
        val localAt = journal.versionOfGid(table, gid)
        if (localAt != null && app.updriver.core.Merge.localWins(localAt, at, device, remoteDevice)) return false

        if (op == "delete") {
            val localId = when (table) {
                "shifts" -> db.shifts().byGid(gid)?.id
                else -> null
            }
            val rideShift = if (table == "rides") db.rides().byGid(gid)?.shiftId else null
            if (table == "shifts" && localId != null) {
                db.points().deleteForShift(localId)
                db.rides().deleteForShift(localId)
                db.offers().deleteForShift(localId)
            }
            when (table) {
                "users" -> db.users().deleteByGid(gid)
                "vehicles" -> db.vehicles().deleteByGid(gid)
                "vehicle_drivers" -> db.vehicleDrivers().deleteByGid(gid)
                "shifts" -> db.shifts().deleteByGid(gid)
                "expenses" -> db.expenses().deleteByGid(gid)
                "maintenance" -> db.maintenance().deleteByGid(gid)
                "rides" -> db.rides().deleteByGid(gid)
                "points" -> db.points().deleteByGid(gid)
            }
            if (rideShift != null) shifts.recalcShiftFromRides(rideShift)
            journal.journalRemote(table, localId ?: 0L, "delete", at, remoteDevice, actor, gid)
            return true
        }
        if (row == null) return false

        val localId: Long? = when (table) {
            "users" -> {
                val u = User(
                    gid = gid, name = row.getString("name"), email = row.getString("email"),
                    phone = row.optString("phone", ""), city = row.optString("city", ""),
                    passHash = row.getString("passHash"), salt = row.getString("salt"),
                    goalDaily = row.optDouble("goalDaily", 600.0), createdAt = row.optLong("createdAt", at),
                    daysOffPerWeek = row.optInt("daysOffPerWeek", 0)
                )
                upsertByGid(db.users().byGid(gid)?.id, u, { e, id -> e.copy(id = id) }, { db.users().insert(it) }, { db.users().update(it) })
            }
            "vehicles" -> {
                val owner = db.users().byGid(row.getString("ownerGid"))?.id ?: return false
                val v = vehicleFrom(row).copy(id = 0, gid = gid, ownerUserId = owner)
                val id = upsertByGid(db.vehicles().byGid(gid)?.id, v, { e, id -> e.copy(id = id) }, { db.vehicles().insert(it) }, { db.vehicles().update(it) })
                // Turnos que chegaram antes do carro ficaram sem veículo; associa agora.
                db.shifts().assignVehicle(owner, id)
                id
            }
            "vehicle_drivers" -> {
                val v = db.vehicles().byGid(row.getString("vehicleGid")) ?: return false
                val u = db.users().byGid(row.getString("userGid")) ?: return false
                db.vehicleDrivers().insert(VehicleDriver(vehicleId = v.id, userId = u.id, gid = gid, costShare = row.optInt("costShare", 100)))
                v.id
            }
            "shifts" -> {
                val u = db.users().byGid(row.getString("userGid")) ?: return false
                val vId = db.vehicles().byGid(row.optString("vehicleGid", ""))?.id ?: 0
                val s = shiftFrom(row).copy(id = 0, gid = gid, userId = u.id, vehicleId = vId)
                upsertByGid(db.shifts().byGid(gid)?.id, s, { e, id -> e.copy(id = id) }, { db.shifts().insert(it) }, { db.shifts().update(it) })
            }
            "expenses" -> {
                val u = db.users().byGid(row.getString("userGid")) ?: return false
                val sId = if (row.isNull("shiftGid")) null else db.shifts().byGid(row.getString("shiftGid"))?.id
                val e = expenseFrom(row).copy(id = 0, gid = gid, userId = u.id, shiftId = sId)
                upsertByGid(db.expenses().byGid(gid)?.id, e, { e, id -> e.copy(id = id) }, { db.expenses().insert(it) }, { db.expenses().update(it) })
            }
            "maintenance" -> {
                val v = db.vehicles().byGid(row.getString("vehicleGid")) ?: return false
                val m = maintenanceFrom(row).copy(id = 0, gid = gid, vehicleId = v.id)
                upsertByGid(db.maintenance().byGid(gid)?.id, m, { e, id -> e.copy(id = id) }, { db.maintenance().insert(it) }, { db.maintenance().update(it) })
            }
            "rides" -> {
                val s = db.shifts().byGid(row.getString("shiftGid")) ?: return false
                val r = rideFrom(row).copy(id = 0, gid = gid, shiftId = s.id)
                val id = upsertByGid(db.rides().byGid(gid)?.id, r, { e, id -> e.copy(id = id) }, { db.rides().insert(it) }, { db.rides().update(it) })
                shifts.recalcShiftFromRides(s.id)
                id
            }
            "points" -> {
                val s = db.shifts().byGid(row.getString("shiftGid")) ?: return false
                val p = pointFrom(row).copy(id = 0, gid = gid, shiftId = s.id)
                upsertByGid(db.points().byGid(gid)?.id, p, { e, id -> e.copy(id = id) }, { db.points().insert(it) }, { db.points().update(it) })
            }
            else -> return false
        }
        journal.journalRemote(table, localId ?: 0L, "upsert", at, remoteDevice, actor, gid)
        return true
    }

    private suspend fun <T> upsertByGid(existingId: Long?, entity: T, withId: (T, Long) -> T, insert: suspend (T) -> Long, update: suspend (T) -> Unit): Long {
        return if (existingId == null) insert(entity) else { update(withId(entity, existingId)); existingId }
    }
}

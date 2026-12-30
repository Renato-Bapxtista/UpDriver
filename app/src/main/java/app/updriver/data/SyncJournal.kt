package app.updriver.data

import org.json.JSONObject

/*
 * Infraestrutura de rastreamento: quem mudou o quê, em que aparelho, sob que gid.
 * Todo agregado grava aqui; o protocolo de sync e o desfazer só leem.
 */
class SyncJournal internal constructor(private val db: AppDatabase, val device: String) {

    var actorGid: String = ""

    suspend fun record(
        table: String,
        rowId: Long,
        op: String,
        before: String? = null,
        batch: String? = null
    ): Long {
        val gid = gidOf(table, rowId)
        // users rows are always owned by themselves; actorGid may still be unset at registration
        val actor = if (table == "users") gid else actorGid
        return db.changeLog().insert(
            ChangeLog(tableName = table, rowId = rowId, op = op, before = before, batch = batch, gid = gid, device = device, actorGid = actor)
        )
    }

    private suspend fun gidOf(table: String, rowId: Long): String = when (table) {
        "users" -> db.users().byId(rowId)?.gid
        "vehicles" -> db.vehicles().byId(rowId)?.gid
        "shifts" -> db.shifts().byId(rowId)?.gid
        "expenses" -> db.expenses().byId(rowId)?.gid
        "maintenance" -> db.maintenance().byId(rowId)?.gid
        "points" -> db.points().byId(rowId)?.gid
        "rides" -> db.rides().byId(rowId)?.gid
        "vehicle_drivers" -> db.vehicleDrivers().byKey(rowId ushr 32, rowId and 0xFFFFFFFFL)?.gid
        else -> null
    } ?: ""

    suspend fun journalRemote(table: String, rowId: Long, op: String, at: Long, remoteDevice: String, actor: String, gid: String) {
        db.changeLog().insert(
            ChangeLog(tableName = table, rowId = rowId, op = op, at = at, gid = gid, device = remoteDevice, actorGid = actor)
        )
    }

    suspend fun versionOfGid(table: String, gid: String): Long? = db.changeLog().maxAtGid(table, gid)

    internal fun newGid(): String = java.util.UUID.randomUUID().toString()

    internal suspend fun userGidOf(id: Long): String = db.users().byId(id)?.gid ?: ""
    internal suspend fun vehicleGidOf(id: Long): String = db.vehicles().byId(id)?.gid ?: ""
    internal suspend fun shiftGidOf(id: Long): String = db.shifts().byId(id)?.gid ?: ""

    internal suspend fun ownerGidOfShift(gid: String, row: JSONObject?): String =
        row?.optString("userGid") ?: db.shifts().byGid(gid)?.let { userGidOf(it.userId) } ?: ""

    internal suspend fun ownerGidOfExpense(gid: String, row: JSONObject?): String =
        row?.optString("userGid") ?: db.expenses().byGid(gid)?.let { userGidOf(it.userId) } ?: ""

    internal suspend fun ownerGidOfChild(table: String, gid: String, row: JSONObject?): String {
        val shiftGid = row?.optString("shiftGid") ?: when (table) {
            "points" -> db.points().byGid(gid)?.let { shiftGidOf(it.shiftId) }
            else -> db.rides().byGid(gid)?.let { shiftGidOf(it.shiftId) }
        } ?: return ""
        return db.shifts().byGid(shiftGid)?.let { userGidOf(it.userId) } ?: ""
    }

    suspend fun stampLegacyJournal() {
        for (e in db.changeLog().legacy()) {
            val actor = actorFor(e.tableName, e.gid).ifEmpty { actorGid }
            db.changeLog().stamp(e.id, device, actor)
        }
        for (e in db.changeLog().userEntriesWithoutActor()) {
            db.changeLog().stamp(e.id, e.device.ifEmpty { device }, e.gid)
        }
    }

    private suspend fun actorFor(table: String, gid: String): String = when (table) {
        "users" -> gid
        "vehicles" -> db.vehicles().byGid(gid)?.let { userGidOf(it.ownerUserId) } ?: ""
        "maintenance" -> db.maintenance().byGid(gid)?.let { m -> db.vehicles().byId(m.vehicleId)?.let { userGidOf(it.ownerUserId) } } ?: ""
        "vehicle_drivers" -> db.vehicleDrivers().byGid(gid)?.let { l -> db.vehicles().byId(l.vehicleId)?.let { userGidOf(it.ownerUserId) } } ?: ""
        "shifts" -> ownerGidOfShift(gid, null)
        "expenses" -> ownerGidOfExpense(gid, null)
        "points", "rides" -> ownerGidOfChild(table, gid, null)
        else -> ""
    }

    // Links têm chave composta; o rowId do journal codifica (vehicleId << 32) | userId.
    internal fun linkRowId(vehicleId: Long, userId: Long): Long = (vehicleId shl 32) or userId

    internal suspend fun repairWipedGids(peerCursor: Long) {
        val wiped = db.shifts().allList().any { it.gid.isEmpty() } ||
            db.rides().allList().any { it.gid.isEmpty() } ||
            db.expenses().allList().any { it.gid.isEmpty() } ||
            db.maintenance().allList().any { it.gid.isEmpty() } ||
            db.vehicles().allList().any { it.gid.isEmpty() } ||
            db.users().allList().any { it.gid.isEmpty() }
        if (wiped) ensureGids(peerCursor)
    }

    internal suspend fun ensureGids(peerCursor: Long = 0L) {
        db.users().allList().filter { it.gid.isEmpty() }.forEach { db.users().update(it.copy(gid = newGid())) }
        db.vehicles().allList().filter { it.gid.isEmpty() }.forEach { db.vehicles().update(it.copy(gid = newGid())) }
        db.vehicleDrivers().allList().filter { it.gid.isEmpty() }.forEach { db.vehicleDrivers().insert(it.copy(gid = newGid())) }
        db.shifts().allList().filter { it.gid.isEmpty() }.forEach { db.shifts().update(it.copy(gid = newGid())) }
        db.expenses().allList().filter { it.gid.isEmpty() }.forEach { db.expenses().update(it.copy(gid = newGid())) }
        db.maintenance().allList().filter { it.gid.isEmpty() }.forEach { db.maintenance().update(it.copy(gid = newGid())) }
        db.rides().allList().filter { it.gid.isEmpty() }.forEach { db.rides().update(it.copy(gid = newGid())) }
        db.points().emptyGidIds().forEach { id -> db.points().byId(id)?.let { db.points().update(it.copy(gid = newGid())) } }
        baselineJournal(peerCursor)
    }

    suspend fun baselineJournal(peerCursor: Long = 0L) {
        val rows: List<Pair<String, List<Pair<Long, String>>>> = listOf(
            "users" to db.users().allList().map { it.id to it.gid },
            "vehicles" to db.vehicles().allList().map { it.id to it.gid },
            "vehicle_drivers" to db.vehicleDrivers().allList().map { linkRowId(it.vehicleId, it.userId) to it.gid },
            "shifts" to db.shifts().allList().map { it.id to it.gid },
            "expenses" to db.expenses().allList().map { it.id to it.gid },
            "maintenance" to db.maintenance().allList().map { it.id to it.gid },
            "rides" to db.rides().allList().map { it.id to it.gid }
        )
        for (table in rows) {
            val have = db.changeLog().gidsFor(table.first).toHashSet()
            for ((rowId, gid) in table.second) {
                if (gid.isEmpty()) continue
                val latest = if (gid in have) db.changeLog().latestForGid(table.first, gid) else null
                // Entrada própria abaixo do cursor do peer pode ter sido rejeitada lá (ex.: carro
                // compartilhado antes do vínculo existir). Reenvia uma vez; at=0 evita repetir a cada abertura.
                val catchUp = latest != null && latest.op == "upsert" && latest.device == device &&
                    latest.at > 0L && (latest.id <= peerCursor || table.first == "vehicles" || table.first == "vehicle_drivers")
                if (gid in have && !catchUp) continue
                db.changeLog().insert(
                    ChangeLog(tableName = table.first, rowId = rowId, op = "upsert", at = 0L, gid = gid, device = device, actorGid = actorFor(table.first, gid))
                )
            }
        }
    }
}

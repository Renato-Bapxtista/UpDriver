package app.updriver.data

import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

/*
 * Histórico e desfazer: inverte linha por linha o que o journal registrou, na ordem contrária
 * e no mesmo batch, para uma operação em várias tabelas sumir inteira.
 */
class UndoStore internal constructor(private val db: AppDatabase, private val journal: SyncJournal, private val shifts: ShiftStore) {

    fun historyFlow(limit: Int = 100): Flow<List<ChangeLog>> = db.changeLog().recent(limit)

    fun undoable(e: ChangeLog): Boolean = !e.undone && when (e.tableName) {
        "expenses", "maintenance", "vehicles", "vehicle_drivers", "rides" -> true
        "shifts" -> e.op == "delete"
        else -> false
    }

    suspend fun undo(changeId: Long): Boolean {
        val entry = db.changeLog().byId(changeId) ?: return false
        if (!undoable(entry)) return false
        val group = if (entry.batch != null) db.changeLog().byBatch(entry.batch) else listOf(entry)
        if (group.any { it.undone }) return false
        group.sortedByDescending { it.id }.forEach { applyInverse(it) }
        group.forEach { db.changeLog().markUndone(it.id) }
        return true
    }

    private suspend fun applyInverse(e: ChangeLog) {
        val batch = java.util.UUID.randomUUID().toString()
        if (e.op == "delete") {
            val j = JSONObject(e.before ?: return)
            when (e.tableName) {
                "expenses" -> db.expenses().insert(expenseFrom(j))
                "maintenance" -> db.maintenance().insert(maintenanceFrom(j))
                "vehicles" -> db.vehicles().insert(vehicleFrom(j))
                "vehicle_drivers" -> db.vehicleDrivers().insert(linkFrom(j))
                "shifts" -> db.shifts().insert(shiftFrom(j))
                "points" -> db.points().insertAll(listOf(pointFrom(j)))
                "rides" -> {
                    db.rides().insertAll(listOf(rideFrom(j)))
                    shifts.recalcShiftFromRides(rideFrom(j).shiftId)
                }
            }
            journal.record(e.tableName, e.rowId, "upsert", batch = batch)
        } else if (e.before == null) {
            val current: String? = when (e.tableName) {
                "expenses" -> db.expenses().byId(e.rowId)?.let { expenseJson(it).toString() }
                "maintenance" -> db.maintenance().byId(e.rowId)?.let { maintenanceJson(it).toString() }
                "vehicles" -> db.vehicles().byId(e.rowId)?.let { vehicleJson(it).toString() }
                "vehicle_drivers" -> linkJson(VehicleDriver(e.rowId ushr 32, e.rowId and 0xFFFFFFFFL)).toString()
                "points" -> db.points().byId(e.rowId)?.let { pointJson(it).toString() }
                "rides" -> db.rides().byId(e.rowId)?.let { rideJson(it).toString() }
                else -> null
            }
            when (e.tableName) {
                "expenses" -> db.expenses().delete(e.rowId)
                "maintenance" -> db.maintenance().delete(e.rowId)
                "vehicles" -> db.vehicles().delete(e.rowId)
                "vehicle_drivers" -> db.vehicleDrivers().delete(e.rowId ushr 32, e.rowId and 0xFFFFFFFFL)
                "points" -> db.points().deleteById(e.rowId)
                "rides" -> db.rides().deleteById(e.rowId)
            }
            if (e.tableName == "rides" && current != null) {
                shifts.recalcShiftFromRides(JSONObject(current).getLong("shiftId"))
            }
            journal.record(e.tableName, e.rowId, "delete", before = current, batch = batch)
        } else {
            val j = JSONObject(e.before)
            val current: String? = when (e.tableName) {
                "expenses" -> db.expenses().byId(e.rowId)?.let { expenseJson(it).toString() }
                "maintenance" -> db.maintenance().byId(e.rowId)?.let { maintenanceJson(it).toString() }
                "vehicles" -> db.vehicles().byId(e.rowId)?.let { vehicleJson(it).toString() }
                "rides" -> db.rides().byId(e.rowId)?.let { rideJson(it).toString() }
                "vehicle_drivers" -> db.vehicleDrivers().byKey(e.rowId ushr 32, e.rowId and 0xFFFFFFFFL)?.let { linkJson(it).toString() }
                else -> null
            }
            when (e.tableName) {
                "expenses" -> db.expenses().update(expenseFrom(j))
                "maintenance" -> db.maintenance().update(maintenanceFrom(j))
                "vehicles" -> db.vehicles().update(vehicleFrom(j))
                "vehicle_drivers" -> db.vehicleDrivers().insert(linkFrom(j))
                "rides" -> {
                    db.rides().update(rideFrom(j))
                    shifts.recalcShiftFromRides(rideFrom(j).shiftId)
                }
            }
            journal.record(e.tableName, e.rowId, "upsert", before = current, batch = batch)
        }
    }
}

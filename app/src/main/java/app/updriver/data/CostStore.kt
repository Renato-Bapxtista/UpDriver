package app.updriver.data

import kotlinx.coroutines.flow.Flow

/*
 * Agregado de custos: despesas do dia e manutenção do veículo, mais o rateio do custo fixo
 * que alimenta o balanço de cada turno.
 */
class CostStore internal constructor(private val db: AppDatabase, private val journal: SyncJournal, private val shifts: ShiftStore) {

    fun expensesFor(userId: Long): Flow<List<Expense>> = db.expenses().allForUser(userId)
    fun maintenanceFor(vehicleId: Long): Flow<List<Maintenance>> = db.maintenance().allForVehicle(vehicleId)

    // Custo do dia sem vínculo entra no turno do dia: balanço não pode ignorar lançamento.
    suspend fun reconcileShiftCosts(date: String, userId: Long) {
        val dayShifts = db.shifts().allList().filter { it.userId == userId && it.date == date }.sortedBy { it.startAt }
        if (dayShifts.isEmpty()) return
        val target = dayShifts.last()
        val daysOff = db.users().byId(userId)?.daysOffPerWeek ?: 0
        for (e in db.expenses().allList()) {
            if (e.userId == userId && e.date == date && e.shiftId == null) updateExpense(e.copy(shiftId = target.id))
        }
        for (s in dayShifts) {
            val linked = db.expenses().forShift(s.id)
            val manual = linked.filter { it.category == "combustivel" }.sumOf { it.amount }
            val v = db.vehicles().byId(s.vehicleId)
            val fuel = if (manual > 0) manual else if (v != null) s.km / v.consumoKmL * v.fuelPrice else s.km / 12.5 * 6.29
            val share = db.vehicleDrivers().byKey(s.vehicleId, userId)?.costShare ?: 100
            val other = linked.filter { it.category != "combustivel" }.sumOf { it.amount } + (v?.fixedDaily(daysOff, share) ?: 0.0)
            if (s.fuelCost != fuel || s.otherCost != other) shifts.updateShift(s.copy(fuelCost = fuel, otherCost = other))
        }
    }

    suspend fun reconcileAllCosts() {
        for ((u, d) in db.expenses().allList().map { it.userId to it.date }.distinct()) {
            reconcileShiftCosts(d, u)
        }
    }

    suspend fun expensesForShift(id: Long): List<Expense> = db.expenses().forShift(id)

    suspend fun insertExpense(e: Expense): Long {
        val id = db.expenses().insert(e.copy(gid = e.gid.ifEmpty { journal.newGid() }))
        return journal.record("expenses", id, "upsert")
    }

    // Parcelas de um mesmo custo: um batch só, para o desfazer remover todas juntas.
    suspend fun insertExpenses(list: List<Expense>): Long {
        val batch = java.util.UUID.randomUUID().toString()
        var first = 0L
        for (e in list) {
            val id = db.expenses().insert(e.copy(gid = e.gid.ifEmpty { journal.newGid() }))
            val cid = journal.record("expenses", id, "upsert", batch = batch)
            if (first == 0L) first = cid
        }
        return first
    }

    suspend fun updateExpense(e: Expense): Long {
        val before = db.expenses().byId(e.id)?.let { expenseJson(it).toString() }
        db.expenses().update(e)
        return journal.record("expenses", e.id, "upsert", before = before)
    }

    suspend fun expenseById(id: Long): Expense? = db.expenses().byId(id)

    suspend fun deleteExpense(id: Long): Long {
        val before = db.expenses().byId(id)?.let { expenseJson(it).toString() }
        db.expenses().delete(id)
        return journal.record("expenses", id, "delete", before = before)
    }

    suspend fun insertMaintenance(m: Maintenance): Long {
        val id = db.maintenance().insert(m.copy(gid = m.gid.ifEmpty { journal.newGid() }))
        return journal.record("maintenance", id, "upsert")
    }

    suspend fun updateMaintenance(m: Maintenance): Long {
        val before = db.maintenance().byId(m.id)?.let { maintenanceJson(it).toString() }
        db.maintenance().update(m)
        return journal.record("maintenance", m.id, "upsert", before = before)
    }

    suspend fun deleteMaintenance(id: Long): Long {
        val before = db.maintenance().byId(id)?.let { maintenanceJson(it).toString() }
        db.maintenance().delete(id)
        return journal.record("maintenance", id, "delete", before = before)
    }
}

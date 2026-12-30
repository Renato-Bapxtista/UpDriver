package app.updriver.data

import kotlinx.coroutines.flow.Flow

/*
 * Agregado do veículo e de quem dirige: frota do motorista, odômetro e a fatia do custo
 * fixo atribuída a cada um.
 */
class VehicleStore internal constructor(private val db: AppDatabase, private val journal: SyncJournal) {

    fun vehiclesFor(userId: Long): Flow<List<Vehicle>> = db.vehicles().forUser(userId)

    fun driversFor(vehicleId: Long): Flow<List<DriverShare>> = db.vehicleDrivers().driversFor(vehicleId)

    suspend fun vehicleById(id: Long): Vehicle? = db.vehicles().byId(id)
    suspend fun vehiclesListFor(userId: Long): List<Vehicle> = db.vehicles().listForUser(userId)

    suspend fun createVehicle(v: Vehicle): Pair<Long, Long> {
        val batch = java.util.UUID.randomUUID().toString()
        val id = db.vehicles().insert(v.copy(gid = v.gid.ifEmpty { journal.newGid() }))
        val cid = journal.record("vehicles", id, "upsert", batch = batch)
        db.vehicleDrivers().insert(VehicleDriver(vehicleId = id, userId = v.ownerUserId, gid = journal.newGid()))
        journal.record("vehicle_drivers", journal.linkRowId(id, v.ownerUserId), "upsert", batch = batch)
        return id to cid
    }

    suspend fun updateVehicle(v: Vehicle): Long {
        val before = db.vehicles().byId(v.id)?.let { vehicleJson(it).toString() }
        db.vehicles().update(v)
        return journal.record("vehicles", v.id, "upsert", before = before)
    }

    // Fatia do custo fixo que o dono atribuiu a cada motorista; sem vínculo o motorista assume tudo.
    suspend fun costShareOf(vehicleId: Long, userId: Long): Int =
        db.vehicleDrivers().byKey(vehicleId, userId)?.costShare ?: 100

    suspend fun linkDriver(vehicleId: Long, userId: Long, costShare: Int = 0): Long? {
        if (db.vehicleDrivers().linksForVehicle(vehicleId).any { it.userId == userId }) return null
        val share = costShare.coerceIn(0, 100)
        db.vehicleDrivers().insert(VehicleDriver(vehicleId = vehicleId, userId = userId, gid = journal.newGid(), costShare = share))
        val cid = journal.record("vehicle_drivers", journal.linkRowId(vehicleId, userId), "upsert")
        moveRemainderToOwner(vehicleId)
        return cid
    }

    suspend fun unlinkDriver(vehicleId: Long, userId: Long): Long {
        val link = db.vehicleDrivers().byKey(vehicleId, userId)
        val before = link?.let { linkJson(it).toString() } ?: linkJson(VehicleDriver(vehicleId, userId)).toString()
        db.vehicleDrivers().delete(vehicleId, userId)
        val cid = journal.record("vehicle_drivers", journal.linkRowId(vehicleId, userId), "delete", before = before)
        // A fatia de quem sai volta para o dono, que é quem decide a divisão.
        val owner = db.vehicles().byId(vehicleId)?.ownerUserId ?: return cid
        val ownerLink = db.vehicleDrivers().byKey(vehicleId, owner)
        if (ownerLink != null && link != null && link.userId != owner) {
            val back = (ownerLink.costShare + link.costShare).coerceAtMost(100)
            if (back != ownerLink.costShare) {
                db.vehicleDrivers().insert(ownerLink.copy(costShare = back))
                journal.record("vehicle_drivers", journal.linkRowId(vehicleId, owner), "upsert", before = linkJson(ownerLink).toString())
            }
        }
        return cid
    }

    // Ao incluir um motorista, o que sobra dos 100% fica com o dono.
    private suspend fun moveRemainderToOwner(vehicleId: Long) {
        val owner = db.vehicles().byId(vehicleId)?.ownerUserId ?: return
        val ownerLink = db.vehicleDrivers().byKey(vehicleId, owner) ?: return
        val others = db.vehicleDrivers().linksForVehicle(vehicleId).filter { it.userId != owner }.sumOf { it.costShare }
        val rest = (100 - others).coerceIn(0, 100)
        if (rest == ownerLink.costShare) return
        db.vehicleDrivers().insert(ownerLink.copy(costShare = rest))
        journal.record("vehicle_drivers", journal.linkRowId(vehicleId, owner), "upsert", before = linkJson(ownerLink).toString())
    }

    // O dono define a porcentagem de cada um; valores que não mudam não geram journal.
    suspend fun setCostShares(vehicleId: Long, shares: Map<Long, Int>) {
        for (l in db.vehicleDrivers().linksForVehicle(vehicleId)) {
            val want = shares[l.userId] ?: continue
            val share = want.coerceIn(0, 100)
            if (share == l.costShare) continue
            db.vehicleDrivers().insert(l.copy(costShare = share))
            journal.record("vehicle_drivers", journal.linkRowId(vehicleId, l.userId), "upsert", before = linkJson(l).toString())
        }
    }
}

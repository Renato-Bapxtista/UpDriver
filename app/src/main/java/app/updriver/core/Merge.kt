package app.updriver.core

// Regras determinísticas de conflito para o sync entre aparelhos (fase 3).
object Merge {
    // Last-write-wins pelo timestamp do journal; empate resolvido pelo deviceId para convergir em qualquer ordem.
    fun localWins(localAt: Long, remoteAt: Long, localDevice: String, remoteDevice: String): Boolean =
        localAt > remoteAt || (localAt == remoteAt && localDevice >= remoteDevice)

    fun canWrite(table: String, ownerUserId: Long, actorUserId: Long, actorIsDriver: Boolean): Boolean = when (table) {
        "users", "shifts", "expenses" -> ownerUserId == actorUserId
        "vehicles", "maintenance", "vehicle_drivers" -> actorIsDriver
        else -> false
    }
}
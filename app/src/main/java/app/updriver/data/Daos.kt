package app.updriver.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE id = :id")
    fun flow(id: Long): Flow<User?>

    @Query("SELECT * FROM users WHERE id = :id")
    suspend fun byId(id: Long): User?

    @Query("SELECT * FROM users WHERE email = :email COLLATE NOCASE LIMIT 1")
    suspend fun byEmail(email: String): User?

    @Query("SELECT * FROM users ORDER BY id ASC")
    suspend fun allList(): List<User>

    @Insert
    suspend fun insert(u: User): Long

    @Update
    suspend fun update(u: User)
    @Query("SELECT * FROM users WHERE gid = :gid LIMIT 1")
    suspend fun byGid(gid: String): User?

    @Query("DELETE FROM users WHERE gid = :gid")
    suspend fun deleteByGid(gid: String)
}

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles WHERE id = :id")
    suspend fun byId(id: Long): Vehicle?

    @Query(
        "SELECT v.* FROM vehicles v INNER JOIN vehicle_drivers d ON d.vehicleId = v.id " +
            "WHERE d.userId = :userId ORDER BY v.id ASC"
    )
    fun forUser(userId: Long): Flow<List<Vehicle>>

    @Query(
        "SELECT v.* FROM vehicles v INNER JOIN vehicle_drivers d ON d.vehicleId = v.id " +
            "WHERE d.userId = :userId ORDER BY v.id ASC"
    )
    suspend fun listForUser(userId: Long): List<Vehicle>

    @Query("SELECT * FROM vehicles ORDER BY id ASC")
    suspend fun allList(): List<Vehicle>

    @Insert
    suspend fun insert(v: Vehicle): Long

    @Update
    suspend fun update(v: Vehicle)

    @Query("DELETE FROM vehicles WHERE id = :id")
    suspend fun delete(id: Long)
    @Query("SELECT * FROM vehicles WHERE gid = :gid LIMIT 1")
    suspend fun byGid(gid: String): Vehicle?

    @Query("DELETE FROM vehicles WHERE gid = :gid")
    suspend fun deleteByGid(gid: String)
}

@Dao
interface VehicleDriverDao {
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insert(link: VehicleDriver)

    @Query("DELETE FROM vehicle_drivers WHERE vehicleId = :vehicleId AND userId = :userId")
    suspend fun delete(vehicleId: Long, userId: Long)

    @Query(
        "SELECT u.*, d.costShare FROM users u INNER JOIN vehicle_drivers d ON d.userId = u.id " +
            "WHERE d.vehicleId = :vehicleId ORDER BY u.id ASC"
    )
    fun driversFor(vehicleId: Long): Flow<List<DriverShare>>

    @Query(
        "SELECT u.*, d.costShare FROM users u INNER JOIN vehicle_drivers d ON d.userId = u.id " +
            "WHERE d.vehicleId = :vehicleId ORDER BY u.id ASC"
    )
    suspend fun withShares(vehicleId: Long): List<DriverShare>

    @Query("SELECT * FROM vehicle_drivers WHERE vehicleId = :vehicleId")
    suspend fun linksForVehicle(vehicleId: Long): List<VehicleDriver>

    @Query("SELECT * FROM vehicle_drivers ORDER BY vehicleId ASC, userId ASC")
    suspend fun allList(): List<VehicleDriver>
    @Query("SELECT * FROM vehicle_drivers WHERE gid = :gid LIMIT 1")
    suspend fun byGid(gid: String): VehicleDriver?

    @Query("SELECT * FROM vehicle_drivers WHERE vehicleId = :vehicleId AND userId = :userId LIMIT 1")
    suspend fun byKey(vehicleId: Long, userId: Long): VehicleDriver?

    @Query("DELETE FROM vehicle_drivers WHERE gid = :gid")
    suspend fun deleteByGid(gid: String)
}

@Dao
interface ChangeLogDao {
    @Insert
    suspend fun insert(entry: ChangeLog): Long

    @Query("SELECT * FROM change_log ORDER BY id ASC")
    suspend fun allList(): List<ChangeLog>

    @Query("SELECT * FROM change_log WHERE id = :id")
    suspend fun byId(id: Long): ChangeLog?

    @Query("SELECT * FROM change_log WHERE batch = :batch ORDER BY id ASC")
    suspend fun byBatch(batch: String): List<ChangeLog>

    @Query("SELECT * FROM change_log ORDER BY id DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<ChangeLog>>

    @Query("SELECT MAX(at) FROM change_log WHERE tableName = :table AND rowId = :rowId")
    suspend fun maxAt(table: String, rowId: Long): Long?

    @Query("UPDATE change_log SET undone = 1 WHERE id = :id")
    suspend fun markUndone(id: Long)
    @Query("SELECT * FROM change_log WHERE device = ''")
    suspend fun legacy(): List<ChangeLog>

    @Query("SELECT * FROM change_log WHERE tableName = 'users' AND actorGid = ''")
    suspend fun userEntriesWithoutActor(): List<ChangeLog>

    @Query("UPDATE change_log SET device = :device, actorGid = :actor WHERE id = :id")
    suspend fun stamp(id: Long, device: String, actor: String)

    @Query("SELECT * FROM change_log WHERE id > :since ORDER BY id ASC LIMIT :limit")
    suspend fun listSince(since: Long, limit: Int): List<ChangeLog>

    @Query("SELECT MAX(id) FROM change_log")
    suspend fun maxId(): Long?

    @Query("SELECT MAX(at) FROM change_log WHERE tableName = :table AND gid = :gid")
    suspend fun maxAtGid(table: String, gid: String): Long?

    @Query("SELECT gid FROM change_log WHERE tableName = :table")
    suspend fun gidsFor(table: String): List<String>

    @Query("SELECT * FROM change_log WHERE tableName = :table AND gid = :gid ORDER BY id DESC LIMIT 1")
    suspend fun latestForGid(table: String, gid: String): ChangeLog?
}

@Dao
interface ShiftDao {
    @Query("SELECT * FROM shifts WHERE userId = :userId ORDER BY startAt DESC")
    fun allForUser(userId: Long): Flow<List<Shift>>

    @Query("SELECT * FROM shifts ORDER BY startAt DESC")
    suspend fun allList(): List<Shift>

    @Query("SELECT * FROM shifts WHERE id = :id")
    suspend fun byId(id: Long): Shift?

    @Query("SELECT * FROM shifts WHERE endAt IS NULL LIMIT 1")
    suspend fun openShift(): Shift?

    @Insert
    suspend fun insert(s: Shift): Long

    @Update
    suspend fun update(s: Shift)

    @Query("DELETE FROM shifts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE shifts SET userId = :userId, vehicleId = :vehicleId WHERE userId = 0")
    suspend fun assignLegacy(userId: Long, vehicleId: Long)

    @Query("UPDATE shifts SET vehicleId = :vehicleId WHERE userId = :userId AND vehicleId = 0")
    suspend fun assignVehicle(userId: Long, vehicleId: Long)
    @Query("SELECT * FROM shifts WHERE gid = :gid LIMIT 1")
    suspend fun byGid(gid: String): Shift?

    @Query("DELETE FROM shifts WHERE gid = :gid")
    suspend fun deleteByGid(gid: String)
}

@Dao
interface PointDao {
    @Query("SELECT * FROM points WHERE shiftId = :shiftId ORDER BY t ASC")
    fun forShift(shiftId: Long): Flow<List<RoutePoint>>

    @Query("SELECT * FROM points WHERE shiftId = :shiftId ORDER BY t ASC")
    suspend fun listForShift(shiftId: Long): List<RoutePoint>

    @Query("SELECT * FROM points WHERE id = :id")
    suspend fun byId(id: Long): RoutePoint?

    @Query("SELECT id FROM points WHERE gid = ''")
    suspend fun emptyGidIds(): List<Long>

    @Insert
    suspend fun insertAll(points: List<RoutePoint>): List<Long>

    @Insert
    suspend fun insert(p: RoutePoint): Long

    @Update
    suspend fun update(p: RoutePoint)

    @Query("DELETE FROM points WHERE shiftId = :shiftId")
    suspend fun deleteForShift(shiftId: Long)

    @Query("DELETE FROM points WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM points ORDER BY t ASC")
    suspend fun allList(): List<RoutePoint>
    @Query("SELECT * FROM points WHERE gid = :gid LIMIT 1")
    suspend fun byGid(gid: String): RoutePoint?

    @Query("DELETE FROM points WHERE gid = :gid")
    suspend fun deleteByGid(gid: String)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE userId = :userId ORDER BY date DESC, id DESC")
    fun allForUser(userId: Long): Flow<List<Expense>>

    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    suspend fun allList(): List<Expense>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun byId(id: Long): Expense?

    @Query("SELECT * FROM expenses WHERE shiftId = :shiftId")
    suspend fun forShift(shiftId: Long): List<Expense>

    @Insert
    suspend fun insert(e: Expense): Long

    @Update
    suspend fun update(e: Expense)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE expenses SET userId = :userId WHERE userId = 0")
    suspend fun assignLegacy(userId: Long)
    @Query("SELECT * FROM expenses WHERE gid = :gid LIMIT 1")
    suspend fun byGid(gid: String): Expense?

    @Query("DELETE FROM expenses WHERE gid = :gid")
    suspend fun deleteByGid(gid: String)
}

@Dao
interface RideDao {
    @Query("SELECT * FROM rides WHERE shiftId = :shiftId ORDER BY at ASC")
    fun forShift(shiftId: Long): Flow<List<Ride>>

    @Query("SELECT * FROM rides WHERE shiftId = :shiftId ORDER BY at ASC")
    suspend fun listForShift(shiftId: Long): List<Ride>

    @Query("SELECT * FROM rides WHERE id = :id")
    suspend fun byId(id: Long): Ride?

    @Query("SELECT * FROM rides ORDER BY at ASC")
    suspend fun allList(): List<Ride>

    @Insert
    suspend fun insert(r: Ride): Long

    @Insert
    suspend fun insertAll(rides: List<Ride>): List<Long>

    @Update
    suspend fun update(r: Ride)

    @Query("DELETE FROM rides WHERE shiftId = :shiftId")
    suspend fun deleteForShift(shiftId: Long)

    @Query("DELETE FROM rides WHERE id = :id")
    suspend fun deleteById(id: Long)
    @Query("SELECT * FROM rides WHERE gid = :gid LIMIT 1")
    suspend fun byGid(gid: String): Ride?

    @Query("DELETE FROM rides WHERE gid = :gid")
    suspend fun deleteByGid(gid: String)
}

@Dao
interface OfferDao {
    @Query("SELECT * FROM offers WHERE shiftId = :shiftId ORDER BY at DESC, id DESC")
    fun forShift(shiftId: Long): Flow<List<Offer>>

    @Query("SELECT * FROM offers WHERE id = :id")
    suspend fun byId(id: Long): Offer?

    @Query(
        "SELECT * FROM offers WHERE shiftId = :shiftId AND platform = :platform AND value BETWEEN :valueLo AND :valueHi " +
            "AND kmPickup = :kmPickup AND kmTrip = :kmTrip AND minPickup = :minPickup AND minTrip = :minTrip " +
            "AND at > :since LIMIT 1"
    )
    suspend fun recentDuplicate(
        shiftId: Long, platform: String, valueLo: Double, valueHi: Double,
        kmPickup: Double, kmTrip: Double, minPickup: Int, minTrip: Int, since: Long
    ): Offer?

    // Mesma oferta relida com km/valor trocado pelo OCR: etapas com tolerância, sem exigir valor igual.
    @Query(
        "SELECT * FROM offers WHERE shiftId = :shiftId AND platform = :platform " +
            "AND kmPickup BETWEEN :kmPickupLo AND :kmPickupHi AND kmTrip BETWEEN :kmTripLo AND :kmTripHi " +
            "AND minPickup = :minPickup AND minTrip = :minTrip AND at > :since LIMIT 1"
    )
    suspend fun recentSimilar(
        shiftId: Long, platform: String, kmPickupLo: Double, kmPickupHi: Double,
        kmTripLo: Double, kmTripHi: Double, minPickup: Int, minTrip: Int, since: Long
    ): Offer?

    // Mesma tarifa relida com etapa trocada ou km/minuto fora da tolerância: ancora no valor
    // e confirma pela estrutura (min de embarque, km de embarque ou etapas invertidas).
    @Query(
        "SELECT * FROM offers WHERE shiftId = :shiftId AND platform = :platform " +
            "AND value BETWEEN :valueLo AND :valueHi AND at > :since " +
            "AND (minPickup = :minPickup OR kmPickup BETWEEN :kmPickupLo AND :kmPickupHi " +
            "OR (kmTrip BETWEEN :kmPickupLo AND :kmPickupHi AND minTrip = :minPickup)) LIMIT 1"
    )
    suspend fun recentSameFare(
        shiftId: Long, platform: String, valueLo: Double, valueHi: Double,
        kmPickupLo: Double, kmPickupHi: Double, minPickup: Int, since: Long
    ): Offer?

    @Query("SELECT * FROM offers ORDER BY at, id")
    suspend fun all(): List<Offer>

    @Insert
    suspend fun insert(o: Offer): Long

    @Update
    suspend fun update(o: Offer)

    @Delete
    suspend fun delete(o: Offer)

    @Query("UPDATE offers SET registeredRideId = :rideId WHERE id = :id")
    suspend fun markRegistered(id: Long, rideId: Long)

    @Query("UPDATE offers SET shiftId = :shiftId WHERE id = :id")
    suspend fun attach(id: Long, shiftId: Long)

    @Query("DELETE FROM offers WHERE shiftId = :shiftId")
    suspend fun deleteForShift(shiftId: Long)

    @Query("SELECT id FROM offers WHERE registeredRideId IS NULL")
    suspend fun unregisteredIds(): List<Long>

    @Query("DELETE FROM offers WHERE registeredRideId IS NULL")
    suspend fun deleteUnregistered(): Int
}

@Dao
interface MaintenanceDao {
    @Query("SELECT * FROM maintenance WHERE vehicleId = :vehicleId ORDER BY id ASC")
    fun allForVehicle(vehicleId: Long): Flow<List<Maintenance>>

    @Query("SELECT * FROM maintenance WHERE id = :id")
    suspend fun byId(id: Long): Maintenance?

    @Query("SELECT * FROM maintenance ORDER BY id ASC")
    suspend fun allList(): List<Maintenance>

    @Insert
    suspend fun insert(m: Maintenance): Long

    @Insert
    suspend fun insertAll(items: List<Maintenance>): List<Long>

    @Update
    suspend fun update(m: Maintenance)

    @Query("DELETE FROM maintenance WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE maintenance SET vehicleId = :vehicleId WHERE vehicleId = 0")
    suspend fun assignLegacy(vehicleId: Long)
    @Query("SELECT * FROM maintenance WHERE gid = :gid LIMIT 1")
    suspend fun byGid(gid: String): Maintenance?

    @Query("DELETE FROM maintenance WHERE gid = :gid")
    suspend fun deleteByGid(gid: String)
}
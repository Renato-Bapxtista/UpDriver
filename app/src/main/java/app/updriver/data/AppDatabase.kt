package app.updriver.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        User::class, Vehicle::class, VehicleDriver::class, ChangeLog::class,
        Shift::class, RoutePoint::class, Expense::class, Ride::class, Offer::class, Maintenance::class
    ],
    version = 10,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun users(): UserDao
    abstract fun vehicles(): VehicleDao
    abstract fun vehicleDrivers(): VehicleDriverDao
    abstract fun changeLog(): ChangeLogDao
    abstract fun shifts(): ShiftDao
    abstract fun points(): PointDao
    abstract fun expenses(): ExpenseDao
    abstract fun rides(): RideDao
    abstract fun offers(): OfferDao
    abstract fun maintenance(): MaintenanceDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS users (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, email TEXT NOT NULL, phone TEXT NOT NULL, city TEXT NOT NULL, " +
                        "passHash TEXT NOT NULL, salt TEXT NOT NULL, goalDaily REAL NOT NULL, createdAt INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS vehicles (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "model TEXT NOT NULL, year INTEGER NOT NULL, plate TEXT NOT NULL, fuelType TEXT NOT NULL, " +
                        "consumoKmL REAL NOT NULL, fuelPrice REAL NOT NULL, odometer REAL NOT NULL, ownerUserId INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS vehicle_drivers (" +
                        "vehicleId INTEGER NOT NULL, userId INTEGER NOT NULL, PRIMARY KEY(vehicleId, userId))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS change_log (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "tableName TEXT NOT NULL, rowId INTEGER NOT NULL, op TEXT NOT NULL, at INTEGER NOT NULL)"
                )
                db.execSQL("ALTER TABLE shifts ADD COLUMN userId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE shifts ADD COLUMN vehicleId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE expenses ADD COLUMN userId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE maintenance ADD COLUMN vehicleId INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE change_log ADD COLUMN before TEXT")
                db.execSQL("ALTER TABLE change_log ADD COLUMN undone INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE change_log ADD COLUMN batch TEXT")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (t in listOf("users", "vehicles", "vehicle_drivers", "shifts", "points", "expenses", "rides", "maintenance")) {
                    db.execSQL("ALTER TABLE $t ADD COLUMN gid TEXT NOT NULL DEFAULT ''")
                }
                db.execSQL("ALTER TABLE change_log ADD COLUMN gid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE change_log ADD COLUMN device TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE change_log ADD COLUMN actorGid TEXT NOT NULL DEFAULT ''")
                for (t in listOf("users", "vehicles", "shifts", "points", "expenses", "rides", "maintenance")) {
                    db.query("SELECT id FROM $t WHERE gid = ''").use { c ->
                        while (c.moveToNext()) {
                            db.execSQL("UPDATE $t SET gid = '${java.util.UUID.randomUUID()}' WHERE id = ${c.getLong(0)}")
                        }
                    }
                }
                db.query("SELECT vehicleId, userId FROM vehicle_drivers WHERE gid = ''").use { c ->
                    while (c.moveToNext()) {
                        db.execSQL(
                            "UPDATE vehicle_drivers SET gid = '${java.util.UUID.randomUUID()}' " +
                                "WHERE vehicleId = ${c.getLong(0)} AND userId = ${c.getLong(1)}"
                        )
                    }
                }
                db.query("SELECT id, tableName, rowId FROM change_log WHERE gid = ''").use { c ->
                    while (c.moveToNext()) {
                        val table = c.getString(1)
                        val rowId = c.getLong(2)
                        val gid = when (table) {
                            "vehicle_drivers" -> queryGid(db, "vehicle_drivers", "vehicleId = ${rowId ushr 32} AND userId = ${rowId and 0xFFFFFFFFL}")
                            "users", "vehicles", "shifts", "points", "expenses", "rides", "maintenance" -> queryGid(db, table, "id = $rowId")
                            else -> ""
                        }
                        if (gid.isNotEmpty()) db.execSQL("UPDATE change_log SET gid = '$gid' WHERE id = ${c.getLong(0)}")
                    }
                }
            }

            private fun queryGid(db: SupportSQLiteDatabase, table: String, where: String): String =
                db.query("SELECT gid FROM $table WHERE $where LIMIT 1").use { c ->
                    if (c.moveToFirst()) c.getString(0) else ""
                }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE rides ADD COLUMN status TEXT NOT NULL DEFAULT 'concluida'")
                db.execSQL("ALTER TABLE expenses ADD COLUMN liters REAL")
                db.execSQL("ALTER TABLE expenses ADD COLUMN pricePerLiter REAL")
                db.execSQL("ALTER TABLE expenses ADD COLUMN station TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN insuranceMonthly REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN financingMonthly REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN docsYearly REAL NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE rides ADD COLUMN boardedAt INTEGER")
                db.execSQL("ALTER TABLE rides ADD COLUMN endedAt INTEGER")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS offers (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "shiftId INTEGER NOT NULL, platform TEXT NOT NULL, value REAL NOT NULL, " +
                        "kmPickup REAL NOT NULL, kmTrip REAL NOT NULL, minPickup INTEGER NOT NULL, minTrip INTEGER NOT NULL, " +
                        "origin TEXT NOT NULL, destination TEXT NOT NULL, rating REAL, at INTEGER NOT NULL, registeredRideId INTEGER)"
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vehicles ADD COLUMN otherMonthly REAL NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE users ADD COLUMN daysOffPerWeek INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vehicle_drivers ADD COLUMN costShare INTEGER NOT NULL DEFAULT 100")
                // A divisão é decisão do dono: enquanto ele não configurar, o custo fixo fica todo com ele.
                db.execSQL(
                    "UPDATE vehicle_drivers SET costShare = 0 " +
                        "WHERE userId NOT IN (SELECT ownerUserId FROM vehicles WHERE vehicles.id = vehicle_drivers.vehicleId)"
                )
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "updriver.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                .build()
    }
}
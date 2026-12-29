package app.updriver.data

import android.content.Context
import android.net.Uri
import app.updriver.core.Geo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

class Repo(private val db: AppDatabase, val device: String = "") {

    var actorGid: String = ""

    fun shiftsFor(userId: Long): Flow<List<Shift>> = db.shifts().allForUser(userId)
    fun expensesFor(userId: Long): Flow<List<Expense>> = db.expenses().allForUser(userId)
    fun maintenanceFor(vehicleId: Long): Flow<List<Maintenance>> = db.maintenance().allForVehicle(vehicleId)
    fun vehiclesFor(userId: Long): Flow<List<Vehicle>> = db.vehicles().forUser(userId)
    fun userFlow(id: Long): Flow<User?> = db.users().flow(id)
    fun driversFor(vehicleId: Long): Flow<List<DriverShare>> = db.vehicleDrivers().driversFor(vehicleId)

    suspend fun withShares(vehicleId: Long): List<DriverShare> = db.vehicleDrivers().withShares(vehicleId)

    fun pointsFlow(shiftId: Long): Flow<List<RoutePoint>> = db.points().forShift(shiftId)
    fun ridesFlow(shiftId: Long): Flow<List<Ride>> = db.rides().forShift(shiftId)
    fun offersFlow(shiftId: Long): Flow<List<Offer>> = db.offers().forShift(shiftId)

    suspend fun offerById(id: Long): Offer? = db.offers().byId(id)

    // Ofertas são locais: sem journal e sem sync. A mesma oferta na tela não vira duplicata em 10 min.
    suspend fun captureOffer(d: app.updriver.core.OfferDraft, at: Long, png: ByteArray? = null): Long? {
        // Sem turno aberto a oferta ainda é guardada (shiftId 0): perder a leitura em silêncio
        // deixava o motorista sem nada na lista, como se a captura tivesse falhado.
        val shiftId = db.shifts().openShift()?.id ?: 0L
        // OCR lê endereços e até o valor de forma diferente a cada passada: assinatura numérica com 1% de tolerância no valor.
        // Ofertas diferentes têm minutos e km parecidos: os casadores frouxos valem só para a mesma
        // tela lida duas vezes, senão engolem a oferta seguinte que chegou parecida.
        val dup = db.offers().recentDuplicate(
            shiftId, d.platform, d.value * 0.99, d.value * 1.01, d.kmPickup, d.kmTrip, d.minPickup, d.minTrip, at - DUP_WINDOW_MS
        ) ?: db.offers().recentSimilar(
            shiftId, d.platform, d.kmPickup - 0.25, d.kmPickup + 0.25, d.kmTrip - 0.25, d.kmTrip + 0.25,
            d.minPickup, d.minTrip, at - SAME_SCREEN_WINDOW_MS
        ) ?: db.offers().recentSameFare(
            shiftId, d.platform, d.value * 0.99, d.value * 1.01, d.kmPickup - 0.25, d.kmPickup + 0.25,
            d.minPickup, at - SAME_SCREEN_WINDOW_MS
        )
        if (dup != null) {
            var cur = dup
            // Passada anterior com decimal engolido: a estimativa da tela diz qual leitura vale.
            // Oferta já registrada como viagem não tem os números mexidos: a viagem já foi criada.
            val est = d.estPerKm
            val kmNew = d.kmPickup + d.kmTrip
            val kmOld = cur.kmPickup + cur.kmTrip
            if (cur.registeredRideId == null && est != null && est > 0 && kmNew > 0 && kmOld > 0) {
                val errNew = kotlin.math.abs(d.value / kmNew - est) / est
                val errOld = kotlin.math.abs(cur.value / kmOld - est) / est
                if (errNew <= 0.25 && errOld > 0.4) cur = cur.copy(value = d.value, kmPickup = d.kmPickup, kmTrip = d.kmTrip)
            }
            val origin = if (app.updriver.core.OfferRules.addressScore(d.origin) > app.updriver.core.OfferRules.addressScore(cur.origin)) d.origin else cur.origin
            val destination = if (app.updriver.core.OfferRules.addressScore(d.destination) > app.updriver.core.OfferRules.addressScore(cur.destination)) d.destination else cur.destination
            cur = cur.copy(origin = origin, destination = destination)
            if (cur != dup) db.offers().update(cur)
            if (png != null && cur.registeredRideId == null) app.updriver.core.OfferShots.saveOfferShot(dup.id, png)
            return dup.id
        }
        val id = db.offers().insert(
            Offer(
                shiftId = shiftId, platform = d.platform, value = d.value,
                kmPickup = d.kmPickup, kmTrip = d.kmTrip, minPickup = d.minPickup, minTrip = d.minTrip,
                origin = d.origin, destination = d.destination, rating = d.rating, at = at
            )
        )
        if (png != null) app.updriver.core.OfferShots.saveOfferShot(id, png)
        return id
    }

    // Print pedido para uma oferta já na lista: anexa a imagem e só melhora o que o OCR leu a mais,
    // sem inserir linha nova — o frame pode ter números lidos diferente da primeira passada.
    suspend fun attachOfferShot(offerId: Long, png: ByteArray?, d: app.updriver.core.OfferDraft?) {
        val o = db.offers().byId(offerId) ?: return
        if (png != null && o.registeredRideId == null) app.updriver.core.OfferShots.saveOfferShot(offerId, png)
        if (d == null || o.registeredRideId != null) return
        val origin = if (app.updriver.core.OfferRules.addressScore(d.origin) > app.updriver.core.OfferRules.addressScore(o.origin)) d.origin else o.origin
        val destination = if (app.updriver.core.OfferRules.addressScore(d.destination) > app.updriver.core.OfferRules.addressScore(o.destination)) d.destination else o.destination
        if (origin != o.origin || destination != o.destination) db.offers().update(o.copy(origin = origin, destination = destination))
    }

    suspend fun deleteOffer(id: Long) {
        db.offers().byId(id)?.let { db.offers().delete(it) }
        app.updriver.core.OfferShots.deleteOfferShot(id)
    }

    // Encerrou o turno: oferta que não virou viagem não tem por que continuar no aparelho.
    suspend fun purgeUnregisteredOffers() {
        val ids = db.offers().unregisteredIds()
        if (ids.isNotEmpty()) {
            db.offers().deleteUnregistered()
            ids.forEach { app.updriver.core.OfferShots.deleteOfferShot(it) }
        }
        app.updriver.core.OfferShots.sweep()
    }

    // Leituras repetidas da mesma oferta antes da dedup numérica: funde mantendo a viagem já registrada.
    suspend fun mergeDuplicateOffers() {
        val groups = ArrayList<MutableList<Offer>>()
        for (o in db.offers().all()) {
            val g = groups.lastOrNull {
                it[0].shiftId == o.shiftId && it[0].platform == o.platform &&
                    kotlin.math.abs(it[0].value - o.value) <= it[0].value * 0.01 &&
                    it[0].kmPickup == o.kmPickup && it[0].kmTrip == o.kmTrip &&
                    it[0].minPickup == o.minPickup && it[0].minTrip == o.minTrip &&
                    o.at - it[0].at <= DUP_WINDOW_MS
            }
            if (g != null) g.add(o) else groups.add(mutableListOf(o))
        }
        for (g in groups) {
            if (g.size < 2) continue
            val keep = g.firstOrNull { it.registeredRideId != null }
                ?: g.maxByOrNull { app.updriver.core.OfferRules.addressScore(it.origin) + app.updriver.core.OfferRules.addressScore(it.destination) }!!
            val origin = g.maxByOrNull { app.updriver.core.OfferRules.addressScore(it.origin) }!!.origin
            val destination = g.maxByOrNull { app.updriver.core.OfferRules.addressScore(it.destination) }!!.destination
            val bestO = if (app.updriver.core.OfferRules.addressScore(origin) > app.updriver.core.OfferRules.addressScore(keep.origin)) origin else keep.origin
            val bestD = if (app.updriver.core.OfferRules.addressScore(destination) > app.updriver.core.OfferRules.addressScore(keep.destination)) destination else keep.destination
            if (keep.origin != bestO || keep.destination != bestD) {
                db.offers().update(keep.copy(origin = bestO, destination = bestD))
            }
            for (o in g) if (o.id != keep.id) {
                db.offers().delete(o)
                app.updriver.core.OfferShots.deleteOfferShot(o.id)
            }
        }
    }

    // km de oferta antiga lido sem separador decimal pelo OCR ("7.5" virou 75): R$/km absurdo denuncia.
    suspend fun repairImplausibleKm() {
        for (o in db.offers().all()) {
            val total = o.kmPickup + o.kmTrip
            if (total <= 0 || o.value / total >= 0.7) continue
            val fixed = listOf(o.copy(kmTrip = o.kmTrip / 10), o.copy(kmPickup = o.kmPickup / 10))
                .firstOrNull {
                    val t = it.kmPickup + it.kmTrip
                    t > 0 && o.value / t in 0.7..5.0
                } ?: continue
            db.offers().update(fixed)
        }
    }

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
            if (s.fuelCost != fuel || s.otherCost != other) updateShift(s.copy(fuelCost = fuel, otherCost = other))
        }
    }

    suspend fun reconcileAllCosts() {
        for ((u, d) in db.expenses().allList().map { it.userId to it.date }.distinct()) {
            reconcileShiftCosts(d, u)
        }
    }

    suspend fun markOfferRegistered(offerId: Long, rideId: Long) = db.offers().markRegistered(offerId, rideId)

    suspend fun attachOffer(offerId: Long, shiftId: Long) = db.offers().attach(offerId, shiftId)

    private suspend fun journal(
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

    suspend fun maxJournalId(): Long = db.changeLog().maxId() ?: 0L

    suspend fun versionOfGid(table: String, gid: String): Long? = db.changeLog().maxAtGid(table, gid)

    private fun newGid(): String = java.util.UUID.randomUUID().toString()

    private suspend fun userGidOf(id: Long): String = db.users().byId(id)?.gid ?: ""
    private suspend fun vehicleGidOf(id: Long): String = db.vehicles().byId(id)?.gid ?: ""
    private suspend fun shiftGidOf(id: Long): String = db.shifts().byId(id)?.gid ?: ""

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
        "vehicles" -> db.vehicles().byGid(gid)?.let { vehicleJson(it).put("gid", it.gid).put("ownerGid", userGidOf(it.ownerUserId)) }
        "vehicle_drivers" -> db.vehicleDrivers().byGid(gid)?.let {
            linkJson(it).put("gid", it.gid).put("vehicleGid", vehicleGidOf(it.vehicleId)).put("userGid", userGidOf(it.userId))
        }
        "shifts" -> db.shifts().byGid(gid)?.let { shiftJson(it).put("gid", it.gid).put("userGid", userGidOf(it.userId)).put("vehicleGid", vehicleGidOf(it.vehicleId)) }
        "expenses" -> db.expenses().byGid(gid)?.let {
            expenseJson(it).put("gid", it.gid).put("userGid", userGidOf(it.userId))
                .put("shiftGid", it.shiftId?.let { s -> shiftGidOf(s) } ?: JSONObject.NULL)
        }
        "maintenance" -> db.maintenance().byGid(gid)?.let { maintenanceJson(it).put("gid", it.gid).put("vehicleGid", vehicleGidOf(it.vehicleId)) }
        "rides" -> db.rides().byGid(gid)?.let { rideJson(it).put("gid", it.gid).put("shiftGid", shiftGidOf(it.shiftId)) }
        "points" -> db.points().byGid(gid)?.let { pointJson(it).put("gid", it.gid).put("shiftGid", shiftGidOf(it.shiftId)) }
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
            "shifts" -> ownerGidOfShift(gid, row) == actor
            "expenses" -> ownerGidOfExpense(gid, row) == actor
            "points", "rides" -> ownerGidOfChild(table, gid, row) == actor
            "vehicles" -> {
                val owner = if (row != null) row.optString("ownerGid")
                else db.vehicles().byGid(gid)?.let { userGidOf(it.ownerUserId) } ?: ""
                owner == actor && db.users().byGid(actor) != null
            }
            "vehicle_drivers" -> {
                val vGid = if (row != null) row.optString("vehicleGid")
                else db.vehicleDrivers().byGid(gid)?.let { vehicleGidOf(it.vehicleId) } ?: ""
                val v = db.vehicles().byGid(vGid)
                v != null && userGidOf(v.ownerUserId) == actor
            }
            "maintenance" -> {
                val vGid = when {
                    row != null -> row.optString("vehicleGid")
                    else -> db.maintenance().byGid(gid)?.let { vehicleGidOf(it.vehicleId) } ?: ""
                }
                val v = db.vehicles().byGid(vGid)
                val u = db.users().byGid(actor)
                v != null && u != null && db.vehicleDrivers().byKey(v.id, u.id) != null
            }
            else -> false
        }
        if (!allowed) return false
        val localAt = versionOfGid(table, gid)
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
            if (rideShift != null) recalcShiftFromRides(rideShift)
            journalRemote(table, localId ?: 0L, "delete", at, remoteDevice, actor, gid)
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
                recalcShiftFromRides(s.id)
                id
            }
            "points" -> {
                val s = db.shifts().byGid(row.getString("shiftGid")) ?: return false
                val p = pointFrom(row).copy(id = 0, gid = gid, shiftId = s.id)
                upsertByGid(db.points().byGid(gid)?.id, p, { e, id -> e.copy(id = id) }, { db.points().insert(it) }, { db.points().update(it) })
            }
            else -> return false
        }
        journalRemote(table, localId ?: 0L, "upsert", at, remoteDevice, actor, gid)
        return true
    }

    private suspend fun ownerGidOfShift(gid: String, row: JSONObject?): String =
        row?.optString("userGid") ?: db.shifts().byGid(gid)?.let { userGidOf(it.userId) } ?: ""

    private suspend fun ownerGidOfExpense(gid: String, row: JSONObject?): String =
        row?.optString("userGid") ?: db.expenses().byGid(gid)?.let { userGidOf(it.userId) } ?: ""

    private suspend fun ownerGidOfChild(table: String, gid: String, row: JSONObject?): String {
        val shiftGid = row?.optString("shiftGid") ?: when (table) {
            "points" -> db.points().byGid(gid)?.let { shiftGidOf(it.shiftId) }
            else -> db.rides().byGid(gid)?.let { shiftGidOf(it.shiftId) }
        } ?: return ""
        return db.shifts().byGid(shiftGid)?.let { userGidOf(it.userId) } ?: ""
    }

    private suspend fun <T> upsertByGid(existingId: Long?, entity: T, withId: (T, Long) -> T, insert: suspend (T) -> Long, update: suspend (T) -> Unit): Long {
        return if (existingId == null) insert(entity) else { update(withId(entity, existingId)); existingId }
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
    private fun linkRowId(vehicleId: Long, userId: Long): Long = (vehicleId shl 32) or userId

    fun historyFlow(limit: Int = 100): Flow<List<ChangeLog>> = db.changeLog().recent(limit)

    suspend fun versionOf(table: String, rowId: Long): Long? = db.changeLog().maxAt(table, rowId)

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
                    recalcShiftFromRides(rideFrom(j).shiftId)
                }
            }
            journal(e.tableName, e.rowId, "upsert", batch = batch)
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
                recalcShiftFromRides(JSONObject(current).getLong("shiftId"))
            }
            journal(e.tableName, e.rowId, "delete", before = current, batch = batch)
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
                    recalcShiftFromRides(rideFrom(j).shiftId)
                }
            }
            journal(e.tableName, e.rowId, "upsert", before = current, batch = batch)
        }
    }

    private fun expenseJson(e: Expense) = JSONObject().apply {
        put("id", e.id); put("userId", e.userId); put("date", e.date); put("category", e.category)
        put("description", e.description); put("amount", e.amount); put("shiftId", e.shiftId ?: JSONObject.NULL)
        put("liters", e.liters ?: JSONObject.NULL); put("pricePerLiter", e.pricePerLiter ?: JSONObject.NULL)
        put("station", e.station)
    }

    private fun expenseFrom(j: JSONObject) = Expense(
        id = j.getLong("id"), userId = j.optLong("userId", 0), date = j.getString("date"),
        category = j.getString("category"), description = j.getString("description"),
        amount = j.getDouble("amount"), shiftId = if (j.isNull("shiftId")) null else j.getLong("shiftId"),
        liters = if (j.isNull("liters")) null else j.optDouble("liters"),
        pricePerLiter = if (j.isNull("pricePerLiter")) null else j.optDouble("pricePerLiter"),
        station = j.optString("station", "")
    )

    private fun maintenanceJson(m: Maintenance) = JSONObject().apply {
        put("id", m.id); put("vehicleId", m.vehicleId); put("title", m.title)
        put("dueKm", m.dueKm ?: JSONObject.NULL); put("dueDate", m.dueDate ?: JSONObject.NULL)
        put("done", m.done); put("cost", m.cost)
    }

    private fun maintenanceFrom(j: JSONObject) = Maintenance(
        id = j.getLong("id"), vehicleId = j.optLong("vehicleId", 0), title = j.getString("title"),
        dueKm = if (j.isNull("dueKm")) null else j.getDouble("dueKm"),
        dueDate = if (j.isNull("dueDate")) null else j.getString("dueDate"),
        done = j.optBoolean("done", false), cost = j.optDouble("cost", 0.0)
    )

    private fun vehicleJson(v: Vehicle) = JSONObject().apply {
        put("id", v.id); put("model", v.model); put("year", v.year); put("plate", v.plate)
        put("fuelType", v.fuelType); put("consumoKmL", v.consumoKmL)
        put("fuelPrice", v.fuelPrice); put("odometer", v.odometer); put("ownerUserId", v.ownerUserId)
        put("insuranceMonthly", v.insuranceMonthly); put("financingMonthly", v.financingMonthly); put("docsYearly", v.docsYearly)
        put("otherMonthly", v.otherMonthly)
    }

    private fun vehicleFrom(j: JSONObject) = Vehicle(
        id = j.getLong("id"), model = j.getString("model"), year = j.getInt("year"), plate = j.getString("plate"),
        fuelType = j.getString("fuelType"), consumoKmL = j.getDouble("consumoKmL"),
        fuelPrice = j.getDouble("fuelPrice"), odometer = j.getDouble("odometer"),
        ownerUserId = j.optLong("ownerUserId", 0),
        insuranceMonthly = j.optDouble("insuranceMonthly", 0.0),
        financingMonthly = j.optDouble("financingMonthly", 0.0),
        docsYearly = j.optDouble("docsYearly", 0.0),
        otherMonthly = j.optDouble("otherMonthly", 0.0)
    )

    private fun linkJson(l: VehicleDriver) = JSONObject().apply {
        put("vehicleId", l.vehicleId); put("userId", l.userId); put("costShare", l.costShare)
    }

    private fun linkFrom(j: JSONObject) = VehicleDriver(
        vehicleId = j.getLong("vehicleId"), userId = j.getLong("userId"), costShare = j.optInt("costShare", 100)
    )

    private fun shiftJson(s: Shift) = JSONObject().apply {
        put("id", s.id); put("userId", s.userId); put("vehicleId", s.vehicleId)
        put("date", s.date); put("startAt", s.startAt)
        put("endAt", s.endAt ?: JSONObject.NULL); put("km", s.km); put("revenue", s.revenue)
        put("fuelCost", s.fuelCost); put("otherCost", s.otherCost); put("rides", s.rides)
        put("onlineSec", s.onlineSec); put("tripSec", s.tripSec); put("pausedSec", s.pausedSec)
        put("odoStart", s.odoStart ?: JSONObject.NULL); put("odoEnd", s.odoEnd ?: JSONObject.NULL)
        put("gpsMode", s.gpsMode); put("note", s.note)
    }

    private fun shiftFrom(j: JSONObject) = Shift(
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

    private fun pointJson(p: RoutePoint) = JSONObject().apply {
        put("id", p.id); put("shiftId", p.shiftId); put("lat", p.lat); put("lng", p.lng); put("t", p.t)
    }

    private fun pointFrom(j: JSONObject) = RoutePoint(
        id = j.getLong("id"), shiftId = j.getLong("shiftId"), lat = j.getDouble("lat"),
        lng = j.getDouble("lng"), t = j.getLong("t")
    )

    private fun rideJson(r: Ride) = JSONObject().apply {
        put("id", r.id); put("shiftId", r.shiftId); put("platform", r.platform); put("origin", r.origin)
        put("destination", r.destination); put("value", r.value); put("km", r.km)
        put("minutes", r.minutes); put("at", r.at); put("status", r.status)
        put("boardedAt", r.boardedAt ?: JSONObject.NULL); put("endedAt", r.endedAt ?: JSONObject.NULL)
    }

    private fun rideFrom(j: JSONObject) = Ride(
        id = j.getLong("id"), shiftId = j.getLong("shiftId"), platform = j.getString("platform"),
        origin = j.getString("origin"), destination = j.getString("destination"),
        value = j.getDouble("value"), km = j.getDouble("km"), minutes = j.getInt("minutes"), at = j.getLong("at"),
        status = j.optString("status", "concluida"),
        boardedAt = if (j.isNull("boardedAt")) null else j.optLong("boardedAt"),
        endedAt = if (j.isNull("endedAt")) null else j.optLong("endedAt")
    )

    private fun userJson(u: User) = JSONObject().apply {
        put("id", u.id); put("name", u.name); put("email", u.email)
        put("phone", u.phone); put("city", u.city)
        put("passHash", u.passHash); put("salt", u.salt)
        put("goalDaily", u.goalDaily); put("createdAt", u.createdAt)
        put("daysOffPerWeek", u.daysOffPerWeek)
    }

    suspend fun shiftById(id: Long): Shift? = db.shifts().byId(id)
    suspend fun openShift(): Shift? = db.shifts().openShift()

    suspend fun insertShift(s: Shift): Long {
        val id = db.shifts().insert(s.copy(gid = s.gid.ifEmpty { newGid() }))
        journal("shifts", id, "upsert")
        return id
    }

    suspend fun updateShift(s: Shift) {
        // O tick do GPS monta um Shift parcial: sem merge, gid/note/odoEnd/custos eram zerados a cada segundo.
        val old = db.shifts().byId(s.id)
        val merged = s.copy(
            gid = (old?.gid ?: s.gid).ifEmpty { newGid() },
            note = s.note.ifEmpty { old?.note ?: "" },
            odoEnd = s.odoEnd ?: old?.odoEnd,
            fuelCost = if (s.fuelCost == 0.0) old?.fuelCost ?: 0.0 else s.fuelCost
        )
        db.shifts().update(merged)
        journal("shifts", s.id, "upsert")
    }

    suspend fun insertPoints(points: List<RoutePoint>, batch: String? = null) {
        if (points.isEmpty()) return
        db.points().insertAll(points.map { it.copy(gid = it.gid.ifEmpty { newGid() }) }).forEach { journal("points", it, "upsert", batch = batch) }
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
        val id = db.rides().insert(r.copy(gid = r.gid.ifEmpty { newGid() }))
        journal("rides", id, "upsert")
        return id
    }

    suspend fun rideById(id: Long): Ride? = db.rides().byId(id)

    suspend fun updateRide(r: Ride): Long {
        val before = db.rides().byId(r.id)?.let { rideJson(it).toString() }
        db.rides().update(r)
        val cid = journal("rides", r.id, "upsert", before = before)
        recalcShiftFromRides(r.shiftId)
        return cid
    }

    suspend fun deleteRide(id: Long): Long {
        val r = db.rides().byId(id) ?: return 0L
        val before = rideJson(r).toString()
        db.rides().deleteById(id)
        val cid = journal("rides", id, "delete", before = before)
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

    suspend fun expensesForShift(id: Long): List<Expense> = db.expenses().forShift(id)

    suspend fun insertExpense(e: Expense): Long {
        val id = db.expenses().insert(e.copy(gid = e.gid.ifEmpty { newGid() }))
        return journal("expenses", id, "upsert")
    }

    // Parcelas de um mesmo custo: um batch só, para o desfazer remover todas juntas.
    suspend fun insertExpenses(list: List<Expense>): Long {
        val batch = java.util.UUID.randomUUID().toString()
        var first = 0L
        for (e in list) {
            val id = db.expenses().insert(e.copy(gid = e.gid.ifEmpty { newGid() }))
            val cid = journal("expenses", id, "upsert", batch = batch)
            if (first == 0L) first = cid
        }
        return first
    }

    suspend fun updateExpense(e: Expense): Long {
        val before = db.expenses().byId(e.id)?.let { expenseJson(it).toString() }
        db.expenses().update(e)
        return journal("expenses", e.id, "upsert", before = before)
    }

    suspend fun expenseById(id: Long): Expense? = db.expenses().byId(id)

    suspend fun deleteExpense(id: Long): Long {
        val before = db.expenses().byId(id)?.let { expenseJson(it).toString() }
        db.expenses().delete(id)
        return journal("expenses", id, "delete", before = before)
    }

    suspend fun insertMaintenance(m: Maintenance): Long {
        val id = db.maintenance().insert(m.copy(gid = m.gid.ifEmpty { newGid() }))
        return journal("maintenance", id, "upsert")
    }

    suspend fun updateMaintenance(m: Maintenance): Long {
        val before = db.maintenance().byId(m.id)?.let { maintenanceJson(it).toString() }
        db.maintenance().update(m)
        return journal("maintenance", m.id, "upsert", before = before)
    }

    suspend fun deleteMaintenance(id: Long): Long {
        val before = db.maintenance().byId(id)?.let { maintenanceJson(it).toString() }
        db.maintenance().delete(id)
        return journal("maintenance", id, "delete", before = before)
    }

    suspend fun deleteShiftCascade(id: Long): Long {
        val batch = java.util.UUID.randomUUID().toString()
        val before = db.shifts().byId(id)?.let { shiftJson(it).toString() }
        db.points().listForShift(id).forEach { journal("points", it.id, "delete", before = pointJson(it).toString(), batch = batch) }
        db.rides().listForShift(id).forEach { journal("rides", it.id, "delete", before = rideJson(it).toString(), batch = batch) }
        db.points().deleteForShift(id)
        db.rides().deleteForShift(id)
        db.offers().deleteForShift(id)
        db.shifts().delete(id)
        return journal("shifts", id, "delete", before = before, batch = batch)
    }

    suspend fun restoreShiftBundle(shift: Shift, points: List<RoutePoint>, rides: List<Ride>) {
        val batch = java.util.UUID.randomUUID().toString()
        db.shifts().insert(shift.copy(gid = shift.gid.ifEmpty { newGid() }))
        journal("shifts", shift.id, "upsert", batch = batch)
        if (points.isNotEmpty()) insertPoints(points, batch)
        if (rides.isNotEmpty()) db.rides().insertAll(rides.map { it.copy(gid = it.gid.ifEmpty { newGid() }) }).forEach { journal("rides", it, "upsert", batch = batch) }
    }

    suspend fun userById(id: Long): User? = db.users().byId(id)
    suspend fun userByEmail(email: String): User? = db.users().byEmail(email.trim())
    suspend fun userByGid(gid: String): User? = db.users().byGid(gid)

    // PBKDF2 custa centenas de milissegundos: nenhum dos dois pode rodar na main thread
    // de viewModelScope, senão a tela congela no login.
    private suspend fun deriveHash(password: String, salt: String): String =
        withContext(Dispatchers.Default) { Auth.hash(password, salt) }

    private suspend fun checkPassword(password: String, salt: String, stored: String): Boolean =
        withContext(Dispatchers.Default) { Auth.verify(password, salt, stored) }

    suspend fun createUser(name: String, email: String, city: String, phone: String, password: String): User? {
        val normalized = email.trim().lowercase()
        if (db.users().byEmail(normalized) != null) return null
        val salt = Auth.newSalt()
        val u = User(
            name = name.trim(), email = normalized, phone = phone.trim(), city = city.trim(),
            passHash = deriveHash(password, salt), salt = salt
        )
        val id = db.users().insert(u.copy(gid = u.gid.ifEmpty { newGid() }))
        journal("users", id, "upsert")
        return u.copy(id = id)
    }

    suspend fun authenticate(email: String, password: String): User? {
        val u = db.users().byEmail(email.trim()) ?: return null
        if (!checkPassword(password, u.salt, u.passHash)) return null
        if (Auth.isLegacy(u.passHash)) {
            val salt = Auth.newSalt()
            val upgraded = u.copy(salt = salt, passHash = deriveHash(password, salt))
            db.users().update(upgraded)
            journal("users", upgraded.id, "upsert")
            return upgraded
        }
        return u
    }

    suspend fun updateUser(u: User) {
        db.users().update(u)
        journal("users", u.id, "upsert")
    }

    suspend fun vehicleById(id: Long): Vehicle? = db.vehicles().byId(id)
    suspend fun vehiclesListFor(userId: Long): List<Vehicle> = db.vehicles().listForUser(userId)

    suspend fun createVehicle(v: Vehicle): Pair<Long, Long> {
        val batch = java.util.UUID.randomUUID().toString()
        val id = db.vehicles().insert(v.copy(gid = v.gid.ifEmpty { newGid() }))
        val cid = journal("vehicles", id, "upsert", batch = batch)
        db.vehicleDrivers().insert(VehicleDriver(vehicleId = id, userId = v.ownerUserId, gid = newGid()))
        journal("vehicle_drivers", linkRowId(id, v.ownerUserId), "upsert", batch = batch)
        return id to cid
    }

    suspend fun updateVehicle(v: Vehicle): Long {
        val before = db.vehicles().byId(v.id)?.let { vehicleJson(it).toString() }
        db.vehicles().update(v)
        return journal("vehicles", v.id, "upsert", before = before)
    }

    // Fatia do custo fixo que o dono atribuiu a cada motorista; sem vínculo o motorista assume tudo.
    suspend fun costShareOf(vehicleId: Long, userId: Long): Int =
        db.vehicleDrivers().byKey(vehicleId, userId)?.costShare ?: 100

    suspend fun linkDriver(vehicleId: Long, userId: Long, costShare: Int = 0): Long? {
        if (db.vehicleDrivers().linksForVehicle(vehicleId).any { it.userId == userId }) return null
        val share = costShare.coerceIn(0, 100)
        db.vehicleDrivers().insert(VehicleDriver(vehicleId = vehicleId, userId = userId, gid = newGid(), costShare = share))
        val cid = journal("vehicle_drivers", linkRowId(vehicleId, userId), "upsert")
        moveRemainderToOwner(vehicleId)
        return cid
    }

    suspend fun unlinkDriver(vehicleId: Long, userId: Long): Long {
        val link = db.vehicleDrivers().byKey(vehicleId, userId)
        val before = link?.let { linkJson(it).toString() } ?: linkJson(VehicleDriver(vehicleId, userId)).toString()
        db.vehicleDrivers().delete(vehicleId, userId)
        val cid = journal("vehicle_drivers", linkRowId(vehicleId, userId), "delete", before = before)
        // A fatia de quem sai volta para o dono, que é quem decide a divisão.
        val owner = db.vehicles().byId(vehicleId)?.ownerUserId ?: return cid
        val ownerLink = db.vehicleDrivers().byKey(vehicleId, owner)
        if (ownerLink != null && link != null && link.userId != owner) {
            val back = (ownerLink.costShare + link.costShare).coerceAtMost(100)
            if (back != ownerLink.costShare) {
                db.vehicleDrivers().insert(ownerLink.copy(costShare = back))
                journal("vehicle_drivers", linkRowId(vehicleId, owner), "upsert", before = linkJson(ownerLink).toString())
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
        journal("vehicle_drivers", linkRowId(vehicleId, owner), "upsert", before = linkJson(ownerLink).toString())
    }

    // O dono define a porcentagem de cada um; valores que não mudam não geram journal.
    suspend fun setCostShares(vehicleId: Long, shares: Map<Long, Int>) {
        for (l in db.vehicleDrivers().linksForVehicle(vehicleId)) {
            val want = shares[l.userId] ?: continue
            val share = want.coerceIn(0, 100)
            if (share == l.costShare) continue
            db.vehicleDrivers().insert(l.copy(costShare = share))
            journal("vehicle_drivers", linkRowId(vehicleId, l.userId), "upsert", before = linkJson(l).toString())
        }
    }

    suspend fun seedIfEmpty(prefs: Prefs) {
        ensureLegacy(prefs)
        repairWipedGids(prefs.longMap("syncCursors").values.maxOrNull() ?: 0L)
        if (prefs.state.value.seeded) return
        if (db.users().allList().isNotEmpty()) {
            prefs.update { it.copy(seeded = true) }
            return
        }
        val (userId, vehicleId) = createDemoAccount()
        seedDemo(userId, vehicleId)
        ensureGids()
        prefs.update { it.copy(seeded = true) }
    }

    private suspend fun ensureLegacy(prefs: Prefs) {
        val legacy = prefs.legacy ?: return
        val salt = Auth.newSalt()
        val userId = db.users().insert(
            User(
                name = legacy.userName, email = legacy.userEmail.trim().lowercase(),
                phone = legacy.userPhone, city = legacy.userCity,
                passHash = deriveHash("demo123", salt), salt = salt, goalDaily = legacy.goalDaily
            )
        )
        val lv = legacy.vehicle
        val vehicleId = db.vehicles().insert(
            Vehicle(
                model = lv.model, year = lv.year, plate = lv.plate, fuelType = lv.fuelType,
                consumoKmL = lv.consumoKmL, fuelPrice = lv.fuelPrice, odometer = lv.odometer,
                ownerUserId = userId
            )
        )
        db.vehicleDrivers().insert(VehicleDriver(vehicleId = vehicleId, userId = userId))
        db.shifts().assignLegacy(userId, vehicleId)
        db.expenses().assignLegacy(userId)
        db.maintenance().assignLegacy(vehicleId)
        ensureGids()
        prefs.update {
            it.copy(
                currentUserId = if (legacy.loggedIn) userId else 0,
                currentVehicleId = if (legacy.loggedIn) vehicleId else 0,
                seeded = true
            )
        }
    }

    private suspend fun createDemoAccount(): Pair<Long, Long> {
        val salt = Auth.newSalt()
        val userId = db.users().insert(
            User(
                gid = DEMO_USER_GID,
                name = "Carlos Silva", email = "carlos.silva@email.com",
                phone = "(11) 98765-4321", city = "São Paulo, SP",
                passHash = deriveHash("demo123", salt), salt = salt, goalDaily = 600.0
            )
        )
        val vehicleId = db.vehicles().insert(
            Vehicle(
                gid = DEMO_VEHICLE_GID,
                model = "Honda Civic", year = 2020, plate = "ABC-1234", fuelType = "Gasolina",
                consumoKmL = 12.5, fuelPrice = 6.29, odometer = 58420.0, ownerUserId = userId,
                insuranceMonthly = 150.0, financingMonthly = 900.0, docsYearly = 1200.0
            )
        )
        db.vehicleDrivers().insert(VehicleDriver(vehicleId = vehicleId, userId = userId, gid = demoGid("link")))
        return userId to vehicleId
    }

    suspend fun resetDemo(prefs: Prefs) = withContext(Dispatchers.IO) {
        db.clearAllTables()
        val (userId, vehicleId) = createDemoAccount()
        seedDemo(userId, vehicleId)
        ensureGids()
        prefs.update {
            it.copy(
                currentUserId = userId, currentVehicleId = vehicleId, seeded = true,
                expMonthOffset = 0, expCategory = "todas", shiftFilter = "todos"
            )
        }
    }

    private suspend fun seedDemo(userId: Long, vehicleId: Long) {
        val rnd = Random(42)
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val consumo = 12.5
        val fuelPrice = 6.29
        val odometer = 58420.0

        for (i in 1..14) {
            if (i % 7 == 0) continue
            val date = today.minusDays(i.toLong())
            val startHour = 6 + rnd.nextInt(3)
            val startAt = date.atTime(LocalTime.of(startHour, rnd.nextInt(60))).atZone(zone).toInstant().toEpochMilli()
            val durH = 6.0 + rnd.nextDouble() * 3.0
            val endAt = startAt + (durH * 3600_000).toLong()
            val km = 120.0 + rnd.nextDouble() * 140.0
            val rides = 12 + rnd.nextInt(14)
            val revenue = km * (2.1 + rnd.nextDouble() * 1.1) + rides * 2.5
            val fuel = km / consumo * fuelPrice
            val other = 15.0 + rnd.nextDouble() * 45.0
            val totalSec = (durH * 3600).toInt()
            val tripSec = (totalSec * (0.42 + rnd.nextDouble() * 0.15)).toInt()
            val pausedSec = (totalSec * (0.06 + rnd.nextDouble() * 0.05)).toInt()
            val shift = Shift(
                gid = demoGid("shift-$i"),
                userId = userId,
                vehicleId = vehicleId,
                date = date.toString(),
                startAt = startAt,
                endAt = endAt,
                km = km,
                revenue = revenue,
                fuelCost = fuel,
                otherCost = other,
                rides = rides,
                onlineSec = totalSec - tripSec - pausedSec,
                tripSec = tripSec,
                pausedSec = pausedSec,
                odoStart = odometer - i * 180.0,
                odoEnd = odometer - i * 180.0 + km,
                gpsMode = "gps"
            )
            val id = db.shifts().insert(shift)
            val pts = ArrayList<RoutePoint>()
            val steps = (durH * 12).toInt()
            for (s in 0..steps) {
                val p = Geo.simPoint(s * 300.0, 9.0)
                pts.add(RoutePoint(gid = demoGid("point-$i-$s"), shiftId = id, lat = p.lat, lng = p.lng, t = startAt + s * 300_000L))
            }
            db.points().insertAll(pts)
            val rideList = ArrayList<Ride>()
            for (r in 0 until minOf(rides, 6)) {
                val at = startAt + ((r + 1) * (durH * 3600_000 / (minOf(rides, 6) + 1))).toLong()
                rideList.add(
                    Ride(
                        gid = demoGid("ride-$i-$r"),
                        shiftId = id,
                        platform = listOf("Uber", "99", "inDrive")[r % 3],
                        origin = listOf("Av. Paulista", "Pinheiros", "Vila Mariana", "Moema", "Itaim Bibi", "Centro")[r % 6],
                        destination = listOf("GRU Airport", "Barra Funda", "Brooklin", "Santana", "Lapa", "Tatuapé")[r % 6],
                        value = 18.0 + rnd.nextDouble() * 55.0,
                        km = 4.0 + rnd.nextDouble() * 18.0,
                        minutes = 8 + rnd.nextInt(35),
                        at = at
                    )
                )
            }
            db.rides().insertAll(rideList)
        }

        data class SeedExp(val day: Int, val cat: String, val desc: String, val amount: Double, val liters: Double? = null, val price: Double? = null, val station: String = "")
        val schedule = listOf(
            SeedExp(1, "combustivel", "Posto Ipiranga Radial", 179.70, 30.0, 5.99, "Ipiranga Radial"),
            SeedExp(2, "alimentacao", "Almoço — restaurante por kg", 28.0),
            SeedExp(2, "combustivel", "Posto Shell Marginal", 236.25, 37.5, 6.30, "Shell Marginal"),
            SeedExp(3, "lavagem", "Lava-rápido Jardins", 30.0),
            SeedExp(6, "manutencao", "Troca de filtro de ar", 120.0),
            SeedExp(9, "alimentacao", "Lanche da tarde", 32.0),
            SeedExp(12, "combustivel", "Posto Ale Jardins", 209.10, 34.0, 6.15, "Ale Jardins"),
            SeedExp(15, "outros", "Estacionamento shopping", 45.0),
            SeedExp(18, "aluguel", "Aluguel do veículo (semana)", 450.0),
            SeedExp(21, "alimentacao", "Jantar pós-turno", 26.0),
            SeedExp(24, "combustivel", "Posto BR Vila Olímpia", 195.0, 30.0, 6.50, "BR Vila Olímpia")
        )
        for (offset in -1..0) {
            val month = today.withDayOfMonth(1).plusMonths(offset.toLong())
            for ((idx, s) in schedule.withIndex()) {
                if (s.day > month.lengthOfMonth()) continue
                if (offset == 0 && s.day > today.dayOfMonth) continue
                db.expenses().insert(
                    Expense(
                        gid = demoGid("exp-$offset-$idx"),
                        userId = userId, date = month.withDayOfMonth(s.day).toString(),
                        category = s.cat, description = s.desc, amount = s.amount,
                        liters = s.liters, pricePerLiter = s.price, station = s.station
                    )
                )
            }
        }

        db.maintenance().insertAll(
            listOf(
                Maintenance(gid = demoGid("maint-0"), vehicleId = vehicleId, title = "Troca de óleo e filtro", dueKm = odometer + 1200),
                Maintenance(gid = demoGid("maint-1"), vehicleId = vehicleId, title = "Revisão de freios", dueDate = today.plusDays(18).toString()),
                Maintenance(gid = demoGid("maint-2"), vehicleId = vehicleId, title = "Rodízio de pneus", dueKm = odometer + 3400),
                Maintenance(gid = demoGid("maint-3"), vehicleId = vehicleId, title = "Alinhamento e balanceamento", dueKm = odometer - 2000, done = true, cost = 140.0)
            )
        )
    }

    private suspend fun repairWipedGids(peerCursor: Long) {
        val wiped = db.shifts().allList().any { it.gid.isEmpty() } ||
            db.rides().allList().any { it.gid.isEmpty() } ||
            db.expenses().allList().any { it.gid.isEmpty() } ||
            db.maintenance().allList().any { it.gid.isEmpty() } ||
            db.vehicles().allList().any { it.gid.isEmpty() } ||
            db.users().allList().any { it.gid.isEmpty() }
        if (wiped) ensureGids(peerCursor)
    }

    private suspend fun ensureGids(peerCursor: Long = 0L) {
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

    companion object {
        const val DUP_WINDOW_MS = 600_000L
        const val SAME_SCREEN_WINDOW_MS = 180_000L
        const val DEMO_USER_GID = "00000000-0000-4000-8000-000000000001"
        const val DEMO_VEHICLE_GID = "00000000-0000-4000-8000-000000000002"
        fun demoGid(key: String): String = java.util.UUID.nameUUIDFromBytes("updriver-demo:$key".toByteArray()).toString()
    }

    suspend fun exportJson(context: Context, uri: Uri): Boolean = runCatching {
        val root = JSONObject()
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("users", JSONArray().apply { db.users().allList().forEach { put(userJson(it)) } })
        root.put("vehicles", JSONArray().apply { db.vehicles().allList().forEach { put(vehicleJson(it)) } })
        root.put("links", JSONArray().apply { db.vehicleDrivers().allList().forEach { put(linkJson(it)) } })
        root.put("shifts", JSONArray().apply { db.shifts().allList().forEach { put(shiftJson(it)) } })
        root.put("points", JSONArray().apply { db.points().allList().forEach { put(pointJson(it)) } })
        root.put("expenses", JSONArray().apply { db.expenses().allList().forEach { put(expenseJson(it)) } })
        root.put("rides", JSONArray().apply { db.rides().allList().forEach { put(rideJson(it)) } })
        root.put("maintenance", JSONArray().apply { db.maintenance().allList().forEach { put(maintenanceJson(it)) } })
        context.contentResolver.openOutputStream(uri)?.use { it.write(root.toString().toByteArray()) }
            ?: error("Não foi possível abrir o arquivo")
        true
    }.getOrElse { false }

    suspend fun importJson(context: Context, uri: Uri, prefs: Prefs): Boolean = runCatching {
        withContext(Dispatchers.IO) {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Não foi possível ler o arquivo")
            val root = JSONObject(text)
            val version = root.optInt("version", 0)
            require(version == 1 || version == 2) { "Arquivo de backup inválido" }
            db.clearAllTables()

            val userIdMap = HashMap<Long, Long>()
            val vehicleIdMap = HashMap<Long, Long>()
            val shiftIdMap = HashMap<Long, Long>()

            if (version == 2) {
                val usersArr = root.getJSONArray("users")
                for (i in 0 until usersArr.length()) {
                    val j = usersArr.getJSONObject(i)
                    val u = User(
                        name = j.getString("name"), email = j.getString("email"),
                        phone = j.optString("phone", ""), city = j.optString("city", ""),
                        passHash = j.getString("passHash"), salt = j.getString("salt"),
                        goalDaily = j.optDouble("goalDaily", 600.0),
                        daysOffPerWeek = j.optInt("daysOffPerWeek", 0),
                        createdAt = j.optLong("createdAt", System.currentTimeMillis())
                    )
                    userIdMap[j.getLong("id")] = db.users().insert(u)
                }
                val vehArr = root.getJSONArray("vehicles")
                for (i in 0 until vehArr.length()) {
                    val j = vehArr.getJSONObject(i)
                    val v = Vehicle(
                        model = j.getString("model"), year = j.getInt("year"), plate = j.getString("plate"),
                        fuelType = j.getString("fuelType"), consumoKmL = j.getDouble("consumoKmL"),
                        fuelPrice = j.getDouble("fuelPrice"), odometer = j.getDouble("odometer"),
                        ownerUserId = userIdMap[j.getLong("ownerUserId")] ?: 0,
                        insuranceMonthly = j.optDouble("insuranceMonthly", 0.0),
                        financingMonthly = j.optDouble("financingMonthly", 0.0),
                        docsYearly = j.optDouble("docsYearly", 0.0),
                        otherMonthly = j.optDouble("otherMonthly", 0.0)
                    )
                    vehicleIdMap[j.getLong("id")] = db.vehicles().insert(v)
                }
                val linksArr = root.getJSONArray("links")
                for (i in 0 until linksArr.length()) {
                    val j = linksArr.getJSONObject(i)
                    val vid = vehicleIdMap[j.getLong("vehicleId")] ?: continue
                    val uid = userIdMap[j.getLong("userId")] ?: continue
                    db.vehicleDrivers().insert(VehicleDriver(vehicleId = vid, userId = uid, costShare = j.optInt("costShare", 100)))
                }
            } else {
                val salt = Auth.newSalt()
                val uid = db.users().insert(
                    User(
                        name = "Conta importada", email = "importado@updriver.app",
                        passHash = deriveHash("demo123", salt), salt = salt
                    )
                )
                userIdMap[0] = uid
                val shiftsArr = root.getJSONArray("shifts")
                var maxOdo = 0.0
                for (i in 0 until shiftsArr.length()) {
                    val j = shiftsArr.getJSONObject(i)
                    if (!j.isNull("odoEnd")) maxOdo = maxOf(maxOdo, j.getDouble("odoEnd"))
                }
                val vid = db.vehicles().insert(Vehicle(model = "Veículo importado", odometer = maxOdo, ownerUserId = uid))
                vehicleIdMap[0] = vid
                db.vehicleDrivers().insert(VehicleDriver(vehicleId = vid, userId = uid))
            }

            val fallbackUser = userIdMap.values.firstOrNull() ?: 0
            val fallbackVehicle = vehicleIdMap.values.firstOrNull() ?: 0

            val shiftsArr = root.getJSONArray("shifts")
            for (i in 0 until shiftsArr.length()) {
                val j = shiftsArr.getJSONObject(i)
                val s = Shift(
                    userId = if (version == 2) userIdMap[j.optLong("userId", 0)] ?: fallbackUser else fallbackUser,
                    vehicleId = if (version == 2) vehicleIdMap[j.optLong("vehicleId", 0)] ?: fallbackVehicle else fallbackVehicle,
                    date = j.getString("date"),
                    startAt = j.getLong("startAt"),
                    endAt = if (j.isNull("endAt")) null else j.getLong("endAt"),
                    km = j.getDouble("km"), revenue = j.getDouble("revenue"),
                    fuelCost = j.getDouble("fuelCost"), otherCost = j.getDouble("otherCost"),
                    rides = j.getInt("rides"), onlineSec = j.getInt("onlineSec"),
                    tripSec = j.getInt("tripSec"), pausedSec = j.getInt("pausedSec"),
                    odoStart = if (j.isNull("odoStart")) null else j.getDouble("odoStart"),
                    odoEnd = if (j.isNull("odoEnd")) null else j.getDouble("odoEnd"),
                    gpsMode = j.optString("gpsMode", "gps"), note = j.optString("note", "")
                )
                shiftIdMap[j.getLong("id")] = db.shifts().insert(s)
            }
            val ptsArr = root.getJSONArray("points")
            val pts = ArrayList<RoutePoint>()
            for (i in 0 until ptsArr.length()) {
                val j = ptsArr.getJSONObject(i)
                val sid = shiftIdMap[j.getLong("shiftId")] ?: continue
                pts.add(RoutePoint(shiftId = sid, lat = j.getDouble("lat"), lng = j.getDouble("lng"), t = j.getLong("t")))
            }
            if (pts.isNotEmpty()) db.points().insertAll(pts)
            val expArr = root.getJSONArray("expenses")
            for (i in 0 until expArr.length()) {
                val j = expArr.getJSONObject(i)
                db.expenses().insert(
                    Expense(
                        userId = if (version == 2) userIdMap[j.optLong("userId", 0)] ?: fallbackUser else fallbackUser,
                        date = j.getString("date"), category = j.getString("category"),
                        description = j.getString("description"), amount = j.getDouble("amount"),
                        shiftId = if (j.isNull("shiftId")) null else shiftIdMap[j.getLong("shiftId")],
                        liters = if (j.isNull("liters")) null else j.optDouble("liters"),
                        pricePerLiter = if (j.isNull("pricePerLiter")) null else j.optDouble("pricePerLiter"),
                        station = j.optString("station", "")
                    )
                )
            }
            val ridesArr = root.getJSONArray("rides")
            val rideList = ArrayList<Ride>()
            for (i in 0 until ridesArr.length()) {
                val j = ridesArr.getJSONObject(i)
                val sid = shiftIdMap[j.getLong("shiftId")] ?: continue
                rideList.add(
                    Ride(
                        shiftId = sid, platform = j.getString("platform"), origin = j.getString("origin"),
                        destination = j.getString("destination"), value = j.getDouble("value"),
                        km = j.getDouble("km"), minutes = j.getInt("minutes"), at = j.getLong("at"),
                        status = j.optString("status", "concluida"),
                        boardedAt = if (j.isNull("boardedAt")) null else j.optLong("boardedAt"),
                        endedAt = if (j.isNull("endedAt")) null else j.optLong("endedAt")
                    )
                )
            }
            if (rideList.isNotEmpty()) db.rides().insertAll(rideList)
            val mArr = root.getJSONArray("maintenance")
            val mList = ArrayList<Maintenance>()
            for (i in 0 until mArr.length()) {
                val j = mArr.getJSONObject(i)
                mList.add(
                    Maintenance(
                        vehicleId = if (version == 2) vehicleIdMap[j.optLong("vehicleId", 0)] ?: fallbackVehicle else fallbackVehicle,
                        title = j.getString("title"),
                        dueKm = if (j.isNull("dueKm")) null else j.getDouble("dueKm"),
                        dueDate = if (j.isNull("dueDate")) null else j.getString("dueDate"),
                        done = j.optBoolean("done", false), cost = j.optDouble("cost", 0.0)
                    )
                )
            }
            if (mList.isNotEmpty()) db.maintenance().insertAll(mList)

            ensureGids()
            val firstUser = userIdMap.values.firstOrNull() ?: 0
            val firstVehicle = vehicleIdMap.values.firstOrNull() ?: 0
            prefs.update {
                it.copy(currentUserId = firstUser, currentVehicleId = firstVehicle, seeded = true)
            }
            true
        }
    }.getOrElse { false }
}
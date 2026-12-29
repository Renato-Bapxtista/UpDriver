package app.updriver.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

data class VehicleInfo(
    val model: String = "Honda Civic",
    val year: Int = 2020,
    val plate: String = "ABC-1234",
    val fuelType: String = "Gasolina",
    val consumoKmL: Double = 12.5,
    val fuelPrice: Double = 6.29,
    val odometer: Double = 58420.0
)

data class LegacyPrefs(
    val loggedIn: Boolean,
    val userName: String,
    val userEmail: String,
    val userCity: String,
    val userPhone: String,
    val goalDaily: Double,
    val vehicle: VehicleInfo
)

data class PrefsState(
    val currentUserId: Long = 0,
    val currentVehicleId: Long = 0,
    val themeDark: Boolean = true,
    val shiftFilter: String = "todos",
    val expMonthOffset: Int = 0,
    val expCategory: String = "todas",
    val notifications: Boolean = true,
    val seeded: Boolean = false,
    val marginPerKm: Double = 1.50,
    val marginPerHour: Double = 40.0,
    val marginGreatHour: Double = 50.0,
    val marginRelaxKm: Double = 1.40
)

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("updriver_prefs", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<PrefsState> = _state.asStateFlow()

    val legacy: LegacyPrefs? = parseLegacy()

    val deviceId: String = sp.getString("deviceId", null)
        ?: java.util.UUID.randomUUID().toString().also { sp.edit().putString("deviceId", it).apply() }

    val syncKey: String = run {
        val stored = sp.getString("syncKey", null)
        if (PairCode.isStrong(stored)) stored!!
        else {
            val fresh = PairCode.new()
            sp.edit().putString("syncKey", fresh).apply()
            if (stored != null) {
                // Instalações antigas ficam com códigos trocados: os pareamentos salvos não valem mais.
                sp.edit().remove("peerKeys").remove("peerCursors").putBoolean("syncKeyRotated", true).apply()
            }
            fresh
        }
    }

    var syncKeyRotated: Boolean
        get() = sp.getBoolean("syncKeyRotated", false)
        set(v) { sp.edit().putBoolean("syncKeyRotated", v).apply() }

    // Aceitar conexões é uma escolha persistida, mas o servidor só sobe com a tela de Sync aberta.
    var syncServerAllowed: Boolean
        get() = sp.getBoolean("syncServerAllowed", false)
        set(v) { sp.edit().putBoolean("syncServerAllowed", v).apply() }

    fun longMap(key: String): Map<String, Long> {
        val j = JSONObject(sp.getString(key, "{}") ?: "{}")
        return j.keys().asSequence().associateWith { j.getLong(it) }
    }

    fun putLongMap(key: String, map: Map<String, Long>) {
        val j = JSONObject()
        map.forEach { (k, v) -> j.put(k, v) }
        sp.edit().putString(key, j.toString()).apply()
    }

    fun stringMap(key: String): Map<String, String> {
        val j = JSONObject(sp.getString(key, "{}") ?: "{}")
        return j.keys().asSequence().associateWith { j.getString(it) }
    }

    fun putStringMap(key: String, map: Map<String, String>) {
        val j = JSONObject()
        map.forEach { (k, v) -> j.put(k, v) }
        sp.edit().putString(key, j.toString()).apply()
    }

    private fun parseLegacy(): LegacyPrefs? {
        val raw = sp.getString("state", null) ?: return null
        return try {
            val j = JSONObject(raw)
            if (!j.has("userName")) return null
            val v = j.optJSONObject("vehicle") ?: JSONObject()
            LegacyPrefs(
                loggedIn = j.optBoolean("loggedIn", false),
                userName = j.optString("userName", "Carlos Silva"),
                userEmail = j.optString("userEmail", "carlos.silva@email.com"),
                userCity = j.optString("userCity", "São Paulo, SP"),
                userPhone = j.optString("userPhone", "(11) 98765-4321"),
                goalDaily = j.optDouble("goalDaily", 600.0),
                vehicle = VehicleInfo(
                    model = v.optString("model", "Honda Civic"),
                    year = v.optInt("year", 2020),
                    plate = v.optString("plate", "ABC-1234"),
                    fuelType = v.optString("fuelType", "Gasolina"),
                    consumoKmL = v.optDouble("consumoKmL", 12.5),
                    fuelPrice = v.optDouble("fuelPrice", 6.29),
                    odometer = v.optDouble("odometer", 58420.0)
                )
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun load(): PrefsState {
        val raw = sp.getString("state", null) ?: return PrefsState()
        return try {
            val j = JSONObject(raw)
            PrefsState(
                currentUserId = j.optLong("currentUserId", 0),
                currentVehicleId = j.optLong("currentVehicleId", 0),
                themeDark = j.optBoolean("themeDark", true),
                shiftFilter = j.optString("shiftFilter", "todos"),
                expMonthOffset = j.optInt("expMonthOffset", 0),
                expCategory = j.optString("expCategory", "todas"),
                notifications = j.optBoolean("notifications", true),
                seeded = j.optBoolean("seeded", false),
                marginPerKm = j.optDouble("marginPerKm", 1.50),
                marginPerHour = j.optDouble("marginPerHour", 40.0),
                marginGreatHour = j.optDouble("marginGreatHour", 50.0),
                marginRelaxKm = j.optDouble("marginRelaxKm", 1.40)
            )
        } catch (_: Exception) {
            PrefsState()
        }
    }

    fun update(transform: (PrefsState) -> PrefsState) {
        val next = transform(_state.value)
        _state.value = next
        persist(next)
    }

    private fun persist(s: PrefsState) {
        val j = JSONObject()
            .put("currentUserId", s.currentUserId)
            .put("currentVehicleId", s.currentVehicleId)
            .put("themeDark", s.themeDark)
            .put("shiftFilter", s.shiftFilter)
            .put("expMonthOffset", s.expMonthOffset)
            .put("expCategory", s.expCategory)
            .put("notifications", s.notifications)
            .put("seeded", s.seeded)
            .put("marginPerKm", s.marginPerKm)
            .put("marginPerHour", s.marginPerHour)
            .put("marginGreatHour", s.marginGreatHour)
            .put("marginRelaxKm", s.marginRelaxKm)
        sp.edit().putString("state", j.toString()).apply()
    }
}
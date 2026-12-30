package app.updriver.core
import app.updriver.R
import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import app.updriver.data.PairCode
import app.updriver.data.Prefs
import app.updriver.data.Repo
import app.updriver.data.RoutePoint
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.cio.CIO as ServerCIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class Peer(val host: String, val port: Int, val name: String, val paired: Boolean) {
    val address: String get() = "$host:$port"
}

data class SyncResult(val applied: Int, val sent: Int, val error: String? = null)

interface SyncUi {
    val serverOn: StateFlow<Boolean>
    val peers: StateFlow<List<Peer>>
    val status: StateFlow<String>
    val pairingCode: String
    val accepting: Boolean
    val keyRotated: Boolean
    fun startServer()
    fun stopServer()
    fun setAccepting(on: Boolean)
    fun normalizeCode(raw: String): String?
    fun ackKeyRotation()
    fun startDiscovery()
    fun stopDiscovery()
    fun addManualPeer(host: String, port: Int, key: String, name: String)
    fun forgetPeer(addr: String)
}

class SyncManager(
    context: Context,
    private val repo: Repo,
    private val prefs: Prefs,
    private val scope: CoroutineScope
) : SyncUi {
    private val appContext = context.applicationContext
    private val nsd = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private var multicastLock: WifiManager.MulticastLock? = null
    private var server: io.ktor.server.engine.ApplicationEngine? = null
    private var serverWanted = false
    private var starting = false
    private var portBusyUntil = 0L
    private var retries = 0
    private val authLock = Any()

    // O bind da porta acontece num coroutine filho do engine CIO, não no nosso runCatching:
    // sem este handler um BindException derruba o processo inteiro.
    private val engineGuard = kotlinx.coroutines.CoroutineExceptionHandler { _, t ->
        server = null
        _serverOn.value = false
        portBusyUntil = System.currentTimeMillis() + 1200
        _status.value = appContext.getString(R.string.sync_status_port_busy, PORT, t.javaClass.simpleName)
        if (serverWanted && retries < 2) {
            retries++
            scope.launch { delay(900); if (serverWanted) startServer() }
        }
    }
    private val attempts = HashMap<String, MutableList<Long>>()
    private var registration: NsdManager.RegistrationListener? = null
    private var discovery: NsdManager.DiscoveryListener? = null

    private val _serverOn = MutableStateFlow(false)
    override val serverOn: StateFlow<Boolean> = _serverOn.asStateFlow()
    private val _peers = MutableStateFlow<List<Peer>>(emptyList())
    override val peers: StateFlow<List<Peer>> = _peers.asStateFlow()
    private val _status = MutableStateFlow("")
    override val status: StateFlow<String> = _status.asStateFlow()
    override val pairingCode: String get() = prefs.syncKey

    private val client = HttpClient(CIO) {
        install(HttpTimeout) {
            requestTimeoutMillis = 10_000
            connectTimeoutMillis = 4_000
        }
    }

    companion object {
        const val PORT = 8765
        const val PAGE = 1000
        const val SERVICE_TYPE = "_updriver._tcp."
        const val MAX_FAILS = 8
        const val BLOCK_MS = 15 * 60_000L
        val APPLY_ORDER = listOf("users", "vehicles", "vehicle_drivers", "shifts", "expenses", "maintenance", "rides", "points")
    }

    override val accepting: Boolean get() = prefs.syncServerAllowed
    override val keyRotated: Boolean get() = prefs.syncKeyRotated

    override fun ackKeyRotation() { prefs.syncKeyRotated = false }

    override fun normalizeCode(raw: String): String? = PairCode.normalize(raw)

    override fun setAccepting(on: Boolean) {
        prefs.syncServerAllowed = on
        if (on) startServer() else stopServer()
    }

    override fun startServer() {
        if (!prefs.syncServerAllowed) { _status.value = appContext.getString(R.string.sync_status_enable); return }
        serverWanted = true
        if (server != null || starting) return
        starting = true
        scope.launch {
            // Reabrir a tela logo depois de sair dela pega o socket do stop anterior ainda em uso.
            val hold = portBusyUntil - System.currentTimeMillis()
            if (hold > 0) delay(hold)
            runCatching {
                val s = embeddedServer(ServerCIO, port = PORT, host = "0.0.0.0", parentCoroutineContext = engineGuard) {
                    routing {
                        // /hello existia aberto e devolvia deviceId + modelo a qualquer dispositivo da rede;
                        // nenhum fluxo do app chama esse endpoint, então ele foi removido.
                        get("/changes") {
                            if (!guard(call)) return@get
                            try {
                                val from = call.request.queryParameters["device"] ?: ""
                                val requested = call.request.queryParameters["since"]?.toLongOrNull() ?: 0L
                                // Primeira página do sync: reenvia o que o peer pode ter rejeitado antes.
                                if (requested <= (prefs.longMap("syncCursors")[from] ?: 0L)) repo.journal.baselineJournal(requested)
                                val maxId = repo.sync.maxJournalId()
                                val since = minOf(requested, maxId)
                                val (pageMax, changes) = repo.sync.changesPage(since, false, PAGE)
                                val body = JSONObject()
                                    .put("maxId", maxId)
                                    .put("pageMax", pageMax)
                                    .put("sinceYou", prefs.longMap("syncCursors")[from] ?: 0L)
                                    .put("changes", JSONArray(changes))
                                call.respondText(body.toString(), ContentType.Application.Json)
                            } catch (e: Exception) {
                                call.respondText(
                                    JSONObject().put("error", e.message ?: e.javaClass.simpleName).toString(),
                                    ContentType.Application.Json, HttpStatusCode.InternalServerError
                                )
                            }
                        }
                        post("/push") {
                            if (!guard(call)) return@post
                            try {
                                val j = JSONObject(call.receiveText())
                                val from = j.getString("device")
                                val changes = j.getJSONArray("changes")
                                var applied = 0
                                for (table in APPLY_ORDER) {
                                    for (i in 0 until changes.length()) {
                                        val c = changes.getJSONObject(i)
                                        if (c.getString("table") == table && repo.sync.applyRemoteChange(c)) applied++
                                    }
                                }
                                val cursors = prefs.longMap("syncCursors").toMutableMap()
                                cursors[from] = j.getLong("maxId")
                                prefs.putLongMap("syncCursors", cursors)
                                call.respondText(
                                    JSONObject().put("applied", applied).put("maxId", repo.sync.maxJournalId()).toString(),
                                    ContentType.Application.Json
                                )
                            } catch (e: Exception) {
                                call.respondText(
                                    JSONObject().put("error", e.message ?: e.javaClass.simpleName).toString(),
                                    ContentType.Application.Json, HttpStatusCode.InternalServerError
                                )
                            }
                        }
                        get("/route") {
                            if (!guard(call)) return@get
                            try {
                                val gid = call.request.queryParameters["shiftGid"] ?: ""
                                call.respondText(
                                    JSONObject().put("points", repo.shifts.routeJson(gid)).toString(),
                                    ContentType.Application.Json
                                )
                            } catch (e: Exception) {
                                call.respondText(
                                    JSONObject().put("error", e.message ?: e.javaClass.simpleName).toString(),
                                    ContentType.Application.Json, HttpStatusCode.InternalServerError
                                )
                            }
                        }
                        post("/route") {
                            if (!guard(call)) return@post
                            try {
                                val j = JSONObject(call.receiveText())
                                val ok = repo.shifts.replaceRoute(j.getString("shiftGid"), pointsFrom(j.getJSONArray("points")))
                                call.respondText(JSONObject().put("replaced", ok).toString(), ContentType.Application.Json)
                            } catch (e: Exception) {
                                call.respondText(
                                    JSONObject().put("error", e.message ?: e.javaClass.simpleName).toString(),
                                    ContentType.Application.Json, HttpStatusCode.InternalServerError
                                )
                            }
                        }
                    }
                }
                s.start(wait = false)
                // O engine só faz o bind alguns milissegundos depois: sem esperar, não dá para saber
                // se a tela já foi fechada nesse intervalo e a porta ficaria aberta à toa.
                delay(350)
                if (!serverWanted) { runCatching { s.stop(0, 0) }; return@runCatching }
                server = s
                retries = 0
                _serverOn.value = true
                advertise()
                _status.value = appContext.getString(R.string.sync_status_server_on, PORT)
            }.onFailure { _status.value = appContext.getString(R.string.sync_status_server_start_fail, it.message) }
            starting = false
        }
    }

    override fun stopServer() {
        serverWanted = false
        scope.launch {
            runCatching { registration?.let { nsd.unregisterService(it) } }
            registration = null
            val s = server
            server = null
            runCatching { s?.stop(500, 1000) }
            portBusyUntil = System.currentTimeMillis() + 700
            synchronized(authLock) { attempts.clear() }
            _serverOn.value = false
            _status.value = appContext.getString(R.string.sync_status_server_off)
        }
    }

    private fun authorized(key: String?): Boolean =
        key != null && java.security.MessageDigest.isEqual(
            key.toByteArray(Charsets.UTF_8), prefs.syncKey.toByteArray(Charsets.UTF_8)
        )

    // Porta aberta em 0.0.0.0 sem TLS: um código errado não pode ser tentado à vontade.
    // Oito erros por endereço em 15 min fecham o servidor para aquele IP, e cada erro custa 300 ms.
    private enum class Verdict { OK, BAD, BLOCKED }

    private suspend fun guard(call: ApplicationCall): Boolean {
        val host = runCatching { call.request.local.remoteHost }.getOrDefault("unknown")
        val now = System.currentTimeMillis()
        val verdict = synchronized(authLock) {
            val hits = (attempts[host] ?: emptyList()).filter { now - it < BLOCK_MS }
            when {
                hits.size >= MAX_FAILS -> Verdict.BLOCKED
                authorized(call.request.headers["X-Up-Key"]) -> { attempts.remove(host); Verdict.OK }
                else -> {
                    val list = hits.toMutableList(); list.add(now)
                    attempts[host] = list
                    if (attempts.size > 64) attempts.keys.toList().forEach { k ->
                        if ((attempts[k] ?: emptyList()).any { now - it < BLOCK_MS }) return@forEach
                        attempts.remove(k)
                    }
                    Verdict.BAD
                }
            }
        }
        when (verdict) {
            Verdict.OK -> return true
            Verdict.BAD -> {
                delay(300)
                call.respondText("{}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
            }
            Verdict.BLOCKED -> call.respondText(
                JSONObject().put("error", appContext.getString(R.string.sync_status_blocked)).toString(),
                ContentType.Application.Json, HttpStatusCode.TooManyRequests
            )
        }
        return false
    }

    private fun serverError(body: String, code: Int): String =
        runCatching { JSONObject(body).getString("error") }.getOrNull() ?: appContext.getString(R.string.sync_status_http, code)

    private fun pointsFrom(arr: JSONArray): List<RoutePoint> {
        val pts = ArrayList<RoutePoint>(arr.length())
        for (i in 0 until arr.length()) {
            val p = arr.getJSONObject(i)
            pts.add(RoutePoint(gid = p.optString("gid"), shiftId = 0, lat = p.getDouble("lat"), lng = p.getDouble("lng"), t = p.getLong("t")))
        }
        return pts
    }

    private fun advertise() {
        val info = NsdServiceInfo().apply {
            serviceName = "UpDriver-${prefs.deviceId.take(4)}"
            serviceType = SERVICE_TYPE
            port = PORT
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(info: NsdServiceInfo, code: Int) { _status.value = appContext.getString(R.string.sync_status_nsd_fail, code) }
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, code: Int) {}
        }
        runCatching { nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
        registration = listener
    }

    override fun startDiscovery() {
        if (discovery != null) { refreshPeers(); return }
        multicastLock = wifi.createMulticastLock("updriver-sync").apply { setReferenceCounted(false); acquire() }
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) { _status.value = appContext.getString(R.string.sync_status_discovering) }
            override fun onServiceFound(info: NsdServiceInfo) {
                if (info.serviceName.startsWith("UpDriver-") && !info.serviceName.endsWith(prefs.deviceId.take(4))) {
                    runCatching {
                        nsd.resolveService(info, object : NsdManager.ResolveListener {
                            override fun onServiceResolved(resolved: NsdServiceInfo) {
                                val host = resolved.host?.hostAddress ?: return
                                val addr = "$host:${resolved.port}"
                                val paired = prefs.stringMap("peerKeys").containsKey(addr)
                                val peer = Peer(host, resolved.port, resolved.serviceName, paired)
                                _peers.value = (_peers.value.filter { it.address != addr } + peer)
                            }
                            override fun onResolveFailed(info: NsdServiceInfo, code: Int) {}
                        })
                    }
                }
            }
            override fun onServiceLost(info: NsdServiceInfo) {
                _peers.value = _peers.value.filter { it.name != info.serviceName || it.paired }
            }
            override fun onDiscoveryStopped(type: String) {}
            override fun onStartDiscoveryFailed(type: String, code: Int) { _status.value = appContext.getString(R.string.sync_status_discovery_fail, code) }
            override fun onStopDiscoveryFailed(type: String, code: Int) {}
        }
        runCatching { nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener) }
        discovery = listener
        refreshPeers()
    }

    override fun stopDiscovery() {
        runCatching { discovery?.let { nsd.stopServiceDiscovery(it) } }
        discovery = null
        runCatching { multicastLock?.release() }
        multicastLock = null
    }

    fun refreshPeers() {
        val keys = prefs.stringMap("peerKeys")
        val manual = prefs.stringMap("manualPeers").map { (addr, name) ->
            val (h, p) = addr.split(":")
            Peer(h, p.toIntOrNull() ?: PORT, name, keys.containsKey(addr))
        }
        val discovered = _peers.value.filter { d -> manual.none { it.address == d.address } }
        _peers.value = manual + discovered.map { it.copy(paired = keys.containsKey(it.address)) }
    }

    override fun addManualPeer(host: String, port: Int, key: String, name: String) {
        val addr = "$host:$port"
        prefs.putStringMap("manualPeers", prefs.stringMap("manualPeers") + (addr to name))
        prefs.putStringMap("peerKeys", prefs.stringMap("peerKeys") + (addr to key))
        refreshPeers()
    }

    override fun forgetPeer(addr: String) {
        prefs.putStringMap("manualPeers", prefs.stringMap("manualPeers") - addr)
        prefs.putStringMap("peerKeys", prefs.stringMap("peerKeys") - addr)
        prefs.putLongMap("peerCursors", prefs.longMap("peerCursors") - addr)
        _peers.value = _peers.value.filter { it.address != addr }
    }

    fun syncWith(peer: Peer, onDone: (SyncResult) -> Unit) {
        scope.launch {
            val key = prefs.stringMap("peerKeys")[peer.address]
            if (key == null) { onDone(SyncResult(0, 0, appContext.getString(R.string.sync_status_need_code))); return@launch }
            val base = "http://${peer.host}:${peer.port}"
            val cursor = prefs.longMap("peerCursors")[peer.address] ?: 0L
            runCatching {
                // Páginas de PAGE mudanças: o histórico completo de pontos GPS não cabe na heap de uma vez.
                var since = cursor
                var first: JSONObject? = null
                var applied = 0
                val routeShifts = mutableSetOf<String>()
                while (true) {
                    val getResp = client.get("$base/changes?since=$since&device=${prefs.deviceId}") {
                        header("X-Up-Key", key)
                    }
                    if (getResp.status == HttpStatusCode.Unauthorized) error(appContext.getString(R.string.sync_status_bad_code))
                    if (getResp.status != HttpStatusCode.OK) error(serverError(getResp.bodyAsText(), getResp.status.value))
                    val j = JSONObject(getResp.bodyAsText())
                    if (first == null) first = j
                    val changes = j.getJSONArray("changes")
                    for (table in APPLY_ORDER) {
                        for (i in 0 until changes.length()) {
                            val c = changes.getJSONObject(i)
                            if (c.getString("table") != table) continue
                            if (table == "shifts" && c.getString("op") != "delete" && c.getString("device") != prefs.deviceId) {
                                routeShifts.add(c.getString("gid"))
                            }
                            if (repo.sync.applyRemoteChange(c)) applied++
                        }
                    }
                    val pageMax = j.getLong("pageMax")
                    _status.value = appContext.getString(R.string.sync_status_receiving, peer.name, applied)
                    if (pageMax <= since) break
                    since = pageMax
                }
                val j = first!!
                for (gid in routeShifts) {
                    val r = client.get("$base/route?shiftGid=$gid") { header("X-Up-Key", key) }
                    if (r.status == HttpStatusCode.Unauthorized) error(appContext.getString(R.string.sync_status_bad_code))
                    if (r.status != HttpStatusCode.OK) error(serverError(r.bodyAsText(), r.status.value))
                    repo.shifts.replaceRoute(gid, pointsFrom(JSONObject(r.bodyAsText()).getJSONArray("points")))
                    _status.value = appContext.getString(R.string.sync_status_receiving_routes, peer.name)
                }
                var pushSince = j.getLong("sinceYou")
                var sent = 0
                var after = j.getLong("maxId")
                val pushedShifts = prefs.stringMap("pendingRoutes").keys.toMutableSet()
                while (true) {
                    val (pageMax, list) = repo.sync.changesPage(pushSince, true, PAGE)
                    for (c in list) {
                        if (c.getString("table") == "shifts" && c.getString("op") != "delete") pushedShifts.add(c.getString("gid"))
                    }
                    val pushBody = JSONObject()
                        .put("device", prefs.deviceId)
                        .put("name", android.os.Build.MODEL)
                        .put("maxId", pageMax)
                        .put("changes", JSONArray(list))
                    val pushResp = client.post("$base/push") {
                        header("X-Up-Key", key)
                        contentType(ContentType.Application.Json)
                        setBody(pushBody.toString())
                    }
                    if (pushResp.status == HttpStatusCode.Unauthorized) error(appContext.getString(R.string.sync_status_bad_code))
                    if (pushResp.status != HttpStatusCode.OK) error(serverError(pushResp.bodyAsText(), pushResp.status.value))
                    sent += list.size
                    after = JSONObject(pushResp.bodyAsText()).getLong("maxId")
                    _status.value = appContext.getString(R.string.sync_status_sending, peer.name, sent)
                    if (pageMax <= pushSince) break
                    pushSince = pageMax
                }
                prefs.putStringMap("pendingRoutes", pushedShifts.associateWith { "1" })
                for (gid in pushedShifts) {
                    val body = JSONObject().put("shiftGid", gid).put("points", repo.shifts.routeJson(gid))
                    val r = client.post("$base/route") {
                        header("X-Up-Key", key)
                        contentType(ContentType.Application.Json)
                        setBody(body.toString())
                    }
                    if (r.status == HttpStatusCode.Unauthorized) error(appContext.getString(R.string.sync_status_bad_code))
                    if (r.status != HttpStatusCode.OK) error(serverError(r.bodyAsText(), r.status.value))
                    prefs.putStringMap("pendingRoutes", prefs.stringMap("pendingRoutes") - gid)
                    _status.value = appContext.getString(R.string.sync_status_sending_routes, peer.name)
                }
                val cursors = prefs.longMap("peerCursors").toMutableMap()
                cursors[peer.address] = maxOf(j.getLong("maxId"), after)
                prefs.putLongMap("peerCursors", cursors)
                _status.value = appContext.getString(R.string.sync_status_result, peer.name, applied, sent)
                onDone(SyncResult(applied, sent))
            }.onFailure {
                _status.value = appContext.getString(R.string.sync_status_failed, it.message)
                onDone(SyncResult(0, 0, it.message))
            }
        }
    }

    fun shutdown() {
        stopDiscovery()
        stopServer()
        client.close()
    }
}
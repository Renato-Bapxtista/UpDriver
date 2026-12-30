package app.updriver.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import app.updriver.UpDriverApp
import app.updriver.core.GainMargin
import app.updriver.core.GainRules
import app.updriver.core.OfferDraft
import app.updriver.core.OfferRules
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

class OfferCaptureService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lastParse = HashMap<String, Long>()
    private val lastShot = HashMap<String, Long>()
    private val handler = Handler(Looper.getMainLooper())
    private val pending = HashMap<String, List<Runnable>>()
    private val lastOcr = HashMap<String, Pair<Long, List<OfferRules.OcrLine>>>()
    private val lastTexts = HashMap<String, Pair<Int, Long>>()
    private val missUntil = HashMap<String, Long>()
    private val shotForOffer = HashSet<Long>()
    private var shotStartedAt = 0L
    private var lastAttemptAt = 0L
    private var lastNoPlatLog = 0L

    @Volatile
    private var shotInFlight = false
    private var recognizer: TextRecognizer? = null
    private var lastOverlayId = 0L
    private var overlayPlat: String? = null
    private var overlayMisses = 0
    private var overlayUntil = 0L

    // Enquanto a oferta estiver na tela, relê de tempos em tempos: mantém o semáforo vivo
    // e o esconde quando a tela deixa de ser uma oferta (aceite, recusa, volta pro mapa).
    private val overlayRefresh = object : Runnable {
        override fun run() {
            val p = overlayPlat ?: return
            if (System.currentTimeMillis() > overlayUntil) {
                stopOverlay()
                return
            }
            attempt()
            handler.postDelayed(this, 3500)
        }
    }

    private fun startOverlayLoop(plat: String) {
        overlayPlat = plat
        overlayUntil = System.currentTimeMillis() + 90_000
        handler.removeCallbacks(overlayRefresh)
        handler.postDelayed(overlayRefresh, 3500)
    }

    private fun stopOverlay() {
        handler.removeCallbacks(overlayRefresh)
        overlayPlat = null
        overlayMisses = 0
        OfferOverlay.dismiss()
    }

    private fun noteMiss() {
        if (overlayPlat == null) return
        overlayMisses++
        if (overlayMisses >= 2) stopOverlay()
    }

    // O print é do display inteiro: o único quadro que nunca pode virar oferta é o da nossa própria
    // interface, que também tem R$/km/min. A oferta em si chega como popup sobre o app que o
    // motorista usa para navegar (Waze), então a janela ativa não é da plataforma — quem decide é a
    // varredura das janelas visíveis, não o foco.
    private fun updriverActive(): Boolean {
        val root = rootInActiveWindow ?: return false
        return try { root.packageName?.toString() == packageName } finally { root.recycle() }
    }

    private data class WindowText(val pkg: String, val layer: Int, val texts: List<String>)

    // A janela não diz se está visível em Android antigo: quem garante é o nó raiz da própria janela.
    private fun visibleWindows(): List<WindowText> {
        val out = ArrayList<WindowText>()
        for (w in runCatching { windows }.getOrNull() ?: return out) {
            val root = w.root ?: continue
            val p = root.packageName?.toString()
            val visible = root.isVisibleToUser
            val layer = runCatching { w.layer }.getOrDefault(0)
            val texts = ArrayList<String>()
            if (visible && p != null && p != packageName) collect(root, texts)
            root.recycle()
            if (visible && p != null && p != packageName) out.add(WindowText(p, layer, texts))
        }
        return out
    }

    // O popup da oferta é uma janela da própria plataforma desenhada por cima do app de navegação:
    // vale qualquer camada, não só a janela ativa. A interface do UpDriver nunca entra na varredura.
    private fun platformWindow(ws: List<WindowText>): WindowText? =
        ws.filter { it.pkg in PACKAGES }.maxByOrNull { it.layer }

    private fun platformOnScreen(): Boolean {
        if (updriverActive()) return false
        return platformWindow(visibleWindows()) != null
    }

    // Versão barata para o callback do print, que roda na main thread: só pacote e visibilidade,
    // sem percorrer os nós (a exigência de texto já foi feita quando o print foi pedido).
    private fun platformFramePresent(): Boolean {
        if (updriverActive()) return false
        for (w in runCatching { windows }.getOrNull() ?: return false) {
            val root = w.root ?: continue
            val p = root.packageName?.toString()
            val visible = root.isVisibleToUser
            root.recycle()
            if (visible && p in PACKAGES) return true
        }
        return false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        val pkg = e.packageName?.toString() ?: return
        // O serviço só é entregue às plataformas (packageNames no xml): app estranho não chega aqui,
        // e a nossa própria interface nunca é fonte de oferta.
        if (pkg !in PACKAGES) return
        if (e.eventType !in WINDOW_EVENTS) return
        val now = System.currentTimeMillis()
        if (now - (lastParse[pkg] ?: 0L) < 1000L) return
        lastParse[pkg] = now
        // A plataforma trocou de janela (aceite, recusa, voltou pro mapa): a oferta acabou.
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && !platformOnScreen()) {
            missUntil.remove(pkg)
            lastTexts.remove(pkg)
            stopOverlay()
            return
        }
        attempt()
        // A tela de oferta renderiza de forma assíncrona e depois fica estática esperando
        // aceite: sem releituras agendadas, a primeira leitura parcial seria a única.
        pending.remove(pkg)?.forEach { handler.removeCallbacks(it) }
        pending[pkg] = longArrayOf(700L, 1600L, 3200L).map { d ->
            Runnable { attempt() }.also { handler.postDelayed(it, d) }
        }
    }

    private fun attempt() {
        val now = System.currentTimeMillis()
        // Varredura de janelas caminha na árvore de nós inteira na main thread. Evento, retries,
        // miss-retry e loop do semáforo somam leituras demais numa tela animada: teto global.
        if (now - lastAttemptAt < 450L) return
        lastAttemptAt = now
        if (updriverActive()) return
        val ws = visibleWindows()
        if (ws.isEmpty()) return
        val platWindow = platformWindow(ws)
        if (platWindow == null) {
            // Sem plataforma em nenhuma camada: ou o motorista saiu da oferta, ou o popup foi desenhado
            // por outra janela que não reconhecemos. Registrar o inventário prova qual dos dois aconteceu.
            val at0 = System.currentTimeMillis()
            if (at0 - lastNoPlatLog > 10_000L) {
                lastNoPlatLog = at0
                val inv = ws.joinToString(" ") { "${it.pkg}:${it.layer}:${it.texts.size}" }
                Log.w(TAG, "no platform window: $inv")
                File(filesDir, "offer_reads.log").appendText("$at0|NOPLAT|0|$inv\n")
            }
            stopOverlay()
            return
        }
        val plat = platformOf(platWindow.pkg)
        val all = ArrayList<String>()
        val inventory = StringBuilder()
        var draft: OfferDraft? = null
        for (w in ws) {
            inventory.append(w.pkg).append(':').append(w.layer).append(':').append(w.texts.size).append(' ')
            // Junta o texto das janelas da mesma plataforma: o popup e a tela de fundo podem ser dela.
            if (w.pkg == platWindow.pkg) {
                all.addAll(w.texts)
                if (draft == null) draft = OfferRules.parse(w.texts, plat)
            }
        }
        val at = System.currentTimeMillis()
        val d = draft
        lastRead = ReadInfo(at, plat, all.size, d != null)
        Log.i(TAG, "read plat=$plat windows=${ws.size} texts=${all.size} recognized=${d != null}")
        scope.launch {
            if (all.isEmpty()) {
                Log.w(TAG, "empty windows: $inventory")
                File(filesDir, "offer_reads.log").appendText("$at|WINDOWS|0|$inventory\n")
            }
            // Nós sem texto ou texto que não forma oferta: cai para imagem + OCR local.
            if (d == null && mayShoot(plat, all) && requestShot(plat)) return@launch
            // Leituras falhas de outras telas (histórico, home) são ruído: só registra oferta e janelas vazias.
            if (d != null || all.isEmpty()) dump(at, plat, all, d != null)
            if (d == null) {
                noteMiss()
                if (offerLike(all)) scheduleMissRetry(plat)
            }
            if (d != null) {
                val id = (application as UpDriverApp).repo.offers.captureOffer(d, at)
                if (id != null) {
                    // Toda oferta lida por nós também merece print: o frame alimenta o OCR mas
                    // anexa na linha já criada, sem arriscar duplicata.
                    val needsShot = app.updriver.core.OfferShots.offerFile(id) == null && shotForOffer.add(id)
                    onCaptured(d, id, plat)
                    if (needsShot) handler.post { requestShot(plat, id) }
                }
            }
        }
    }

    private fun requestShot(plat: String, offerId: Long? = null): Boolean {
        if (Build.VERSION.SDK_INT < 30) return false
        if (!platformOnScreen()) return false
        val now = System.currentTimeMillis()
        // Callback perdido (tela bloqueada no meio do shot) travaria o OCR para sempre.
        if (shotInFlight && now - shotStartedAt > 5000L) shotInFlight = false
        if (shotInFlight || now - (lastShot[plat] ?: 0L) < 1500L) return false
        lastShot[plat] = now
        shotStartedAt = now
        shotInFlight = true
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(result: ScreenshotResult) {
                // Entre o pedido e o callback o motorista pode ter saído da oferta: o frame seria a
                // tela de navegação ou a nossa própria, e nenhuma das duas é print de oferta.
                val frameValid = platformFramePresent()
                val buffer = result.hardwareBuffer
                if (!frameValid) {
                    shotInFlight = false
                    buffer.close()
                    return
                }
                val shot = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                val bmp = shot?.copy(Bitmap.Config.ARGB_8888, false)
                shot?.recycle()
                buffer.close()
                if (bmp == null) {
                    shotInFlight = false
                    return
                }
                val rec = recognizer ?: TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).also { recognizer = it }
                rec.process(InputImage.fromBitmap(bmp, 0)).addOnCompleteListener { task ->
                    shotInFlight = false
                    val text = task.result
                    if (text == null) {
                        bmp.recycle()
                        Log.w(TAG, "ocr failed: ${task.exception}")
                        return@addOnCompleteListener
                    }
                    val lines = text.textBlocks.flatMap { b -> b.lines }.map { l ->
                        val r = l.boundingBox
                        OfferRules.OcrLine(l.text, r?.left ?: 0, r?.top ?: 0, r?.right ?: 0, r?.bottom ?: 0)
                    }
                    // O print da oferta é o próprio frame do OCR: comprime fora da main thread.
                    scope.launch {
                        val png = java.io.ByteArrayOutputStream().use { out ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                            out.toByteArray()
                        }
                        bmp.recycle()
                        ocrRead(plat, lines, png, offerId)
                    }
                }
            }

            override fun onFailure(errorCode: Int) {
                shotInFlight = false
                Log.w(TAG, "screenshot failed: $errorCode")
            }
        })
        return true
    }

    private fun ocrRead(plat: String, lines: List<OfferRules.OcrLine>, png: ByteArray? = null, forOfferId: Long? = null) {
        val at = System.currentTimeMillis()
        val texts = lines.map { it.text }
        // Render assíncrono: um frame perde a tarifa, outro perde a etapa. A união dos frames
        // recentes recupera a oferta sem depender de um frame perfeito.
        val merged = mergedLines(plat, at, lines)
        val cands = ArrayList<OfferDraft>()
        readDraft(lines, plat)?.let { cands.add(it) }
        if (merged.size != lines.size) readDraft(merged, plat)?.let { cands.add(it) }
        val draft = OfferRules.bestOf(cands)
        lastRead = ReadInfo(at, plat, lines.size, draft != null)
        Log.i(TAG, "ocr plat=$plat texts=${lines.size} recognized=${draft != null}")
        scope.launch {
            // Falha em tela que parece oferta: guarda as caixas do OCR para diagnosticar a geometria.
            if (draft == null && offerLike(texts)) {
                File(filesDir, "offer_reads.log").appendText(
                    "$at|$plat:OCRMISS|0|" + lines.joinToString(" | ") {
                        "${it.text}{${it.left},${it.top},${it.right},${it.bottom}}"
                    } + "\n"
                )
            }
            dump(at, "$plat:OCR", texts, draft != null)
            if (draft == null) {
                noteMiss()
                if (offerLike(texts)) scheduleMissRetry(plat)
            }
            val repo = (application as UpDriverApp).repo
            val target = forOfferId
            // Print é print DA OFERTA: quadro que não mostra a tarifa registrada na linha não é
            // guardado no aparelho — tela de início e promo também têm "R$", "km" e "min".
            val shot = if (draft != null || (offerLike(texts) && (target == null || showsFare(repo, target, texts)))) png else null
            if (target != null) {
                // Frame pedido para uma oferta já listada: anexa o print e só o que o OCR viu a mais.
                repo.offers.attachOfferShot(target, shot, draft)
                if (draft != null) onCaptured(draft, target, plat)
            } else if (draft != null) {
                val id = repo.offers.captureOffer(draft, at, shot)
                if (id != null) onCaptured(draft, id, plat)
            }
            Log.i(TAG, "shot offer=${target ?: 0} saved=${shot != null}")
        }
    }

    private suspend fun showsFare(repo: app.updriver.data.Repo, offerId: Long, texts: List<String>): Boolean {
        val value = repo.offers.offerById(offerId)?.value ?: return false
        if (value <= 0.0) return false
        val money = Regex("""R\$\s*(\d[\d.,]*)""")
        return texts.any { t ->
            money.findAll(t).any { m ->
                val raw = m.groupValues[1].trimEnd('.', ',')
                val br = raw.replace(".", "").replace(',', '.').toDoubleOrNull()
                val plain = raw.replace(',', '.').toDoubleOrNull()
                (br != null && kotlin.math.abs(br - value) < 0.005) ||
                    (plain != null && kotlin.math.abs(plain - value) < 0.005)
            }
        }
    }

    private suspend fun onCaptured(d: OfferDraft, id: Long, plat: String) {
        missUntil.remove(plat)
        overlayMisses = 0
        if (id != lastOverlayId) {
            lastOverlayId = id
            val app = application as UpDriverApp
            val userId = app.prefs.state.value.currentUserId
            val vehicle = app.repo.vehicles.vehicleById(app.prefs.state.value.currentVehicleId)
            val shifts = app.repo.shifts.shiftsFor(userId).first()
            val daysOff = app.repo.users.userById(userId)?.daysOffPerWeek ?: 0
            val basis = GainRules.basis(vehicle, shifts, daysOffPerWeek = daysOff, costShare = app.repo.vehicles.costShareOf(vehicle?.id ?: 0L, userId))
            val gain = GainRules.gain(d.value, d.kmPickup, d.kmTrip, d.minPickup, d.minTrip, basis)
            val p = app.prefs.state.value
            val margin = GainMargin(p.marginPerKm, p.marginPerHour, p.marginGreatHour, p.marginRelaxKm)
            OfferOverlay.show(this, d.value, gain.perKm, gain.perHour, gain.profit, GainRules.accept(gain, margin), app.repo.shifts.openShift() == null)
        } else {
            OfferOverlay.refresh()
        }
        startOverlayLoop(plat)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        stopOverlay()
        recognizer?.close()
        scope.cancel()
        super.onDestroy()
    }

    private fun readDraft(lines: List<OfferRules.OcrLine>, plat: String): OfferDraft? =
        if (lines.all { it.right > it.left && it.bottom > it.top }) OfferRules.parseOcr(lines, plat)
        else OfferRules.parse(lines.map { it.text }, plat)

    // A plataforma reemite eventos o tempo todo com a mesma tela na frente (mapa, animações), e cada
    // evento dispararia um print e um OCR da mesma imagem. Tela que ainda pode ser oferta continua
    // sendo reimpressa: um frame perde a tarifa, o outro perde a etapa, e é a união dos frames que
    // recupera a leitura. A marca guardada é do último print autorizado — atualizar a cada tentativa
    // faria a janela nunca expirar numa tela com eventos contínuos, e a oferta se perderia.
    private fun mayShoot(plat: String, texts: List<String>): Boolean {
        val now = System.currentTimeMillis()
        val sig = texts.hashCode()
        val prev = lastTexts[plat]
        if (prev != null && prev.first == sig) {
            val again = if (texts.isEmpty() || offerLike(texts)) 4_000L else 15_000L
            if (now - prev.second <= again) return false
        }
        lastTexts[plat] = sig to now
        return true
    }

    private fun mergedLines(plat: String, at: Long, lines: List<OfferRules.OcrLine>): List<OfferRules.OcrLine> {
        val prev = lastOcr[plat]
        lastOcr[plat] = at to lines
        if (prev == null || at - prev.first > 6000L) return lines
        val seen = HashSet<String>()
        val out = ArrayList<OfferRules.OcrLine>()
        for (l in prev.second + lines) {
            val key = "${l.text}|${l.left / 12}|${l.top / 12}|${l.right / 12}|${l.bottom / 12}"
            if (seen.add(key)) out.add(l)
        }
        return out
    }

    private fun offerLike(texts: List<String>): Boolean {
        val j = texts.joinToString("\n")
        return j.contains("R$") && j.contains("km") && j.contains("min")
    }

    // Tela estática não emite evento: sem releitura própria, oferta falha na primeira leitura
    // nunca mais seria tentada enquanto o motorista decide.
    private fun scheduleMissRetry(plat: String) {
        val now = System.currentTimeMillis()
        if (now > (missUntil[plat] ?: 0L)) missUntil[plat] = now + 12_000L
        handler.postDelayed({
            if (System.currentTimeMillis() < (missUntil[plat] ?: 0L)) attempt()
        }, 1600L)
    }

    private fun collect(node: AccessibilityNodeInfo, out: MutableList<String>) {
        val t = node.text?.toString() ?: node.contentDescription?.toString()
        t?.let { out.add(it) }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collect(child, out)
            child.recycle()
        }
    }

    private fun dump(at: Long, pkg: String, texts: List<String>, ok: Boolean) {
        val f = File(filesDir, "offer_reads.log")
        f.appendText("$at|$pkg|${if (ok) 1 else 0}|${texts.joinToString(" | ")}\n")
        if (f.length() > 1_500_000) {
            f.writeText(f.readLines().takeLast(400).joinToString("\n") + "\n")
        }
    }

    data class ReadInfo(val at: Long, val platform: String, val textCount: Int, val recognized: Boolean)

    companion object {
        private const val TAG = "UpDriverOffer"
        val PACKAGES = setOf("com.ubercab.driver", "com.taxis99.driver", "com.taxis99", "sinet.startup.inDriver")
        private val WINDOW_EVENTS = setOf(
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED,
        )

        @Volatile
        var lastRead: ReadInfo? = null

        fun readLog(context: Context): String {
            val f = File(context.filesDir, "offer_reads.log")
            return if (f.exists()) f.readText() else ""
        }

        fun platformOf(pkg: String): String = when {
            pkg.startsWith("com.ubercab") -> "Uber"
            pkg.startsWith("com.taxis99") -> "99"
            else -> "inDrive"
        }

        fun isEnabled(context: Context): Boolean {
            val cn = ComponentName(context, OfferCaptureService::class.java).flattenToString()
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                ?: return false
            return enabled.split(":").any { it.equals(cn, ignoreCase = true) }
        }

        fun settingsIntent(): Intent =
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
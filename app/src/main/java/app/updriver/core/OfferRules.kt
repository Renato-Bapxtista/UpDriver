package app.updriver.core

import app.updriver.data.Offer
import app.updriver.data.Ride

data class OfferDraft(
    val platform: String,
    val value: Double,
    val kmPickup: Double,
    val kmTrip: Double,
    val minPickup: Int,
    val minTrip: Int,
    val origin: String,
    val destination: String,
    val rating: Double?,
    val estPerKm: Double? = null
)

object OfferRules {
    private val FARE = Regex("""R\$\s*([\d.,]+)""")
    private val STAGE = Regex("""(\d+)\s*min(?:utos?)?\s*[·(]?\s*([\d.,]+)\s*km""")
    private val STAGE_REV = Regex("""([\d.,]+)\s*km\s*[·)]?\s*(\d+)\s*min""")
    private val RATING = Regex("""(\d[.,]\d{1,2})\s*\(\d+\)""")
    private val EST = Regex("""Est\.\s*de\s*R\$\s*([\d.,]+)\s*/km""")
    private val BUTTONS = setOf("aceitar", "recusar", "rejeitar", "cancelar", "tenho interesse")

    // Elementos de tela e barra de status que o OCR lê como texto mas nunca são endereço.
    private val CHROME = setOf(
        "5g", "4g", "3g", "lte", "wi-fi", "wifi", "verificado", "lucro", "nota", "x",
        "parada", "1 parada", "l parada", "uber x", "uberx", "compacto", "hoje", "voltar", "exclusivo",
        "viagem longa", "destino extra", "radar de viagens", "você está online", "combinação em andamento"
    )
    private val STREET = listOf("rua", "av.", "av ", "avenida", "estrada", "est.", "est ", "travessa", "alameda", "praça", "rodovia", "largo", "via ")

    data class OcrLine(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int)

    fun addressScore(t: String): Int {
        val s = t.trim().lowercase()
        if (s.isEmpty() || s in CHROME || s in BUTTONS) return -1000
        if (s.contains("uber pro") || s.contains("de ganhos") || s.contains("viagem longa") || s.contains("destino extra")) return -1000
        if (!t.any { it.isLetter() } || isPattern(t) || t.contains("do destino")) return -1000
        var score = t.length
        if (t.contains(",") || STREET.any { s.startsWith(it) }) score += 100
        if (t.length < 8) score -= 40
        return score
    }

    // Textos da tela de oferta da Uber, na ordem em que o serviço de acessibilidade os lê.
    val SAMPLE_UBER_TEXTS = listOf(
        "UberX", "Exclusivo", "R$ 15,06", "Est. de R$1,41/km", "4,96 (99)",
        "8 min (7.8 km)", "Av. Alfried Krupp, Jardim Europa, Campo Limpo Paulista",
        "7 minutos (2.9 km)", "Rua Diamante, 270, Campo Limpo Paulista, Campo Limpo Paulista",
        "12 minutos do destino", "Aceitar"
    )

    fun num(s: String): Double? {
        val t = s.trim()
        val normalized = if (t.contains(",")) t.replace(".", "").replace(",", ".") else t
        return normalized.toDoubleOrNull()
    }

    // OCR troca dígitos por letras parecidas ("2.1" vira "2.l"): corrige só dentro de token numérico.
    private val OCR_NUM = Regex("""[\d.,lI|Oo]+""")
    private fun fixOcrDigits(t: String): String = OCR_NUM.replace(t) { m ->
        val s = m.value
        if (!s.any { it.isDigit() }) return@replace s
        var mapped = s.map { when (it) { 'l', 'I', '|' -> '1'; 'O', 'o' -> '0'; else -> it } }.joinToString("")
        val sep = mapped.indexOfFirst { it == '.' || it == ',' }
        // km da Uber tem 1 decimal: letra solta após decimal completo é ruído, não dígito.
        if (sep >= 0 && s.last() in "lI|Oo" && mapped.length - sep - 1 > 1) mapped = mapped.dropLast(1)
        mapped
    }

    private val EXPIRED = Regex("""(?i)esta solicitação não está mais|dispon[ií]vel""")
    private val KM_UNIT = Regex("""(\d[.,]?\d*)\s*k(?:m|mi|n)?(?![A-Za-z])""")
    private val OCR_MIN = Regex("""(?<![A-Za-z0-9])[lI|Oo]{1,3}(?=\s*min)""")

    // Banner de oferta expirada gruda na linha da etapa; unidade de km sai truncada ("105k", "33 kmi");
    // "11 minutos" vira "ll minutos" e o token sem dígitos escapa do fixOcrDigits.
    private fun cleanOcrText(t: String): String {
        var s = EXPIRED.replace(t, " ")
        s = KM_UNIT.replace(s) { it.groupValues[1] + " km" }
        s = OCR_MIN.replace(s) { m -> m.value.map { if (it in "lI|") '1' else '0' }.joinToString("") }
        return s
    }

    // O R$/km estimado que a própria plataforma mostra na tela denuncia valor ou km engolido
    // pelo OCR: entre leituras da mesma oferta, fica a que bate com a estimativa.
    fun score(d: OfferDraft): Double {
        val km = d.kmPickup + d.kmTrip
        if (km <= 0) return Double.MAX_VALUE
        val implied = d.value / km
        val est = d.estPerKm
        if (est != null && est > 0) return kotlin.math.abs(implied - est) / est
        return if (implied in 0.7..5.0) 0.0 else kotlin.math.abs(implied - 2.0)
    }

    fun bestOf(ds: List<OfferDraft>): OfferDraft? = ds.minByOrNull { score(it) }

    private fun fixValue(value: Double, stages: List<Stage>, joined: String): Double {
        val est = EST.find(joined)?.let { num(it.groupValues[1]) } ?: return value
        val km = stages[0].km + stages[1].km
        if (km <= 0 || est <= 0) return value
        fun ok(v: Double) = v / km >= est * 0.6 && v / km <= est * 1.6
        if (ok(value)) return value
        for (f in listOf(0.1, 0.01, 10.0)) if (ok(value * f)) return value * f
        return value
    }

    private fun isPattern(t: String): Boolean =
        FARE.containsMatchIn(t) || STAGE.containsMatchIn(t) || STAGE_REV.containsMatchIn(t) || RATING.containsMatchIn(t)

    private fun isAddress(t: String): Boolean =
        t.any { it.isLetter() } && !isPattern(t) && t.lowercase() !in BUTTONS &&
            t.trim().lowercase() !in CHROME && !t.contains("do destino") &&
            !t.lowercase().let { it.contains("uber pro") || it.contains("de ganhos") || it.contains("viagem longa") || it.contains("destino extra") }

    private data class Stage(val min: Int, val km: Double, val address: String, val kmRaw: String, val top: Int = 0)

    // OCR engole o separador decimal de km ("17.4" vira "174"): o R$/km estimado na tela denuncia.
    private fun fixKm(stages: List<Stage>, value: Double, joined: String): List<Stage> {
        val est = EST.find(joined)?.let { num(it.groupValues[1]) }
        fun implied(s: List<Stage>) = value / (s[0].km + s[1].km)
        fun ok(v: Double) = if (est != null) v >= est * 0.6 && v <= est * 1.6 else v >= 0.7 && v <= 5.0
        if (ok(implied(stages))) return stages
        val fixed = stages.mapIndexed { i, s ->
            if (i < 2 && !s.kmRaw.contains('.') && !s.kmRaw.contains(',')) s.copy(km = s.km / 10) else s
        }
        return if (ok(implied(fixed))) fixed else stages
    }

    fun parse(texts: List<String>, platform: String): OfferDraft? {
        // NBSP aparece em valores formatados pelo Android; \s de regex não o casa.
        val clean = texts.map { it.replace(' ', ' ').replace(' ', ' ').trim() }.filter { it.isNotEmpty() }
        if (clean.isEmpty()) return null
        // Nós separados ("R$" / "15,06", "8 min" / "(7.8 km") só casam no texto juntado.
        val joined = clean.joinToString("\n")
        var value: Double? = null
        for (m in FARE.findAll(joined)) {
            val after = joined.substring(m.range.last + 1).trimStart()
            if (after.startsWith("/km")) continue
            // "+R$ 4,25 incluído" é bônus, não tarifa; pode vir antes do valor na ordem de leitura.
            if (after.startsWith("incluído") || after.startsWith("incluido")) continue
            if (m.range.first > 0 && joined[m.range.first - 1] == '+') continue
            value = num(m.groupValues[1])
            if (value != null) break
        }
        if (value == null) return null

        val starts = ArrayList<Int>(clean.size)
        var pos = 0
        for (t in clean) {
            starts.add(pos)
            pos += t.length + 1
        }
        val matches = ArrayList<Pair<MatchResult, Boolean>>()
        STAGE.findAll(joined).forEach { matches.add(it to true) }
        STAGE_REV.findAll(joined).forEach { matches.add(it to false) }
        matches.sortBy { it.first.range.first }
        val stages = ArrayList<Stage>()
        var lastEnd = -1
        for ((m, minFirst) in matches) {
            if (m.range.first <= lastEnd) continue
            val min: Int?
            val km: Double?
            if (minFirst) {
                min = m.groupValues[1].toIntOrNull()
                km = num(m.groupValues[2])
            } else {
                km = num(m.groupValues[1])
                min = m.groupValues[2].toIntOrNull()
            }
            if (min == null || km == null) continue
            val idx = starts.indexOfLast { it <= m.range.last }
            var address: String? = null
            for (j in idx + 1 until minOf(idx + 3, clean.size)) {
                if (isAddress(clean[j])) {
                    address = clean[j]
                    break
                }
            }
            if (address == null) continue
            lastEnd = m.range.last
            stages.add(Stage(min, km, address, if (minFirst) m.groupValues[2] else m.groupValues[1]))
        }
        if (stages.size < 2) return null
        val fixed = fixKm(stages, value, joined)
        val fare = fixValue(value, fixed, joined)

        val (minPickup, kmPickup, origin) = fixed[0]
        val (minTrip, kmTrip, destination) = fixed[1]
        val rating = RATING.find(joined)?.let { num(it.groupValues[1]) }
        val est = EST.find(joined)?.let { num(it.groupValues[1]) }
        return OfferDraft(platform, fare, kmPickup, kmTrip, minPickup, minTrip, origin, destination, rating, est)
    }

    // OCR devolve linhas com posição: o endereço é a linha abaixo da etapa, na mesma coluna —
    // não a próxima linha na ordem de leitura, que pode ser barra de status ou botão.
    fun parseOcr(lines: List<OcrLine>, platform: String): OfferDraft? {
        val clean = lines
            .map { OcrLine(fixOcrDigits(cleanOcrText(it.text.replace(' ', ' ').replace(' ', ' ').trim())), it.left, it.top, it.right, it.bottom) }
            .filter { it.text.isNotEmpty() }
        if (clean.isEmpty()) return null
        val texts = clean.map { it.text }
        val joined = texts.joinToString("\n")
        var value: Double? = null
        for (m in FARE.findAll(joined)) {
            val after = joined.substring(m.range.last + 1).trimStart()
            if (after.startsWith("/km")) continue
            if (after.startsWith("incluído") || after.startsWith("incluido")) continue
            if (m.range.first > 0 && joined[m.range.first - 1] == '+') continue
            value = num(m.groupValues[1])
            if (value != null) break
        }
        if (value == null) return null

        var stages = ocrStages(clean, joined, relaxed = false)
        // A caixa real do OCR às vezes deixa o endereço fora da janela estrita (banner entre as linhas):
        // a segunda passada amplia a janela em vez de descartar a oferta.
        if (stages.size < 2) stages = ocrStages(clean, joined, relaxed = true)
        if (stages.size < 2) return null
        val fixed = fixKm(stages, value, joined)
        val fare = fixValue(value, fixed, joined)

        val (minPickup, kmPickup, origin) = fixed[0]
        val (minTrip, kmTrip, destination) = fixed[1]
        val rating = RATING.find(joined)?.let { num(it.groupValues[1]) }
        val est = EST.find(joined)?.let { num(it.groupValues[1]) }
        return OfferDraft(platform, fare, kmPickup, kmTrip, minPickup, minTrip, origin, destination, rating, est)
    }

    private fun ocrStages(clean: List<OfferRules.OcrLine>, joined: String, relaxed: Boolean): List<Stage> {
        val texts = clean.map { it.text }
        val starts = ArrayList<Int>(clean.size)
        var pos = 0
        for (t in texts) {
            starts.add(pos)
            pos += t.length + 1
        }
        val matches = ArrayList<Pair<MatchResult, Boolean>>()
        STAGE.findAll(joined).forEach { matches.add(it to true) }
        STAGE_REV.findAll(joined).forEach { matches.add(it to false) }
        matches.sortBy { it.first.range.first }
        val stages = ArrayList<Stage>()
        var lastEnd = -1
        for ((m, minFirst) in matches) {
            if (m.range.first <= lastEnd) continue
            val min: Int?
            val km: Double?
            if (minFirst) {
                min = m.groupValues[1].toIntOrNull()
                km = num(m.groupValues[2])
            } else {
                km = num(m.groupValues[1])
                min = m.groupValues[2].toIntOrNull()
            }
            if (min == null || km == null) continue
            val idx = starts.indexOfLast { it <= m.range.last }
            val stage = clean[idx]
            val height = (stage.bottom - stage.top).coerceAtLeast(1)
            val below = clean.filterIndexed { j, l ->
                val vertical = if (relaxed) l.top >= stage.top && l.top - stage.bottom < height * 8
                else l.top >= stage.bottom - 6 && l.top - stage.bottom < height * 4
                j != idx && vertical && l.left < stage.right && l.right > stage.left
            }.sortedBy { it.top }
            var address: String? = null
            for (c in below) {
                if (addressScore(c.text) < 0) continue
                address = c.text
                var prev = c
                for (n in below) {
                    if (n.top <= prev.top) continue
                    val h = (prev.bottom - prev.top).coerceAtLeast(1)
                    val gap = n.top - prev.bottom
                    // Wrap da cidade depois da vírgula pode vir com entrelinha maior.
                    if (gap > h * 2 || (gap > h && !prev.text.endsWith(","))) break
                    if (n.left >= prev.right || n.right <= prev.left) break
                    if (!isAddress(n.text)) break
                    if (STREET.any { n.text.lowercase().startsWith(it) }) break
                    address += " " + n.text
                    prev = n
                }
                break
            }
            if (address == null) continue
            lastEnd = m.range.last
            stages.add(Stage(min, km, address, if (minFirst) m.groupValues[2] else m.groupValues[1], stage.top))
        }
        // A ordem de leitura do OCR não é a ordem da tela: embarque sempre acima do destino.
        return stages.sortedBy { it.top }
    }

    // A oferta vira viagem concluída; os tempos estimados da plataforma ancoram as etapas no instante da captura.
    fun rideFromOffer(o: Offer): Ride {
        val boardedAt = o.at + o.minPickup * 60_000L
        return Ride(
            shiftId = o.shiftId, platform = o.platform, origin = o.origin, destination = o.destination,
            value = o.value, km = o.kmPickup + o.kmTrip, minutes = o.minPickup + o.minTrip,
            at = o.at, status = RideRules.CONCLUIDA,
            boardedAt = boardedAt, endedAt = boardedAt + o.minTrip * 60_000L
        )
    }
}
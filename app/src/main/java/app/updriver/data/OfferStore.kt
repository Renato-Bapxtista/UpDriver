package app.updriver.data

import kotlinx.coroutines.flow.Flow

/*
 * Agregado das ofertas lidas na tela do app de transporte. Nada aqui sobe para servidor:
 * a oferta e o print ficam só no aparelho e são apagados junto com o turno.
 */
class OfferStore internal constructor(private val db: AppDatabase) {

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

    suspend fun markOfferRegistered(offerId: Long, rideId: Long) = db.offers().markRegistered(offerId, rideId)

    suspend fun attachOffer(offerId: Long, shiftId: Long) = db.offers().attach(offerId, shiftId)

    companion object {
        const val DUP_WINDOW_MS = 600_000L
        const val SAME_SCREEN_WINDOW_MS = 180_000L
    }
}

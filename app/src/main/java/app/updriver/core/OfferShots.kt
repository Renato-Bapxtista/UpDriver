package app.updriver.core

import java.io.File

// Prints ficam só neste aparelho: oferta não registrada perde o print junto com ela;
// registrada, o print vira arquivo da viagem e expira em 7 dias.
object OfferShots {
    private const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

    var dir: File? = null

    private fun file(name: String): File? = dir?.let { File(it, name) }

    fun saveOfferShot(offerId: Long, png: ByteArray) {
        file("offer_$offerId.png")?.writeBytes(png)
    }

    fun promote(offerId: Long, rideId: Long) {
        val from = file("offer_$offerId.png") ?: return
        val to = file("ride_$rideId.png") ?: return
        if (from.exists()) from.renameTo(to)
    }

    fun deleteOfferShot(offerId: Long) {
        file("offer_$offerId.png")?.delete()
    }

    fun rideFile(rideId: Long): File? = file("ride_$rideId.png")?.takeIf { it.exists() }

    fun offerFile(offerId: Long): File? = file("offer_$offerId.png")?.takeIf { it.exists() }

    fun sweep() {
        val d = dir ?: return
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        d.listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }
    }
}
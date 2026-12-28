package app.updriver.ui

import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object Fmt {
    private val ptBr = Locale("pt", "BR")
    private val currency = NumberFormat.getCurrencyInstance(ptBr)

    fun brl(v: Double): String = currency.format(v)
    fun num(v: Double, dec: Int = 1): String = String.format(ptBr, "%.${dec}f", v)
    fun km(v: Double): String = "${num(v)} km"

    fun dur(sec: Int): String {
        val h = sec / 3600
        val m = (sec % 3600) / 60
        return if (h > 0) "${h}h ${m}min" else "${m}min"
    }

    fun clock(sec: Int): String {
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return "%02d:%02d:%02d".format(h, m, s)
    }

    fun dateShort(iso: String): String = runCatching {
        LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("dd MMM", ptBr))
    }.getOrDefault(iso)

    fun dateBR(iso: String): String = runCatching {
        LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("dd/MM/yyyy", ptBr))
    }.getOrDefault(iso)

    fun rides(n: Int): String = "$n ${if (n == 1) "corrida" else "corridas"}"

    fun dateFull(iso: String): String = runCatching {
        LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("dd 'de' MMMM", ptBr))
    }.getOrDefault(iso)

    fun weekday(iso: String): String = runCatching {
        LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEE", ptBr))
    }.getOrDefault("")

    fun timeHM(epoch: Long): String =
        java.time.Instant.ofEpochMilli(epoch).atZone(java.time.ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm", ptBr))

    fun monthLabel(offset: Int): String {
        val ym = YearMonth.now().plusMonths(offset.toLong())
        val label = ym.format(DateTimeFormatter.ofPattern("MMMM 'de' yyyy", ptBr))
        return label.replaceFirstChar { it.uppercase(ptBr) }
    }

    fun monthKey(offset: Int): String = YearMonth.now().plusMonths(offset.toLong()).toString()

    fun greeting(): String {
        val h = java.time.LocalTime.now().hour
        return when {
            h < 12 -> "Bom dia"
            h < 18 -> "Boa tarde"
            else -> "Boa noite"
        }
    }
}
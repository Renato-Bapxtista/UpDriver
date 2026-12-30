package app.updriver.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.updriver.R
import app.updriver.core.RideRules
import java.time.LocalTime

// Fmt só converte número e data. A palavra em volta (unidade, plural, saudação) vem de strings.xml,
// então quem precisa do texto passa por aqui: versão @Composable para as telas e versão Context para
// serviço de primeiro plano, overlay e logs.

object Res {
    fun km(ctx: Context, v: Double, dec: Int = 1): String = ctx.getString(R.string.fmt_km, Fmt.num(v, dec))

    fun dur(ctx: Context, sec: Int): String {
        val h = sec / 3600
        val m = (sec % 3600) / 60
        return if (h > 0) ctx.getString(R.string.fmt_hours_minutes, h, m) else ctx.getString(R.string.fmt_minutes_only, m)
    }
}

@Composable
fun kmText(v: Double, dec: Int = 1): String = stringResource(R.string.fmt_km, Fmt.num(v, dec))

@Composable
fun durText(sec: Int): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    return if (h > 0) stringResource(R.string.fmt_hours_minutes, h, m) else stringResource(R.string.fmt_minutes_only, m)
}

@Composable
fun ridesText(n: Int): String =
    if (n == 1) stringResource(R.string.rides_one) else stringResource(R.string.rides_many, n)

@Composable
fun greetingText(): String = stringResource(greetingId())





// Horário do turno no formato "08:12–16:40"; o traço sozinho significa turno ainda aberto.
@Composable
fun timeRange(startAt: Long, endAt: Long?): String =
    stringResource(
        R.string.fmt_time_range,
        Fmt.timeHM(startAt),
        endAt?.let { Fmt.timeHM(it) } ?: stringResource(R.string.common_ellipsis)
    )

@Composable
fun rideStatusLabel(status: String): String {
    val id = RideRules.labelId(status)
    return if (id == 0) status else stringResource(id)
}

fun greetingId(): Int = when (LocalTime.now().hour) {
    in 0..11 -> R.string.greeting_morning
    in 12..17 -> R.string.greeting_afternoon
    else -> R.string.greeting_evening
}

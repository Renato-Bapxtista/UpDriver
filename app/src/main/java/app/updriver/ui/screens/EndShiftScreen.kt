package app.updriver.ui.screens
import app.updriver.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.updriver.ui.Fmt
import app.updriver.ui.kmText
import app.updriver.ui.durText
import app.updriver.ui.ScreenVm
import app.updriver.ui.shareOf
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.components.GradientHero
import app.updriver.ui.components.UpButton
import app.updriver.ui.components.UpCard
import app.updriver.ui.components.UpField
import app.updriver.ui.theme.UpGreen
import app.updriver.ui.theme.UpInk
import app.updriver.ui.theme.UpRed

@Composable
fun EndShiftScreen(vm: ScreenVm) {
    val ctx = LocalContext.current
    val active by vm.active.collectAsState()
    val currentVehicle by vm.vehicle.collectAsState()
    val me by vm.user.collectAsState()
    val a = active
    if (a == null) {
        LaunchedEffect(Unit) { vm.navigate("dashboard") }
        return
    }
    val v = currentVehicle ?: app.updriver.data.Vehicle()
    var revenue by remember(a.shiftId) { mutableStateOf(if (a.revenue > 0) Fmt.num(a.revenue, 2) else "") }
    var odoEnd by remember(a.shiftId) {
        mutableStateOf(Fmt.num((a.odoStart ?: v.odometer) + a.km, 0))
    }
    var note by remember(a.shiftId) { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val rev = revenue.replace(",", ".").toDoubleOrNull() ?: 0.0
    val fuel = if (a.fuelSpent > 0) a.fuelSpent else a.km / v.consumoKmL * v.fuelPrice
    val share = vm.costShares.collectAsState().value.shareOf(me?.id)
    val fixed = v.fixedDaily(me?.daysOffPerWeek ?: 0, share)
    val other = a.otherSpent + fixed
    val profit = rev - fuel - other
    val hours = a.totalSec / 3600.0

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.navigate("active") }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) }
            Text(stringResource(R.string.act_end_shift), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }

        UpCard {
            Text(stringResource(R.string.end_summary), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(10.dp))
            EndRow(stringResource(R.string.end_km_gps), kmText(a.km))
            val bd = app.updriver.core.RideRules.breakdown(a.km, a.track, a.rides)
            EndRow(stringResource(R.string.end_km_free), kmText(bd.livre))
            EndRow(stringResource(R.string.end_km_pickup), kmText(bd.buscando))
            EndRow(stringResource(R.string.end_km_with), kmText(bd.comPassageiro))
            EndRow(stringResource(R.string.end_total_duration), durText(a.totalSec))
            EndRow(stringResource(R.string.end_rides_done), stringResource(R.string.fmt_count_brl, app.updriver.core.RideRules.completedCount(a.rides), Fmt.brl(a.revenue)))
            EndRow(stringResource(R.string.end_trip_time), durText(a.tripSec))
            EndRow(stringResource(R.string.end_logged_costs), Fmt.brl(a.fuelSpent + a.otherSpent))
            if (fixed > 0) EndRow(
                if (share < 100) stringResource(R.string.end_fixed_mine, share) else stringResource(R.string.end_fixed_day),
                Fmt.brl(fixed)
            )
        }

        UpCard {
            Text(stringResource(R.string.end_closing), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(12.dp))
            UpField(revenue, { revenue = it }, stringResource(R.string.end_revenue), keyboardType = KeyboardType.Decimal, suffix = "R$")
            Spacer(Modifier.height(10.dp))
            UpField(odoEnd, { odoEnd = it }, stringResource(R.string.end_odometer), keyboardType = KeyboardType.Decimal, suffix = "km")
            Spacer(Modifier.height(10.dp))
            UpField(note, { note = it }, stringResource(R.string.common_notes), placeholder = stringResource(R.string.end_notes_hint), singleLine = false)
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error!!, color = UpRed, fontSize = 13.sp)
            }
        }

        GradientHero {
            Text(stringResource(R.string.end_projected), color = UpInk.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            Text(Fmt.brl(profit), color = UpInk, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EndMini(stringResource(R.string.cat_combustivel), Fmt.brl(fuel), Modifier.weight(1f))
                EndMini(stringResource(R.string.cat_outros), Fmt.brl(other), Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EndMini(stringResource(R.string.common_per_km), Fmt.brl(if (a.km > 0.01) rev / a.km else 0.0), Modifier.weight(1f))
                EndMini(stringResource(R.string.common_per_hour), Fmt.brl(if (hours > 0.01) profit / hours else 0.0), Modifier.weight(1f))
            }
        }

        UpButton(stringResource(R.string.end_confirm), onClick = {
            if (revenue.isBlank() || rev < 0) {
                error = ctx.getString(R.string.end_err_revenue)
            } else {
                vm.endShift(rev, odoEnd.replace(",", ".").toDoubleOrNull(), note)
            }
        }, gradient = true, icon = Icons.Filled.CheckCircle)
        UpButton(stringResource(R.string.end_back), { vm.navigate("active") })
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun EndRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EndMini(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(UpInk.copy(alpha = 0.14f)).padding(10.dp)) {
        Text(label, color = UpInk.copy(alpha = 0.75f), fontSize = 10.sp)
        Text(value, color = UpInk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Preview(name = "Finalizar turno", showBackground = true, heightDp = 1200)
@Composable
private fun EndShiftPreview() = PreviewFrame { EndShiftScreen(PreviewVm()) }

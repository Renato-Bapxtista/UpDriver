package app.updriver.ui.screens
import app.updriver.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddRoad
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.MyLocation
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
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.components.GradientHero
import app.updriver.ui.components.RouteMap
import app.updriver.ui.components.SectionHeader
import app.updriver.ui.components.StatusPill
import app.updriver.ui.components.UpButton
import app.updriver.ui.components.UpCard
import app.updriver.ui.components.UpChip
import app.updriver.ui.components.UpField
import app.updriver.ui.components.UpSelect
import app.updriver.ui.components.UpSheet
import app.updriver.ui.theme.UpAmber
import app.updriver.ui.theme.UpCyan
import app.updriver.ui.theme.UpGreen
import app.updriver.ui.theme.UpInk
import app.updriver.ui.theme.UpRed

@Composable
fun ActiveShiftScreen(vm: ScreenVm) {
    val active by vm.active.collectAsState()
    val prefs by vm.prefs.collectAsState()
    val currentVehicle by vm.vehicle.collectAsState()
    val offers by vm.offers.collectAsState()
    var showRide by remember { mutableStateOf(false) }
    var showFuel by remember { mutableStateOf(false) }
    var completing by remember { mutableStateOf<app.updriver.data.Ride?>(null) }
    var cancelling by remember { mutableStateOf<app.updriver.data.Ride?>(null) }
    var editing by remember { mutableStateOf<app.updriver.data.Ride?>(null) }
    val a = active
    if (a == null) {
        LaunchedEffect(Unit) { vm.navigate("dashboard") }
        return
    }
    val v = currentVehicle ?: app.updriver.data.Vehicle()
    val fuelEstimate = if (a.fuelSpent > 0) a.fuelSpent else a.km / v.consumoKmL * v.fuelPrice
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var captureOn by remember { mutableStateOf(app.updriver.service.OfferCaptureService.isEnabled(ctx)) }
    LaunchedEffect(Unit) {
        while (true) {
            captureOn = app.updriver.service.OfferCaptureService.isEnabled(ctx)
            kotlinx.coroutines.delay(3000)
        }
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.navigate("dashboard") }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back))
            }
            Text(stringResource(R.string.act_title), fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
            StatusPill(a.status)
        }

        if (!captureOn) {
            UpCard {
                Text(stringResource(R.string.act_capture_off_title), color = UpRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    stringResource(R.string.act_capture_off_body),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                Spacer(Modifier.height(8.dp))
                UpButton(stringResource(R.string.act_enable_accessibility), onClick = { ctx.startActivity(app.updriver.service.OfferCaptureService.settingsIntent()) }, gradient = true)
            }
        }

        GradientHero {
            Text(stringResource(R.string.act_km_driven), color = UpInk.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            Text(Fmt.num(a.km), color = UpInk, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
            Text(Fmt.clock(a.totalSec), color = UpInk.copy(alpha = 0.85f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActiveMini(stringResource(R.string.status_online), durText(a.onlineSec), Modifier.weight(1f))
                ActiveMini(stringResource(R.string.status_trip), durText(a.tripSec), Modifier.weight(1f))
                ActiveMini(stringResource(R.string.status_paused), durText(a.pausedSec), Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActiveMini(
                    stringResource(R.string.act_rides),
                    stringResource(R.string.fmt_count_brl, app.updriver.core.RideRules.completedCount(a.rides), Fmt.brl(a.revenue)),
                    Modifier.weight(1f)
                )
                ActiveMini(stringResource(R.string.cat_combustivel), Fmt.brl(fuelEstimate), Modifier.weight(1f))
            }
        }

        val bd = app.updriver.core.RideRules.breakdown(a.km, a.track, a.rides)
        UpCard {
            Text(stringResource(R.string.act_stage_title), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StageKm(stringResource(R.string.act_stage_free), bd.livre, Modifier.weight(1f))
                StageKm(stringResource(R.string.ride_searching), bd.buscando, Modifier.weight(1f))
                StageKm(stringResource(R.string.act_stage_with), bd.comPassageiro, Modifier.weight(1f))
            }
        }

        RouteMap(
            a.points, live = true, dark = prefs.themeDark,
            modifier = Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(18.dp))
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.MyLocation, null, tint = if (a.gpsAvailable) UpGreen else UpAmber, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                if (a.gpsAvailable) stringResource(
                    R.string.act_gps_live,
                    a.accuracy?.let { stringResource(R.string.fmt_meters, Fmt.num(it.toDouble(), 0)) }
                        ?: stringResource(R.string.act_gps_waiting)
                ) else stringResource(R.string.act_gps_nosignal),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        UpCard {
            Text(stringResource(R.string.act_status_title), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UpChip(stringResource(R.string.status_online), a.status == "online", { vm.setStatus("online") })
                UpChip(stringResource(R.string.status_trip), a.status == "viagem", { vm.setStatus("viagem") }, color = UpCyan)
                UpChip(stringResource(R.string.status_paused), a.status == "pausado", { vm.setStatus("pausado") }, color = UpAmber)
            }
            Spacer(Modifier.height(14.dp))
            if (!a.gpsAvailable) {
                Text(stringResource(R.string.act_gps_holds_km), fontSize = 12.sp, color = UpAmber)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            UpButton(stringResource(R.string.act_new_ride), { showRide = true }, Modifier.weight(1f), icon = Icons.Filled.AddRoad)
            UpButton(stringResource(R.string.act_fuel), { showFuel = true }, Modifier.weight(1f), icon = Icons.Filled.LocalGasStation)
        }
        UpButton(
            stringResource(R.string.act_offers_captured, offers.size), { vm.navigate("offers") },
            Modifier.fillMaxWidth(), icon = Icons.Filled.ListAlt
        )

        if (a.rides.isNotEmpty()) {
            UpCard {
                SectionHeader(stringResource(R.string.act_shift_rides))
                Spacer(Modifier.height(8.dp))
                a.rides.reversed().forEach { r ->
                    val open = app.updriver.core.RideRules.isOpen(r.status)
                    val stageKm = if (open) {
                        val (bk, ck) = app.updriver.core.RideRules.rideStageKm(a.track, r)
                        if (r.status == app.updriver.core.RideRules.BUSCANDO) stringResource(R.string.act_ride_stage_pickup, Fmt.num(bk))
                        else stringResource(R.string.act_ride_stage_with, Fmt.num(ck))
                    } else ""
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .then(if (!open) Modifier.clickable { editing = r } else Modifier)
                            .padding(vertical = 6.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.route_line, r.origin, r.destination), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    run {
                                        val head = stringResource(R.string.fmt_pair, r.platform, Fmt.timeHM(r.at))
                                        if (r.km > 0) stringResource(R.string.act_ride_km_line, head, Fmt.num(r.km), r.minutes) else head
                                    } + stageKm,
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (r.value > 0 || r.status == app.updriver.core.RideRules.CONCLUIDA) {
                                Text(
                                    Fmt.brl(r.value), fontWeight = FontWeight.Bold, fontSize = 13.sp,
                                    color = if (r.status == app.updriver.core.RideRules.CANCELADA_PASSAGEIRO) UpAmber else UpGreen
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            RideStatusBadge(r.status)
                        }
                        if (open) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (r.status == app.updriver.core.RideRules.BUSCANDO) {
                                    UpChip(stringResource(R.string.act_board), false, { vm.advanceRide(r.id) }, color = UpCyan)
                                } else {
                                    UpChip(stringResource(R.string.act_complete), false, { completing = r }, color = UpGreen)
                                }
                                UpChip(stringResource(R.string.common_cancel), false, { cancelling = r }, color = UpRed)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.act_edit_ended_hint), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        UpButton(stringResource(R.string.act_end_shift), { vm.navigate("end") }, danger = true, icon = Icons.Filled.Flag)
        Spacer(Modifier.height(20.dp))
    }

    if (showRide) RideSheet(vm) { showRide = false }
    if (showFuel) FuelSheet(vm) { showFuel = false }
    completing?.let { r -> RideCompleteSheet(vm, r) { completing = null } }
    cancelling?.let { r -> RideCancelSheet(vm, r) { cancelling = null } }
    editing?.let { r -> RideEditSheet(vm, r) { editing = null } }
}

@Composable
private fun ActiveMini(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(UpInk.copy(alpha = 0.14f)).padding(10.dp)) {
        Text(label, color = UpInk.copy(alpha = 0.75f), fontSize = 10.sp)
        Text(value, color = UpInk, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
private fun StageKm(label: String, km: Double, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(10.dp)
    ) {
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(kmText(km), fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun RideSheet(vm: ScreenVm, onDismiss: () -> Unit) {
    var platform by remember { mutableStateOf("Uber") }
    var origin by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    UpSheet(stringResource(R.string.act_new_ride), onDismiss) {
        Text(
            stringResource(R.string.ride_sheet_body),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        UpSelect(stringResource(R.string.ride_platform), listOf("Uber" to "Uber", "99" to "99", "inDrive" to "inDrive", "Particular" to "Particular"), platform, { platform = it })
        Spacer(Modifier.height(10.dp))
        UpField(origin, { origin = it }, stringResource(R.string.ride_origin), placeholder = stringResource(R.string.ride_origin_hint))
        Spacer(Modifier.height(10.dp))
        UpField(destination, { destination = it }, stringResource(R.string.ride_destination), placeholder = stringResource(R.string.ride_destination_hint))
        Spacer(Modifier.height(16.dp))
        UpButton(stringResource(R.string.ride_start), onClick = {
            vm.startRide(platform, origin.ifBlank { "—" }, destination.ifBlank { "—" })
            onDismiss()
        }, gradient = true)
    }
}

@Composable
fun FuelSheet(vm: ScreenVm, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val currentVehicle by vm.vehicle.collectAsState()
    var liters by remember { mutableStateOf("") }
    var price by remember { mutableStateOf(currentVehicle?.let { Fmt.num(it.fuelPrice, 2) } ?: "") }
    var station by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val l = liters.replace(",", ".").toDoubleOrNull()
    val p = price.replace(",", ".").toDoubleOrNull()
    val total = if (l != null && p != null && l > 0 && p > 0) l * p else null
    UpSheet(stringResource(R.string.fuel_title), onDismiss) {
        Text(
            stringResource(R.string.fuel_sheet_body),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            UpField(liters, { liters = it }, stringResource(R.string.fuel_liters), keyboardType = KeyboardType.Decimal, suffix = "L", modifier = Modifier.weight(1f))
            UpField(price, { price = it }, stringResource(R.string.fuel_price_per_liter), keyboardType = KeyboardType.Decimal, suffix = "R$", modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        UpField(station, { station = it }, stringResource(R.string.fuel_station), placeholder = stringResource(R.string.fuel_station_hint))
        if (total != null) {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.fuel_total, Fmt.brl(total)), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = UpGreen)
        }
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = UpRed, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        UpButton(stringResource(R.string.fuel_submit), onClick = {
            when {
                l == null || l <= 0 -> error = ctx.getString(R.string.fuel_err_liters)
                p == null || p <= 0 -> error = ctx.getString(R.string.fuel_err_price)
                else -> {
                    val desc = if (station.isNotBlank()) ctx.getString(R.string.fuel_desc_with_station, station.trim()) else ctx.getString(R.string.fuel_title)
                    vm.addShiftExpense("combustivel", desc, l * p, l, p, station.trim())
                    onDismiss()
                }
            }
        }, gradient = true, icon = Icons.Filled.LocalGasStation)
    }
}

@Preview(name = "Turno ativo", showBackground = true, heightDp = 1700)
@Composable
private fun ActiveShiftPreview() = PreviewFrame { ActiveShiftScreen(PreviewVm()) }

@Preview(name = "Sheet: nova viagem", showBackground = true, heightDp = 900)
@Composable
private fun RideSheetPreview() = PreviewFrame { RideSheet(PreviewVm()) {} }

@Preview(name = "Sheet: abastecimento", showBackground = true, heightDp = 900)
@Composable
private fun FuelSheetPreview() = PreviewFrame { FuelSheet(PreviewVm()) {} }

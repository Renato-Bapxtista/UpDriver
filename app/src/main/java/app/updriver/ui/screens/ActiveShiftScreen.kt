package app.updriver.ui.screens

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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
            }
            Text("Turno ativo", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
            StatusPill(a.status)
        }

        if (!captureOn) {
            UpCard {
                Text("Captura de ofertas desligada", color = UpRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    "O serviço de acessibilidade do UpDriver está desativado: nenhuma oferta será lida neste turno.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                Spacer(Modifier.height(8.dp))
                UpButton("Ativar nas configurações", onClick = { ctx.startActivity(app.updriver.service.OfferCaptureService.settingsIntent()) }, gradient = true)
            }
        }

        GradientHero {
            Text("KM RODADOS", color = UpInk.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            Text(Fmt.num(a.km), color = UpInk, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
            Text(Fmt.clock(a.totalSec), color = UpInk.copy(alpha = 0.85f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActiveMini("Online", Fmt.dur(a.onlineSec), Modifier.weight(1f))
                ActiveMini("Em viagem", Fmt.dur(a.tripSec), Modifier.weight(1f))
                ActiveMini("Pausado", Fmt.dur(a.pausedSec), Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActiveMini("Viagens", "${app.updriver.core.RideRules.completedCount(a.rides)} · ${Fmt.brl(a.revenue)}", Modifier.weight(1f))
                ActiveMini("Combustível", Fmt.brl(fuelEstimate), Modifier.weight(1f))
            }
        }

        val bd = app.updriver.core.RideRules.breakdown(a.km, a.track, a.rides)
        UpCard {
            Text("Km por etapa (GPS)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StageKm("Sem viagem", bd.livre, Modifier.weight(1f))
                StageKm("Indo buscar", bd.buscando, Modifier.weight(1f))
                StageKm("Com passageiro", bd.comPassageiro, Modifier.weight(1f))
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
                if (a.gpsAvailable) "GPS real · precisão ${a.accuracy?.let { "${Fmt.num(it.toDouble(), 0)} m" } ?: "aguardando sinal"}"
                else "GPS sem sinal — km pausados até o sinal voltar",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        UpCard {
            Text("Status do turno", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UpChip("Online", a.status == "online", { vm.setStatus("online") })
                UpChip("Em viagem", a.status == "viagem", { vm.setStatus("viagem") }, color = UpCyan)
                UpChip("Pausado", a.status == "pausado", { vm.setStatus("pausado") }, color = UpAmber)
            }
            Spacer(Modifier.height(14.dp))
            if (!a.gpsAvailable) {
                Text("GPS sem sinal neste local. Os km não acumulam até o sinal voltar; o tempo do turno continua contando.", fontSize = 12.sp, color = UpAmber)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            UpButton("Nova viagem", { showRide = true }, Modifier.weight(1f), icon = Icons.Filled.AddRoad)
            UpButton("Abastecer", { showFuel = true }, Modifier.weight(1f), icon = Icons.Filled.LocalGasStation)
        }
        UpButton(
            "Ofertas capturadas · ${offers.size}", { vm.navigate("offers") },
            Modifier.fillMaxWidth(), icon = Icons.Filled.ListAlt
        )

        if (a.rides.isNotEmpty()) {
            UpCard {
                SectionHeader("Viagens do turno")
                Spacer(Modifier.height(8.dp))
                a.rides.reversed().forEach { r ->
                    val open = app.updriver.core.RideRules.isOpen(r.status)
                    val stageKm = if (open) {
                        val (bk, ck) = app.updriver.core.RideRules.rideStageKm(a.track, r)
                        if (r.status == app.updriver.core.RideRules.BUSCANDO) " · ${Fmt.num(bk)} km indo buscar"
                        else " · ${Fmt.num(ck)} km com passageiro"
                    } else ""
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .then(if (!open) Modifier.clickable { editing = r } else Modifier)
                            .padding(vertical = 6.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${r.origin} → ${r.destination}", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    "${r.platform} · ${Fmt.timeHM(r.at)}" +
                                        (if (r.km > 0) " · ${Fmt.num(r.km)} km · ${r.minutes} min" else "") + stageKm,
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
                                    UpChip("Passageiro embarcou", false, { vm.advanceRide(r.id) }, color = UpCyan)
                                } else {
                                    UpChip("Finalizar viagem", false, { completing = r }, color = UpGreen)
                                }
                                UpChip("Cancelar", false, { cancelling = r }, color = UpRed)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Toque numa viagem encerrada para editar valor ou situação.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        UpButton("Finalizar turno", { vm.navigate("end") }, danger = true, icon = Icons.Filled.Flag)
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
        Text(Fmt.km(km), fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun RideSheet(vm: ScreenVm, onDismiss: () -> Unit) {
    var platform by remember { mutableStateOf("Uber") }
    var origin by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    UpSheet("Nova viagem", onDismiss) {
        Text(
            "A viagem começa como “indo buscar”. Quando o passageiro embarcar, avance o estado; ao chegar ao destino, finalize com o valor recebido. Se for cancelada, registre quem cancelou e a taxa recebida.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        UpSelect("Plataforma", listOf("Uber" to "Uber", "99" to "99", "inDrive" to "inDrive", "Particular" to "Particular"), platform, { platform = it })
        Spacer(Modifier.height(10.dp))
        UpField(origin, { origin = it }, "Origem", placeholder = "Av. Paulista")
        Spacer(Modifier.height(10.dp))
        UpField(destination, { destination = it }, "Destino", placeholder = "Aeroporto GRU")
        Spacer(Modifier.height(16.dp))
        UpButton("Iniciar viagem", onClick = {
            vm.startRide(platform, origin.ifBlank { "—" }, destination.ifBlank { "—" })
            onDismiss()
        }, gradient = true)
    }
}

@Composable
fun FuelSheet(vm: ScreenVm, onDismiss: () -> Unit) {
    val currentVehicle by vm.vehicle.collectAsState()
    var liters by remember { mutableStateOf("") }
    var price by remember { mutableStateOf(currentVehicle?.let { Fmt.num(it.fuelPrice, 2) } ?: "") }
    var station by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val l = liters.replace(",", ".").toDoubleOrNull()
    val p = price.replace(",", ".").toDoubleOrNull()
    val total = if (l != null && p != null && l > 0 && p > 0) l * p else null
    UpSheet("Abastecimento", onDismiss) {
        Text(
            "Cada posto cobra um preço diferente. Informe os litros e o preço praticado neste abastecimento — o total é calculado e o preço do litro do veículo é atualizado.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            UpField(liters, { liters = it }, "Litros", keyboardType = KeyboardType.Decimal, suffix = "L", modifier = Modifier.weight(1f))
            UpField(price, { price = it }, "Preço por litro", keyboardType = KeyboardType.Decimal, suffix = "R$", modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        UpField(station, { station = it }, "Posto (opcional)", placeholder = "Shell Paulista")
        if (total != null) {
            Spacer(Modifier.height(12.dp))
            Text("Total: ${Fmt.brl(total)}", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = UpGreen)
        }
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = UpRed, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        UpButton("Lançar abastecimento", onClick = {
            when {
                l == null || l <= 0 -> error = "Informe a quantidade de litros."
                p == null || p <= 0 -> error = "Informe o preço por litro deste posto."
                else -> {
                    val desc = if (station.isNotBlank()) "Abastecimento — ${station.trim()}" else "Abastecimento"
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

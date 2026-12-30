package app.updriver.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.updriver.ui.Fmt
import app.updriver.ui.Stats
import app.updriver.ui.ScreenVm
import app.updriver.ui.shareOf
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.components.AreaChart
import app.updriver.ui.components.BarChart
import app.updriver.ui.components.ChartLegend
import app.updriver.ui.components.DonutChart
import app.updriver.ui.components.GradientHero
import app.updriver.ui.components.InitialsAvatar
import app.updriver.ui.components.SectionHeader
import app.updriver.ui.components.StatCard
import app.updriver.ui.components.StatusPill
import app.updriver.ui.components.UpButton
import app.updriver.ui.components.UpCard
import app.updriver.ui.components.UpField
import app.updriver.ui.components.UpProgress
import app.updriver.ui.components.UpSelect
import app.updriver.ui.components.UpSheet
import app.updriver.ui.theme.UpAmber
import app.updriver.ui.theme.UpBlue
import app.updriver.ui.theme.UpCyan
import app.updriver.ui.theme.UpGreen
import app.updriver.ui.theme.UpInk
import app.updriver.ui.theme.UpRed
import java.time.LocalDate

@Composable
fun DashboardScreen(vm: ScreenVm) {
    val prefs by vm.prefs.collectAsState()
    val user by vm.user.collectAsState()
    val shifts by vm.shifts.collectAsState()
    val expenses by vm.expenses.collectAsState()
    val active by vm.active.collectAsState()
    val offers by vm.offers.collectAsState()
    var showStart by remember { mutableStateOf(false) }
    var detailId by remember { mutableStateOf<Long?>(null) }

    val userName = user?.name ?: ""
    val userCity = user?.city ?: ""
    val goalDaily = user?.goalDaily ?: 600.0

    val todayShifts = Stats.today(shifts)
    val todayRevenue = todayShifts.sumOf { it.revenue }
    val todayKm = todayShifts.sumOf { it.km }
    // Balanço do dia vem dos custos lançados (vinculados ou não), não só do que o turno absorveu.
    val todayExp = expenses.filter { it.date == java.time.LocalDate.now().toString() }
    val fuelManual = todayExp.filter { it.category == "combustivel" }.sumOf { it.amount }
    val veh = vm.vehicle.collectAsState().value
    val shares by vm.costShares.collectAsState()
    val fuelEst = if (veh != null) todayKm / veh.consumoKmL * veh.fuelPrice else todayKm / 12.5 * 6.29
    val todayCost = (if (fuelManual > 0) fuelManual else fuelEst) +
        todayExp.filter { it.category != "combustivel" }.sumOf { it.amount } +
        (veh?.fixedDaily(user?.daysOffPerWeek ?: 0, shares.shareOf(user?.id)) ?: 0.0) * todayShifts.size
    val week = Stats.lastDays(shifts, 7)
    val monthExp = Stats.monthExpenses(expenses, 0)
    val (revValues, revLabels) = Stats.series(shifts, 7) { it.revenue }
    val (kmValues, kmLabels) = Stats.series(shifts, 7) { it.km }
    val slices = Stats.slices(monthExp)
    val recent = Stats.ended(shifts).take(3)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InitialsAvatar(userName)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("${Fmt.greeting()}, ${userName.split(" ").firstOrNull() ?: ""}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        "${Fmt.dateFull(LocalDate.now().toString())} · $userCity",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { vm.setTheme(!prefs.themeDark) }) {
                    Icon(
                        if (prefs.themeDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        "Alternar tema", tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { vm.navigate("profile") }) {
                    Icon(Icons.Filled.Notifications, "Perfil", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (active != null) {
                val a = active!!
                GradientHero(Modifier.clickable { vm.navigate("active") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Turno em andamento", color = UpInk, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Box(
                            Modifier.clip(CircleShape).background(UpInk.copy(alpha = 0.15f)).padding(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text(app.updriver.ui.theme.statusLabel(a.status), color = UpInk, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("${Fmt.num(a.km)} km", color = UpInk, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                    Text("${Fmt.clock(a.totalSec)} · ${Fmt.rides(a.rides.size)} · ${Fmt.brl(a.revenue)}", color = UpInk.copy(alpha = 0.8f), fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(UpInk.copy(alpha = 0.16f))
                            .clickable { vm.navigate("active") }.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) { Text("Continuar turno", color = UpInk, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                }
            }

            GradientHero {
                Text("GANHOS DE HOJE", color = UpInk.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                Text(Fmt.brl(todayRevenue), color = UpInk, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(8.dp))
                UpProgress((todayRevenue / goalDaily).toFloat(), onGradient = true)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (todayRevenue >= goalDaily) "Meta diária batida — ${Fmt.brl(goalDaily)}. Não pare agora!"
                    else "Meta de ${Fmt.brl(goalDaily)} · faltam ${Fmt.brl((goalDaily - todayRevenue).coerceAtLeast(0.0))}",
                    color = UpInk.copy(alpha = 0.85f), fontSize = 12.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HeroMini("Km hoje", Fmt.num(todayKm), Modifier.weight(1f))
                    HeroMini("Custo hoje", Fmt.brl(todayCost), Modifier.weight(1f))
                    HeroMini("Lucro hoje", Fmt.brl(todayRevenue - todayCost), Modifier.weight(1f))
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Turnos (7d)", "${week.size}", "jornadas finalizadas", Icons.Filled.WorkHistory, UpGreen, Modifier.weight(1f))
                StatCard("Km (7d)", Fmt.num(week.sumOf { it.km }, 0), "rodados na semana", Icons.Filled.Route, UpCyan, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Corridas (7d)", "${week.sumOf { it.rides }}", "passageiros transportados", Icons.Filled.DirectionsCar, UpBlue, Modifier.weight(1f))
                StatCard("Lucro (7d)", Fmt.brl(week.sumOf { it.profit }), "após custos", Icons.Filled.TrendingUp, UpAmber, Modifier.weight(1f))
            }

            if (active == null && offers.isNotEmpty()) {
                UpCard {
                    SectionHeader("Ofertas sem turno", "Ver lista") { vm.navigate("offers") }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (offers.size == 1) "1 oferta capturada sem turno aberto. Abra um turno para registrá-la como viagem."
                        else "${offers.size} ofertas capturadas sem turno aberto. Abra um turno para registrá-las como viagem.",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            UpCard {
                SectionHeader("Ganhos · últimos 7 dias")
                Spacer(Modifier.height(12.dp))
                AreaChart(revValues, revLabels, color = UpGreen)
            }
            UpCard {
                SectionHeader("Km por dia")
                Spacer(Modifier.height(12.dp))
                BarChart(kmValues, kmLabels, color = UpCyan, highlight = kmValues.lastIndex)
            }
            UpCard {
                SectionHeader("Custos do mês", "Ver todos") { vm.navigate("expenses") }
                Spacer(Modifier.height(12.dp))
                if (slices.isEmpty()) {
                    Text("Nenhum custo neste mês.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DonutChart(slices, Fmt.brl(monthExp.sumOf { it.amount }), "total no mês", sizeDp = 150.dp)
                        Spacer(Modifier.width(14.dp))
                        ChartLegend(slices.take(4), Modifier.weight(1f))
                    }
                }
            }

            SectionHeader("Últimos turnos", "Ver todos") { vm.navigate("shifts") }
            if (recent.isEmpty()) {
                UpCard {
                    Text("Nenhum turno finalizado ainda.", fontWeight = FontWeight.SemiBold)
                    Text("Toque em “Iniciar turno” para começar a rastrear sua jornada.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                recent.forEach { s -> ShiftRow(s) { detailId = s.id } }
            }

            UpCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                            .background(UpGreen.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.FavoriteBorder, null, tint = UpGreen, modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Gostou do UpDriver?", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            "O app é meu trabalho solo: sem assinatura, sem publicidade e sem servidor. " +
                                "Uma doação em PIX paga as horas de manter tudo funcionando.",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                UpButton("Apoiar com PIX", onClick = { vm.navigate("about") }, gradient = true, icon = Icons.Filled.QrCode2)
            }
            Spacer(Modifier.height(76.dp))
        }

        if (active == null) {
            Box(
                Modifier.align(Alignment.BottomEnd).padding(16.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(app.updriver.ui.theme.UpGradient))
                    .clickable { showStart = true }
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PlayArrow, null, tint = UpInk, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Iniciar turno", color = UpInk, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }

    if (showStart) {
        StartShiftSheet(vm) { showStart = false }
    }
    detailId?.let { id ->
        ShiftDetailSheet(vm, id) { detailId = null }
    }
}

@Composable
private fun HeroMini(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(UpInk.copy(alpha = 0.14f)).padding(10.dp)
    ) {
        Text(label, color = UpInk.copy(alpha = 0.75f), fontSize = 10.sp)
        Text(value, color = UpInk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
fun StartShiftSheet(vm: ScreenVm, onDismiss: () -> Unit) {
    val vehicles by vm.vehicles.collectAsState()
    val vehicle by vm.vehicle.collectAsState()
    var odo by remember(vehicle?.id) { mutableStateOf(Fmt.num(vehicle?.odometer ?: 0.0, 0)) }
    var pendingOdo by remember { mutableStateOf<Double?>(null) }
    val permission = if (LocalInspectionMode.current) null else rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            vm.startShift(pendingOdo)
            onDismiss()
        } else {
            vm.toast("Sem permissão de localização o turno não registra km. Conceda para iniciar.")
        }
    }
    UpSheet("Iniciar turno", onDismiss) {
        if (vehicles.isEmpty()) {
            Text(
                "Você ainda não tem um veículo cadastrado. Cadastre o carro para registrar km, custos e odômetro do turno.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            UpButton("Cadastrar veículo", onClick = {
                onDismiss()
                vm.navigate("vehicle")
            }, gradient = true, icon = Icons.Filled.DirectionsCar)
            return@UpSheet
        }
        Text(
            "O app registra sua rota por GPS e acumula os km automaticamente. Sem sinal de GPS, os km pausam até o sinal voltar.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        if (vehicles.size > 1) {
            UpSelect(
                "Veículo do turno",
                vehicles.map { it.id.toString() to "${it.model} · ${it.plate}" },
                (vehicle?.id ?: vehicles.first().id).toString(),
                { vm.selectVehicle(it.toLong()) }
            )
            Spacer(Modifier.height(14.dp))
        }
        UpField(odo, { odo = it }, "Odômetro inicial", keyboardType = KeyboardType.Decimal, suffix = "km")
        Spacer(Modifier.height(14.dp))
        Spacer(Modifier.height(18.dp))
        UpButton(
            "Começar a rastrear",
            onClick = {
                val odoVal = odo.replace(",", ".").toDoubleOrNull()
                if (vm.hasLocationPermission()) {
                    vm.startShift(odoVal)
                    onDismiss()
                } else {
                    pendingOdo = odoVal
                    permission?.launch(android.Manifest.permission.ACCESS_FINE_LOCATION)
                }
            },
            gradient = true,
            icon = Icons.Filled.PlayArrow
        )
    }
}

@Preview(name = "Painel (sem turno)", showBackground = true, heightDp = 1500)
@Composable
private fun DashboardPreview() = PreviewFrame { DashboardScreen(PreviewVm(withActive = false)) }

@Preview(name = "Painel (turno aberto)", showBackground = true, heightDp = 1500)
@Composable
private fun DashboardActivePreview() = PreviewFrame { DashboardScreen(PreviewVm()) }

@Preview(name = "Sheet: iniciar turno", showBackground = true, heightDp = 800)
@Composable
private fun StartShiftSheetPreview() = PreviewFrame { StartShiftSheet(PreviewVm(withActive = false)) {} }

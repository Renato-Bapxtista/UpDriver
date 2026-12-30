package app.updriver.ui.screens
import app.updriver.R
import androidx.compose.ui.res.stringResource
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
import androidx.compose.ui.platform.LocalContext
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
import app.updriver.ui.kmText
import app.updriver.ui.ridesText
import app.updriver.ui.greetingText
import app.updriver.ui.Stats
import app.updriver.ui.ScreenVm
import app.updriver.ui.shareOf
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.components.AreaChart
import app.updriver.ui.components.BarChart
import app.updriver.ui.components.DonutWithLegend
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
    val (revValues, revLabels) = Stats.series(stringResource(R.string.chart_today), shifts, 7) { it.revenue }
    val (kmValues, kmLabels) = Stats.series(stringResource(R.string.chart_today), shifts, 7) { it.km }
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
                    Text(stringResource(R.string.dash_hello, greetingText(), userName.split(" ").firstOrNull() ?: ""), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        stringResource(R.string.fmt_pair, Fmt.dateFull(LocalDate.now().toString()), userCity),
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { vm.setTheme(!prefs.themeDark) }) {
                    Icon(
                        if (prefs.themeDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        stringResource(R.string.dash_theme_toggle), tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { vm.navigate("profile") }) {
                    Icon(Icons.Filled.Notifications, stringResource(R.string.nav_profile), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (active != null) {
                val a = active!!
                GradientHero(Modifier.clickable { vm.navigate("active") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.dash_active_title), color = UpInk, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Box(
                            Modifier.clip(CircleShape).background(UpInk.copy(alpha = 0.15f)).padding(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text(app.updriver.ui.theme.statusLabel(a.status), color = UpInk, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(kmText(a.km), color = UpInk, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                    Text(stringResource(R.string.fmt_triple, Fmt.clock(a.totalSec), ridesText(a.rides.size), Fmt.brl(a.revenue)), color = UpInk.copy(alpha = 0.8f), fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(UpInk.copy(alpha = 0.16f))
                            .clickable { vm.navigate("active") }.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(stringResource(R.string.dash_active_continue), color = UpInk, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                }
            }

            GradientHero {
                Text(stringResource(R.string.dash_earnings_today), color = UpInk.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                Text(Fmt.brl(todayRevenue), color = UpInk, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(8.dp))
                UpProgress((todayRevenue / goalDaily).toFloat(), onGradient = true)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (todayRevenue >= goalDaily) stringResource(R.string.dash_goal_hit, Fmt.brl(goalDaily))
                    else stringResource(R.string.dash_goal_missing, Fmt.brl(goalDaily), Fmt.brl((goalDaily - todayRevenue).coerceAtLeast(0.0))),
                    color = UpInk.copy(alpha = 0.85f), fontSize = 12.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HeroMini(stringResource(R.string.dash_km_today), Fmt.num(todayKm), Modifier.weight(1f))
                    HeroMini(stringResource(R.string.dash_cost_today), Fmt.brl(todayCost), Modifier.weight(1f))
                    HeroMini(stringResource(R.string.dash_profit_today), Fmt.brl(todayRevenue - todayCost), Modifier.weight(1f))
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(stringResource(R.string.dash_shifts_week), week.size.toString(), stringResource(R.string.dash_shifts_week_sub), Icons.Filled.WorkHistory, UpGreen, Modifier.weight(1f))
                StatCard(stringResource(R.string.dash_km_week), Fmt.num(week.sumOf { it.km }, 0), stringResource(R.string.dash_km_week_sub), Icons.Filled.Route, UpCyan, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(stringResource(R.string.dash_rides_week), week.sumOf { it.rides }.toString(), stringResource(R.string.dash_rides_week_sub), Icons.Filled.DirectionsCar, UpBlue, Modifier.weight(1f))
                StatCard(stringResource(R.string.dash_profit_week), Fmt.brl(week.sumOf { it.profit }), stringResource(R.string.dash_profit_week_sub), Icons.Filled.TrendingUp, UpAmber, Modifier.weight(1f))
            }

            if (active == null && offers.isNotEmpty()) {
                UpCard {
                    SectionHeader(stringResource(R.string.dash_offers_title), stringResource(R.string.common_view_list)) { vm.navigate("offers") }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (offers.size == 1) stringResource(R.string.dash_offers_one)
                        else stringResource(R.string.dash_offers_many, offers.size),
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            UpCard {
                SectionHeader(stringResource(R.string.dash_chart_earnings))
                Spacer(Modifier.height(12.dp))
                AreaChart(revValues, revLabels, color = UpGreen)
            }
            UpCard {
                SectionHeader(stringResource(R.string.dash_chart_km))
                Spacer(Modifier.height(12.dp))
                BarChart(kmValues, kmLabels, color = UpCyan, highlight = kmValues.lastIndex)
            }
            UpCard {
                SectionHeader(stringResource(R.string.dash_month_costs), stringResource(R.string.common_view_all)) { vm.navigate("expenses") }
                Spacer(Modifier.height(12.dp))
                if (slices.isEmpty()) {
                    Text(stringResource(R.string.dash_no_costs), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                } else {
                    DonutWithLegend(
                        slices, Fmt.brl(monthExp.sumOf { it.amount }), stringResource(R.string.dash_month_total),
                        slices.take(4), sizeDp = 150.dp
                    )
                }
            }

            SectionHeader(stringResource(R.string.dash_recent_shifts), stringResource(R.string.common_view_all)) { vm.navigate("shifts") }
            if (recent.isEmpty()) {
                UpCard {
                    Text(stringResource(R.string.dash_no_shifts_title), fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.dash_no_shifts_sub), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        Text(stringResource(R.string.dash_support_title), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            stringResource(R.string.dash_support_body),
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                UpButton(stringResource(R.string.dash_support_cta), onClick = { vm.navigate("about") }, gradient = true, icon = Icons.Filled.QrCode2)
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
                    Text(stringResource(R.string.dash_start), color = UpInk, fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
    val ctx = LocalContext.current
    val vehicles by vm.vehicles.collectAsState()
    val vehicle by vm.vehicle.collectAsState()
    var odo by remember(vehicle?.id) { mutableStateOf(Fmt.num(vehicle?.odometer ?: 0.0, 0)) }
    var pendingOdo by remember { mutableStateOf<Double?>(null) }
    val permission = if (LocalInspectionMode.current) null else rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            vm.startShift(pendingOdo)
            onDismiss()
        } else {
            vm.toast(ctx.getString(R.string.start_no_permission))
        }
    }
    UpSheet(stringResource(R.string.dash_start), onDismiss) {
        if (vehicles.isEmpty()) {
            Text(
                stringResource(R.string.start_no_vehicle),
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            UpButton(stringResource(R.string.start_register_vehicle), onClick = {
                onDismiss()
                vm.navigate("vehicle")
            }, gradient = true, icon = Icons.Filled.DirectionsCar)
            return@UpSheet
        }
        Text(
            stringResource(R.string.start_gps_note),
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        if (vehicles.size > 1) {
            UpSelect(
                stringResource(R.string.start_vehicle_pick),
                vehicles.map { it.id.toString() to stringResource(R.string.fmt_pair, it.model, it.plate) },
                (vehicle?.id ?: vehicles.first().id).toString(),
                { vm.selectVehicle(it.toLong()) }
            )
            Spacer(Modifier.height(14.dp))
        }
        UpField(odo, { odo = it }, stringResource(R.string.start_odometer), keyboardType = KeyboardType.Decimal, suffix = "km")
        Spacer(Modifier.height(14.dp))
        Spacer(Modifier.height(18.dp))
        UpButton(
            stringResource(R.string.start_begin),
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

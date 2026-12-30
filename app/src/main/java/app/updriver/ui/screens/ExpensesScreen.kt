package app.updriver.ui.screens
import app.updriver.R
import androidx.compose.ui.res.stringResource
import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.updriver.data.Expense
import app.updriver.ui.Fmt
import app.updriver.ui.Stats
import app.updriver.ui.ScreenVm
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.components.CategoryBadge
import app.updriver.ui.components.DonutWithLegend
import app.updriver.ui.components.ConfirmDialog
import app.updriver.ui.components.DonutChart
import app.updriver.ui.components.EmptyState
import app.updriver.ui.components.GradientHero
import app.updriver.ui.components.SectionHeader
import app.updriver.ui.components.UpButton
import app.updriver.ui.components.UpCard
import app.updriver.ui.components.UpChip
import app.updriver.ui.components.UpField
import app.updriver.ui.components.UpSelect
import app.updriver.ui.components.UpSheet
import app.updriver.ui.components.catIcon
import app.updriver.ui.theme.CATEGORIES
import app.updriver.ui.theme.UpGreen
import app.updriver.ui.theme.UpInk
import app.updriver.ui.theme.UpRed
import app.updriver.ui.theme.catColor
import app.updriver.ui.theme.catLabel
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun ExpensesScreen(vm: ScreenVm) {
    val expenses by vm.expenses.collectAsState()
    val prefs by vm.prefs.collectAsState()
    val active by vm.active.collectAsState()
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Expense?>(null) }
    var creating by remember { mutableStateOf(false) }

    val monthExp = Stats.monthExpenses(expenses, prefs.expMonthOffset)
    val q = query.trim().lowercase()
    val filtered = monthExp
        .filter { prefs.expCategory == "todas" || it.category == prefs.expCategory }
        .filter { q.isEmpty() || it.description.lowercase().contains(q) || catLabel(it.category).lowercase().contains(q) || it.date.contains(q) }
        .sortedWith(compareByDescending<Expense> { it.date }.thenByDescending { it.id })
    val total = monthExp.sumOf { it.amount }
    val slices = Stats.slices(monthExp)
    val ym = YearMonth.now().plusMonths(prefs.expMonthOffset.toLong())
    val daysElapsed = if (prefs.expMonthOffset == 0) LocalDate.now().dayOfMonth else ym.lengthOfMonth()

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.nav_expenses), fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { vm.setExpMonth(prefs.expMonthOffset - 1) }) { Icon(Icons.Filled.ChevronLeft, stringResource(R.string.exp_prev_month)) }
                Text(Fmt.monthLabel(prefs.expMonthOffset), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                IconButton(
                    onClick = { vm.setExpMonth(prefs.expMonthOffset + 1) },
                    enabled = prefs.expMonthOffset < 0
                ) { Icon(Icons.Filled.ChevronRight, stringResource(R.string.exp_next_month)) }
            }

            GradientHero {
                Text(stringResource(R.string.exp_total_month), color = UpInk.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(4.dp))
                Text(Fmt.brl(total), color = UpInk, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpMini(stringResource(R.string.exp_entries), monthExp.size.toString(), Modifier.weight(1f))
                    ExpMini(stringResource(R.string.exp_avg_per_day), Fmt.brl(total / daysElapsed.coerceAtLeast(1)), Modifier.weight(1f))
                }
            }

            UpField(query, { query = it }, stringResource(R.string.exp_search), leadingIcon = Icons.Filled.Search)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UpChip(stringResource(R.string.exp_filter_all), prefs.expCategory == "todas", { vm.setExpCategory("todas") })
                CATEGORIES.forEach { c ->
                    UpChip(catLabel(c), prefs.expCategory == c, { vm.setExpCategory(c) }, color = catColor(c))
                }
            }

            if (slices.isNotEmpty()) {
                UpCard {
                    SectionHeader(stringResource(R.string.exp_by_category))
                    Spacer(Modifier.height(10.dp))
                    DonutWithLegend(slices, Fmt.brl(total), stringResource(R.string.exp_in_month), sizeDp = 140.dp) { i ->
                        vm.setExpCategory(slices[i].category)
                    }
                }
            }

            SectionHeader(stringResource(if (filtered.size == 1) R.string.exp_one else R.string.exp_many, filtered.size))
            if (filtered.isEmpty()) {
                EmptyState(Icons.Filled.ReceiptLong, stringResource(R.string.exp_empty_title), stringResource(R.string.exp_empty_sub))
            } else {
                filtered.forEach { e -> ExpenseRow(e) { editing = e } }
            }
            Spacer(Modifier.height(80.dp))
        }

        Box(
            Modifier.align(Alignment.BottomEnd).padding(16.dp).size(56.dp).clip(CircleShape)
                .background(androidx.compose.ui.graphics.Brush.linearGradient(app.updriver.ui.theme.UpGradient))
                .clickable { creating = true },
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.Add, stringResource(R.string.exp_new), tint = UpInk) }
    }

    if (creating) {
        ExpenseSheet(vm, null, active != null) { creating = false }
    }
    editing?.let { e ->
        ExpenseSheet(vm, e, active != null) { editing = null }
    }
}

@Composable
private fun ExpMini(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(UpInk.copy(alpha = 0.14f)).padding(10.dp)) {
        Text(label, color = UpInk.copy(alpha = 0.75f), fontSize = 10.sp)
        Text(value, color = UpInk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun ExpenseRow(e: Expense, onClick: () -> Unit) {
    val c = catColor(e.category)
    UpCard(Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(c.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(catIcon(e.category), null, tint = c, modifier = Modifier.size(19.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(e.description, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryBadge(e.category)
                    Spacer(Modifier.width(8.dp))
                    Text(Fmt.dateShort(e.date), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (e.liters != null && e.pricePerLiter != null) {
                    Spacer(Modifier.height(3.dp))
                    val tail = if (e.station.isNotBlank()) stringResource(R.string.fmt_tail, e.station) else ""
                    Text(
                        stringResource(R.string.exp_liters_line, Fmt.num(e.liters), Fmt.brl(e.pricePerLiter), tail),
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(Fmt.brl(e.amount), fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

@Composable
fun ExpenseSheet(vm: ScreenVm, existing: Expense?, hasActive: Boolean, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val context = LocalContext.current
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var amount by remember { mutableStateOf(existing?.let { Fmt.num(it.amount, 2) } ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "combustivel") }
    var date by remember { mutableStateOf(existing?.date ?: LocalDate.now().toString()) }
    var liters by remember { mutableStateOf(existing?.liters?.let { Fmt.num(it) } ?: "") }
    var price by remember { mutableStateOf(existing?.pricePerLiter?.let { Fmt.num(it, 2) } ?: "") }
    var station by remember { mutableStateOf(existing?.station ?: "") }
    var linkShift by remember { mutableStateOf(true) }
    var parcelado by remember { mutableStateOf(false) }
    var parcelas by remember { mutableStateOf("2") }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val l = liters.replace(",", ".").toDoubleOrNull()
    val p = price.replace(",", ".").toDoubleOrNull()
    androidx.compose.runtime.LaunchedEffect(liters, price, category) {
        if (category == "combustivel" && l != null && p != null && l > 0 && p > 0) {
            amount = Fmt.num(l * p, 2)
        }
    }

    UpSheet(if (existing == null) stringResource(R.string.exp_new) else stringResource(R.string.exp_edit), onDismiss) {
        UpField(desc, { desc = it }, stringResource(R.string.exp_description), placeholder = stringResource(R.string.exp_description_hint))
        Spacer(Modifier.height(10.dp))
        UpField(amount, { amount = it }, if (parcelado) stringResource(R.string.exp_amount_total) else stringResource(R.string.exp_amount), keyboardType = KeyboardType.Decimal, suffix = "R$")
        if (existing == null && category != "combustivel") {
            Spacer(Modifier.height(10.dp))
            UpChip(stringResource(R.string.exp_installments), parcelado, { parcelado = !parcelado })
            if (parcelado) {
                Spacer(Modifier.height(10.dp))
                UpField(parcelas, { parcelas = it }, stringResource(R.string.exp_installment_count), keyboardType = KeyboardType.Number)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.exp_installment_note),
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        UpSelect(stringResource(R.string.exp_category), CATEGORIES.map { it to catLabel(it) }, category, {
            category = it
            if (it == "combustivel") parcelado = false
        })
        if (category == "combustivel") {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                UpField(liters, { liters = it }, stringResource(R.string.fuel_liters), keyboardType = KeyboardType.Decimal, suffix = stringResource(R.string.suffix_liters), modifier = Modifier.weight(1f))
                UpField(price, { price = it }, stringResource(R.string.fuel_price_per_liter), keyboardType = KeyboardType.Decimal, suffix = stringResource(R.string.suffix_brl), modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            UpField(station, { station = it }, stringResource(R.string.fuel_station), placeholder = stringResource(R.string.fuel_station_hint))
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.exp_fuel_auto_note),
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                .clickable {
                    val d = runCatching { LocalDate.parse(date) }.getOrDefault(LocalDate.now())
                    DatePickerDialog(context, { _, y, m, dd -> date = LocalDate.of(y, m + 1, dd).toString() }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Event, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(stringResource(R.string.exp_date), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(Fmt.dateBR(date), fontSize = 15.sp)
            }
        }
        if (existing == null && hasActive && !parcelado) {
            Spacer(Modifier.height(10.dp))
            UpChip(
                if (linkShift) stringResource(R.string.exp_link_on) else stringResource(R.string.exp_link_off),
                linkShift, { linkShift = !linkShift }, color = UpGreen
            )
        }
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = UpRed, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        UpButton(if (existing == null) stringResource(R.string.exp_add) else stringResource(R.string.exp_save), onClick = {
            val v = amount.replace(",", ".").toDoubleOrNull()
            val validDate = runCatching { LocalDate.parse(date) }.isSuccess
            val n = parcelas.trim().toIntOrNull()
            when {
                desc.isBlank() -> error = ctx.getString(R.string.exp_err_description)
                v == null || v <= 0 -> error = ctx.getString(R.string.common_err_value)
                !validDate -> error = ctx.getString(R.string.exp_err_date)
                parcelado && (n == null || n < 2 || n > 60) -> error = ctx.getString(R.string.exp_err_installments)
                else -> {
                    val fuel = category == "combustivel"
                    val fl = if (fuel) l else null
                    val fp = if (fuel) p else null
                    val fs = if (fuel) station.trim() else ""
                    if (existing == null) {
                        vm.addExpense(
                            date, category, desc.trim(), v,
                            if (linkShift && !parcelado) vm.active.value?.shiftId else null,
                            fl, fp, fs, if (parcelado) n ?: 1 else 1
                        )
                    } else {
                        vm.updateExpense(
                            existing.copy(
                                description = desc.trim(), amount = v, category = category, date = date,
                                liters = fl, pricePerLiter = fp, station = fs
                            )
                        )
                    }
                    onDismiss()
                }
            }
        }, gradient = true)
        if (existing != null) {
            Spacer(Modifier.height(10.dp))
            UpButton(stringResource(R.string.exp_delete), { confirmDelete = true }, danger = true, icon = Icons.Filled.Delete)
        }
    }

    if (confirmDelete && existing != null) {
        ConfirmDialog(
            stringResource(R.string.exp_delete_title),
            stringResource(R.string.exp_delete_body, existing.description, Fmt.brl(existing.amount)),
            stringResource(R.string.common_delete),
            onConfirm = { confirmDelete = false; vm.deleteExpense(existing.id); onDismiss() },
            onDismiss = { confirmDelete = false },
            danger = true
        )
    }
}

@Preview(name = "Custos", showBackground = true, heightDp = 1400)
@Composable
private fun ExpensesPreview() = PreviewFrame { ExpensesScreen(PreviewVm()) }

@Preview(name = "Sheet: custo", showBackground = true, heightDp = 1000)
@Composable
private fun ExpenseSheetPreview() = PreviewFrame { ExpenseSheet(PreviewVm(), null, true) {} }

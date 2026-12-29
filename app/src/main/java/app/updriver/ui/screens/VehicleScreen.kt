package app.updriver.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.updriver.data.Maintenance
import app.updriver.data.Vehicle
import app.updriver.ui.Fmt
import app.updriver.ui.ScreenVm
import app.updriver.ui.shareOf
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.preview.PreviewData
import app.updriver.ui.components.GradientHero
import app.updriver.ui.components.SectionHeader
import app.updriver.ui.components.StatCard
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
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun VehicleScreen(vm: ScreenVm) {
    val vehicles by vm.vehicles.collectAsState()
    val vehicle by vm.vehicle.collectAsState()
    val maintenance by vm.maintenance.collectAsState()
    val drivers by vm.drivers.collectAsState()
    val user by vm.user.collectAsState()
    var showEdit by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    var showSplit by remember { mutableStateOf(false) }
    val shares by vm.costShares.collectAsState()

    val v = vehicle
    // Só quem criou o veículo (proprietário) compartilha e define a divisão do custo fixo.
    val isOwner = v != null && v.ownerUserId == user?.id

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Veículo", fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.weight(1f))
            if (v != null) {
                IconButton(onClick = { showEdit = true }) { Icon(Icons.Filled.Edit, "Editar veículo", tint = MaterialTheme.colorScheme.primary) }
            }
        }

        if (v == null) {
            UpCard {
                Text("Nenhum veículo cadastrado.", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Cadastre o carro para registrar km, custos de combustível e manutenções. O veículo pode ser compartilhado com outras contas deste aparelho.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            UpButton("Adicionar veículo", { showCreate = true }, gradient = true, icon = Icons.Filled.Add)
            Spacer(Modifier.height(20.dp))
        } else {
            if (vehicles.size > 1) {
                UpSelect(
                    "Veículo selecionado",
                    vehicles.map { it.id.toString() to "${it.model} · ${it.plate}" },
                    v.id.toString(),
                    { vm.selectVehicle(it.toLong()) }
                )
            }

            val costPerKm = v.fuelPrice / v.consumoKmL
            val pending = maintenance.filter { !it.done }
            val overdue = pending.count { m ->
                (m.dueKm != null && v.odometer >= m.dueKm) ||
                    (m.dueDate != null && runCatching { LocalDate.parse(m.dueDate) }.getOrNull()?.let { !it.isAfter(LocalDate.now()) } == true)
            }

            GradientHero {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(UpInk.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.DirectionsCar, null, tint = UpInk) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${v.model} · ${v.year}", color = UpInk, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        Text(v.fuelType, color = UpInk.copy(alpha = 0.8f), fontSize = 12.sp)
                    }
                    Box(
                        Modifier.clip(RoundedCornerShape(8.dp)).background(UpInk.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 6.dp)
                    ) { Text(v.plate, color = UpInk, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.sp) }
                }
                Spacer(Modifier.height(14.dp))
                Text("ODÔMETRO", color = UpInk.copy(alpha = 0.75f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("${Fmt.num(v.odometer, 0)} km", color = UpInk, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            }

            if (overdue > 0) {
                UpCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Build, null, tint = UpRed, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("$overdue ${if (overdue == 1) "manutenção vencida" else "manutenções vencidas"}", color = UpRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Revise os itens abaixo para não rodar com o veículo irregular.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Consumo", "${Fmt.num(v.consumoKmL)} km/l", "média informada", Icons.Filled.Speed, UpGreen, Modifier.weight(1f))
                StatCard("Combustível", Fmt.brl(v.fuelPrice), "preço por litro", Icons.Filled.LocalGasStation, UpAmber, Modifier.weight(1f))
            }
            UpCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Custo estimado por km", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("Somente combustível · ${Fmt.num(v.consumoKmL)} km/l a ${Fmt.brl(v.fuelPrice)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Fmt.brl(costPerKm), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = UpCyan)
                }
            }
            UpCard {
                SectionHeader("Custos fixos do veículo")
                Spacer(Modifier.height(8.dp))
                FixedCostRow("Seguro", v.insuranceMonthly, "por mês")
                Spacer(Modifier.height(6.dp))
                FixedCostRow("Financiamento", v.financingMonthly, "por mês")
                Spacer(Modifier.height(6.dp))
                FixedCostRow("Documentação (IPVA/licenciamento)", v.docsYearly, "por ano")
                Spacer(Modifier.height(6.dp))
                FixedCostRow("Outros", v.otherMonthly, "por mês")
                Spacer(Modifier.height(10.dp))
                val share = shares.shareOf(user?.id)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (share < 100) "Seu custo fixo por dia ($share%)" else "Custo fixo por dia trabalhado",
                            fontWeight = FontWeight.SemiBold, fontSize = 13.sp
                        )
                        if (share < 100) Text(
                            "Total do veículo ${Fmt.brl(v.fixedDaily(user?.daysOffPerWeek ?: 0))}",
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(Fmt.brl(v.fixedDaily(user?.daysOffPerWeek ?: 0, share)), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = UpAmber)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Entra no custo de cada turno finalizado, junto com os custos lançados. Dividido pelos dias trabalhados — configure suas folgas por semana no Perfil. " +
                        if (isOwner) "Toque em Dividir custo para definir a porcentagem de cada motorista."
                        else "A porcentagem de cada motorista é definida pelo proprietário do veículo.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SectionHeader("Motoristas com acesso") }
                if (isOwner) {
                    UpChip("Dividir custo", false, { showSplit = true }, color = UpCyan)
                    UpChip("+ Compartilhar", false, { showShare = true })
                }
            }
            UpCard {
                drivers.forEachIndexed { index, d ->
                    if (index > 0) Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(UpGreen.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.Person, null, tint = UpGreen, modifier = Modifier.size(18.dp)) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(
                                (if (d.id == v.ownerUserId) "Proprietário" else "Compartilhado") +
                                    " · ${shares.shareOf(d.id)}% do custo fixo · ${d.email}",
                                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isOwner && d.id != v.ownerUserId) {
                            IconButton(onClick = { vm.unshareVehicle(d.id) }) {
                                Icon(Icons.Filled.Delete, "Remover acesso", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "O odômetro e as manutenções são do veículo: todos os motoristas vinculados veem os mesmos valores. " +
                        if (isOwner) "Somente você, como proprietário, compartilha o carro e define a porcentagem do custo fixo de cada um."
                        else "Só o proprietário compartilha o veículo e define a porcentagem do custo fixo de cada motorista.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SectionHeader("Manutenções") }
                UpChip("+ Nova", false, { showAdd = true })
            }
            if (maintenance.isEmpty()) {
                UpCard { Text("Nenhuma manutenção cadastrada.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp) }
            }
            maintenance.forEach { m -> MaintenanceRow(vm, m, v.odometer) }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showEdit && v != null) VehicleFormSheet(vm, v) { showEdit = false }
    if (showCreate) VehicleFormSheet(vm, null) { showCreate = false }
    if (showAdd) MaintenanceSheet(vm) { showAdd = false }
    if (showShare) ShareVehicleSheet(vm) { showShare = false }
    if (showSplit) CostShareSheet(vm) { showSplit = false }
}

@Composable
private fun MaintenanceRow(vm: ScreenVm, m: Maintenance, odometer: Double) {
    val today = LocalDate.now()
    val dueDate = m.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val kmLeft = m.dueKm?.let { it - odometer }
    val daysLeft = dueDate?.let { ChronoUnit.DAYS.between(today, it) }
    val overdue = !m.done && ((kmLeft != null && kmLeft <= 0) || (daysLeft != null && daysLeft <= 0))
    val soon = !m.done && !overdue && ((kmLeft != null && kmLeft < 500) || (daysLeft != null && daysLeft < 15))
    val statusText = when {
        m.done -> "Concluído"
        overdue -> "Vencido"
        soon -> "Próximo"
        else -> "Em dia"
    }
    val statusColor = when {
        m.done -> UpGreen
        overdue -> UpRed
        soon -> UpAmber
        else -> UpCyan
    }
    val detail = when {
        m.dueKm != null -> "aos ${Fmt.num(m.dueKm, 0)} km · ${if (kmLeft!! >= 0) "faltam ${Fmt.num(kmLeft, 0)} km" else "passou ${Fmt.num(-kmLeft, 0)} km"}"
        dueDate != null -> "em ${Fmt.dateFull(m.dueDate!!)} · ${if (daysLeft!! >= 0) "faltam $daysLeft dias" else "passou ${-daysLeft} dias"}"
        else -> "sem prazo definido"
    }
    UpCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = m.done,
                onCheckedChange = { vm.toggleMaintenance(m) },
                colors = CheckboxDefaults.colors(checkedColor = UpGreen, checkmarkColor = UpInk)
            )
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Text(m.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(detail, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (m.done && m.cost > 0) Text("Custo: ${Fmt.brl(m.cost)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(
                Modifier.clip(CircleShape).background(statusColor.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 4.dp)
            ) { Text(statusText, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = statusColor) }
            IconButton(onClick = { vm.deleteMaintenance(m.id) }) {
                Icon(Icons.Filled.Delete, "Excluir", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun FixedCostRow(label: String, value: Double, period: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(
            if (value > 0) "${Fmt.brl(value)} $period" else "não informado",
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            color = if (value > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun VehicleFormSheet(vm: ScreenVm, existing: Vehicle?, onDismiss: () -> Unit) {
    var model by remember { mutableStateOf(existing?.model ?: "") }
    var year by remember { mutableStateOf((existing?.year ?: LocalDate.now().year).toString()) }
    var plate by remember { mutableStateOf(existing?.plate ?: "") }
    var fuelType by remember { mutableStateOf(existing?.fuelType ?: "Gasolina") }
    var consumo by remember { mutableStateOf(Fmt.num(existing?.consumoKmL ?: 12.5)) }
    var price by remember { mutableStateOf(Fmt.num(existing?.fuelPrice ?: 6.29, 2)) }
    var odo by remember { mutableStateOf(Fmt.num(existing?.odometer ?: 0.0, 0)) }
    var insurance by remember { mutableStateOf(existing?.insuranceMonthly?.takeIf { it > 0 }?.let { Fmt.num(it, 2) } ?: "") }
    var financing by remember { mutableStateOf(existing?.financingMonthly?.takeIf { it > 0 }?.let { Fmt.num(it, 2) } ?: "") }
    var docs by remember { mutableStateOf(existing?.docsYearly?.takeIf { it > 0 }?.let { Fmt.num(it, 2) } ?: "") }
    var other by remember { mutableStateOf(existing?.otherMonthly?.takeIf { it > 0 }?.let { Fmt.num(it, 2) } ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    // O custo fixo é decisão de quem paga por ele: só o dono edita essa parte do formulário.
    val me by vm.user.collectAsState()
    val shares by vm.costShares.collectAsState()
    val isOwner = existing == null || existing.ownerUserId == me?.id
    UpSheet(if (existing == null) "Adicionar veículo" else "Editar veículo", onDismiss) {
        UpField(model, { model = it }, "Modelo", placeholder = "Honda Civic, Onix…")
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            UpField(year, { year = it }, "Ano", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
            UpField(plate, { plate = it }, "Placa", modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        UpSelect("Combustível", listOf("Gasolina" to "Gasolina", "Etanol" to "Etanol", "Flex" to "Flex", "Diesel" to "Diesel", "GNV" to "GNV"), fuelType, { fuelType = it })
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            UpField(consumo, { consumo = it }, "Consumo", keyboardType = KeyboardType.Decimal, suffix = "km/l", modifier = Modifier.weight(1f))
            UpField(price, { price = it }, "Preço", keyboardType = KeyboardType.Decimal, suffix = "R$/l", modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        UpField(odo, { odo = it }, "Odômetro atual", keyboardType = KeyboardType.Decimal, suffix = "km")
        Spacer(Modifier.height(14.dp))
        if (isOwner) {
            Text("Custos fixos (opcional)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text("Vinculados ao veículo: entram no custo diário de cada turno.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                UpField(insurance, { insurance = it }, "Seguro", keyboardType = KeyboardType.Decimal, suffix = "R$/mês", modifier = Modifier.weight(1f))
                UpField(financing, { financing = it }, "Financiamento", keyboardType = KeyboardType.Decimal, suffix = "R$/mês", modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            UpField(docs, { docs = it }, "Documentação (IPVA + licenciamento)", keyboardType = KeyboardType.Decimal, suffix = "R$/ano")
            Spacer(Modifier.height(10.dp))
            UpField(other, { other = it }, "Outros (soma de outras despesas)", keyboardType = KeyboardType.Decimal, suffix = "R$/mês")
        } else if (existing != null) {
            val share = shares.shareOf(me?.id)
            Text(
                "Custos fixos do veículo: somente o proprietário informa e divide. " +
                    "Sua parte é $share% = ${Fmt.brl(existing.fixedDaily(me?.daysOffPerWeek ?: 0, share))} por dia.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = UpRed, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        UpButton(if (existing == null) "Adicionar veículo" else "Salvar veículo", onClick = {
            val c = consumo.replace(",", ".").toDoubleOrNull()
            val p = price.replace(",", ".").toDoubleOrNull()
            val o = odo.replace(",", ".").toDoubleOrNull()
            val y = year.toIntOrNull()
            val ins = if (isOwner) insurance.replace(",", ".").toDoubleOrNull() ?: 0.0 else existing?.insuranceMonthly ?: 0.0
            val fin = if (isOwner) financing.replace(",", ".").toDoubleOrNull() ?: 0.0 else existing?.financingMonthly ?: 0.0
            val doc = if (isOwner) docs.replace(",", ".").toDoubleOrNull() ?: 0.0 else existing?.docsYearly ?: 0.0
            val oth = if (isOwner) other.replace(",", ".").toDoubleOrNull() ?: 0.0 else existing?.otherMonthly ?: 0.0
            if (model.isBlank() || c == null || c <= 0 || p == null || p <= 0 || o == null || y == null) {
                error = "Preencha todos os campos com valores válidos."
            } else if (ins < 0 || fin < 0 || doc < 0 || oth < 0) {
                error = "Custos fixos não podem ser negativos."
            } else if (existing == null) {
                vm.addVehicle(model.trim(), y, plate.trim().uppercase(), fuelType, c, p, o, ins, fin, doc, oth)
                onDismiss()
            } else {
                vm.updateVehicle(
                    existing.copy(
                        model = model.trim(), year = y, plate = plate.trim().uppercase(),
                        fuelType = fuelType, consumoKmL = c, fuelPrice = p, odometer = o,
                        insuranceMonthly = ins, financingMonthly = fin, docsYearly = doc,
                        otherMonthly = oth
                    )
                )
                onDismiss()
            }
        }, gradient = true)
    }
}

@Composable
fun ShareVehicleSheet(vm: ScreenVm, onDismiss: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var percent by remember { mutableStateOf("50") }
    var error by remember { mutableStateOf<String?>(null) }
    UpSheet("Compartilhar veículo", onDismiss) {
        Text(
            "Só o proprietário compartilha o veículo. Informe o e-mail de outra conta cadastrada neste aparelho: o motorista vê o mesmo veículo, odômetro e manutenções e paga a parte do custo fixo que você definir aqui. Turnos e custos de cada um continuam separados.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        UpField(email, { email = it }, "E-mail do motorista", keyboardType = KeyboardType.Email)
        Spacer(Modifier.height(10.dp))
        UpField(percent, { percent = it }, "Parte do custo fixo", keyboardType = KeyboardType.Number, suffix = "%")
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = UpRed, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        UpButton("Compartilhar", onClick = {
            val p = percent.toIntOrNull()
            if (!email.contains("@")) error = "Informe um e-mail válido."
            else if (p == null || p < 0 || p > 100) error = "Informe uma porcentagem entre 0 e 100."
            else {
                vm.shareVehicle(email.trim(), p)
                onDismiss()
            }
        }, gradient = true, icon = Icons.Filled.PersonAdd)
    }
}

@Composable
fun CostShareSheet(vm: ScreenVm, onDismiss: () -> Unit) {
    val drivers by vm.drivers.collectAsState()
    val shares by vm.costShares.collectAsState()
    val vehicle by vm.vehicle.collectAsState()
    val owner = vehicle?.ownerUserId ?: 0L
    var values by remember(drivers.map { it.id }) {
        mutableStateOf(drivers.associate { d -> d.id to (shares[d.id] ?: 100).toString() })
    }
    val total = values.values.sumOf { (it.toIntOrNull() ?: 0).coerceIn(0, 100) }
    UpSheet("Dividir custo fixo", onDismiss) {
        Text(
            "Você é o proprietário: defina quanto do custo fixo do veículo (seguro, financiamento, documentação e outros) cada motorista assume. " +
                "Essa porcentagem entra no custo de cada turno e no cálculo de ganho das ofertas.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        drivers.forEachIndexed { index, d ->
            if (index > 0) Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(d.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(if (d.id == owner) "Proprietário" else "Compartilhado", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(12.dp))
                UpField(
                    values[d.id] ?: "0",
                    { values = values + (d.id to it) },
                    "Custo fixo",
                    keyboardType = KeyboardType.Number,
                    suffix = "%",
                    modifier = Modifier.widthIn(min = 104.dp, max = 176.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            if (total == 100) "Soma das partes: 100% do custo fixo distribuído."
            else "Soma das partes: $total%. O que faltar ou sobrar não é cobrado de ninguém — ajuste para fechar 100%.",
            fontSize = 12.sp, color = if (total == 100) UpGreen else UpAmber, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(16.dp))
        UpButton("Salvar divisão", onClick = {
            vm.saveCostShares(values.mapValues { (_, v) -> (v.toIntOrNull() ?: 0).coerceIn(0, 100) })
            onDismiss()
        }, gradient = true)
    }
}

@Composable
fun MaintenanceSheet(vm: ScreenVm, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("km") }
    var dueKm by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(LocalDate.now().plusDays(30).toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    UpSheet("Nova manutenção", onDismiss) {
        UpField(title, { title = it }, "Serviço", placeholder = "Troca de óleo, pastilhas…")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UpChip("Por km", mode == "km", { mode = "km" })
            UpChip("Por data", mode == "data", { mode = "data" }, color = UpCyan)
        }
        Spacer(Modifier.height(12.dp))
        if (mode == "km") {
            UpField(dueKm, { dueKm = it }, "Vencimento (odômetro)", keyboardType = KeyboardType.Decimal, suffix = "km")
        } else {
            UpField(dueDate, { dueDate = it }, "Vencimento (data)", placeholder = "AAAA-MM-DD")
        }
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = UpRed, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        UpButton("Adicionar", onClick = {
            if (title.isBlank()) {
                error = "Informe o serviço."
            } else if (mode == "km") {
                val k = dueKm.replace(",", ".").toDoubleOrNull()
                if (k == null || k <= 0) error = "Informe a km de vencimento."
                else { vm.addMaintenance(title.trim(), k, null); onDismiss() }
            } else {
                val d = runCatching { LocalDate.parse(dueDate) }.getOrNull()
                if (d == null) error = "Data inválida (use AAAA-MM-DD)."
                else { vm.addMaintenance(title.trim(), null, d.toString()); onDismiss() }
            }
        }, gradient = true, icon = Icons.Filled.Add)
    }
}

@Preview(name = "Veículo", showBackground = true, heightDp = 1600)
@Composable
private fun VehiclePreview() = PreviewFrame { VehicleScreen(PreviewVm()) }

@Preview(name = "Sheet: veículo", showBackground = true, heightDp = 1200)
@Composable
private fun VehicleFormSheetPreview() = PreviewFrame { VehicleFormSheet(PreviewVm(), PreviewData.vehicle) {} }

@Preview(name = "Sheet: dividir custo fixo", showBackground = true, heightDp = 900)
@Composable
private fun CostShareSheetPreview() = PreviewFrame { CostShareSheet(PreviewVm()) {} }

@Preview(name = "Sheet: compartilhar veículo", showBackground = true, heightDp = 800)
@Composable
private fun ShareVehicleSheetPreview() = PreviewFrame { ShareVehicleSheet(PreviewVm()) {} }

@Preview(name = "Sheet: manutenção", showBackground = true, heightDp = 800)
@Composable
private fun MaintenanceSheetPreview() = PreviewFrame { MaintenanceSheet(PreviewVm()) {} }

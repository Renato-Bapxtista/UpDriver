package app.updriver.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.updriver.core.LatLng
import app.updriver.data.Shift
import app.updriver.ui.Fmt
import app.updriver.ui.ScreenVm
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.components.ConfirmDialog
import app.updriver.ui.components.RouteMap
import app.updriver.ui.components.UpButton
import app.updriver.ui.components.UpCard
import app.updriver.ui.components.UpSheet
import app.updriver.ui.theme.UpGreen
import app.updriver.ui.theme.UpRed

@Composable
fun ShiftRow(shift: Shift, onClick: () -> Unit) {
    UpCard(Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${Fmt.dateFull(shift.date)} · ${Fmt.weekday(shift.date)}",
                    fontWeight = FontWeight.SemiBold, fontSize = 15.sp
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "${Fmt.timeHM(shift.startAt)}–${shift.endAt?.let { Fmt.timeHM(it) } ?: "…"} · ${Fmt.km(shift.km)} · ${Fmt.rides(shift.rides)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    Fmt.brl(shift.profit),
                    fontWeight = FontWeight.Bold,
                    color = if (shift.profit >= 0) UpGreen else UpRed
                )
                Text("lucro", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun ShiftDetailSheet(vm: ScreenVm, shiftId: Long, onDismiss: () -> Unit) {
    val shifts by vm.shifts.collectAsState()
    val shift = shifts.firstOrNull { it.id == shiftId }
    val points by vm.pointsFlow(shiftId).collectAsState(initial = emptyList())
    val rides by vm.ridesFlow(shiftId).collectAsState(initial = emptyList())
    val expenses by vm.expenses.collectAsState()
    val prefs by vm.prefs.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }
    var editingRide by remember { mutableStateOf<app.updriver.data.Ride?>(null) }
    var shotRide by remember { mutableStateOf<app.updriver.data.Ride?>(null) }
    if (shift == null) {
        onDismiss()
        return
    }
    val linked = expenses.filter { it.shiftId == shiftId }
    UpSheet("Turno · ${Fmt.dateShort(shift.date)}", onDismiss) {
        Text(
            "${Fmt.dateFull(shift.date)} · ${Fmt.timeHM(shift.startAt)} às ${shift.endAt?.let { Fmt.timeHM(it) } ?: "agora"}",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DetailStat("Km rodados", Fmt.km(shift.km), Modifier.weight(1f))
            DetailStat("Duração", Fmt.dur(shift.totalSec), Modifier.weight(1f))
            DetailStat("Corridas", "${shift.rides}", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DetailStat("Faturamento", Fmt.brl(shift.revenue), Modifier.weight(1f))
            DetailStat("Combustível", Fmt.brl(shift.fuelCost), Modifier.weight(1f))
            DetailStat("Outros", Fmt.brl(shift.otherCost), Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DetailStat("Lucro", Fmt.brl(shift.profit), Modifier.weight(1f), if (shift.profit >= 0) UpGreen else UpRed)
            DetailStat("R$/km", Fmt.brl(shift.revenuePerKm), Modifier.weight(1f))
            DetailStat("Custo/km", Fmt.brl(shift.costPerKm), Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        val bd = app.updriver.core.RideRules.breakdown(shift.km, points, rides)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DetailStat("Km sem viagem", Fmt.km(bd.livre), Modifier.weight(1f))
            DetailStat("Km indo buscar", Fmt.km(bd.buscando), Modifier.weight(1f))
            DetailStat("Km c/ passageiro", Fmt.km(bd.comPassageiro), Modifier.weight(1f))
        }
        if (shift.odoStart != null || shift.odoEnd != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Odômetro: ${shift.odoStart?.let { Fmt.num(it, 0) } ?: "—"} → ${shift.odoEnd?.let { Fmt.num(it, 0) } ?: "—"}",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(14.dp))
        Text("Rota GPS", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        if (points.size >= 2) {
            RouteMap(
                points.map { LatLng(it.lat, it.lng) },
                live = false,
                dark = prefs.themeDark,
                modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp))
            )
        } else {
            Text("Sem pontos de rota registrados.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (rides.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("Viagens (${rides.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text("Toque numa viagem para editar valor ou situação.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            rides.forEach { r ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { editingRide = r }.padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${r.origin} → ${r.destination}", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text("${r.platform} · ${Fmt.num(r.km)} km · ${r.minutes} min", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Fmt.brl(r.value), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    if (remember(r.id) { app.updriver.core.OfferShots.rideFile(r.id) } != null) {
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = { shotRide = r }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Image, "Ver print da oferta", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    RideStatusBadge(r.status)
                }
            }
        }
        if (linked.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("Custos do turno", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            linked.forEach { e ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(e.description, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(Fmt.brl(e.amount), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (shift.note.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text("Observações", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(shift.note, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(18.dp))
        UpButton("Excluir turno", { confirmDelete = true }, danger = true, icon = Icons.Filled.Delete)
    }
    if (confirmDelete) {
        ConfirmDialog(
            "Excluir turno?",
            "O turno de ${Fmt.dateFull(shift.date)} e sua rota serão removidos. Você pode desfazer logo em seguida.",
            "Excluir",
            onConfirm = { confirmDelete = false; vm.deleteShift(shiftId); onDismiss() },
            onDismiss = { confirmDelete = false },
            danger = true
        )
    }
    editingRide?.let { r -> RideEditSheet(vm, r) { editingRide = null } }
    shotRide?.let { r ->
        OfferShotDialog(app.updriver.core.OfferShots.rideFile(r.id), "Print da oferta · ${Fmt.brl(r.value)}") { shotRide = null }
    }
}

// Print guardado pelo serviço de captura: mesmo diálogo para a oferta da lista e para a viagem registrada.
@Composable
fun OfferShotDialog(file: java.io.File?, title: String, onDismiss: () -> Unit) {
    val bmp by produceState<ImageBitmap?>(null, file?.absolutePath) {
        value = file?.let { f ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { android.graphics.BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull()
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
        title = { Text(title, fontSize = 15.sp) },
        text = {
            Column {
                val b = bmp
                if (b != null) {
                    androidx.compose.foundation.Image(
                        b, "Print da oferta",
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Text("Carregando print…", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Print guardado só neste aparelho · apagado automaticamente após 7 dias.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
private fun DetailStat(label: String, value: String, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color? = null) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(10.dp)
    ) {
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color ?: MaterialTheme.colorScheme.onSurface)
    }
}

@Preview(name = "Sheet: detalhe do turno", showBackground = true, heightDp = 1400)
@Composable
private fun ShiftDetailSheetPreview() = PreviewFrame { ShiftDetailSheet(PreviewVm(), 3) {} }

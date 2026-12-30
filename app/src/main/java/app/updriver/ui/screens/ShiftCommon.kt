package app.updriver.ui.screens
import app.updriver.R
import androidx.compose.ui.res.stringResource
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
import app.updriver.ui.kmText
import app.updriver.ui.timeRange
import app.updriver.ui.durText
import app.updriver.ui.ridesText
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
                    stringResource(R.string.fmt_pair, Fmt.dateFull(shift.date), Fmt.weekday(shift.date)),
                    fontWeight = FontWeight.SemiBold, fontSize = 15.sp
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    stringResource(R.string.fmt_triple, timeRange(shift.startAt, shift.endAt),
kmText(shift.km), ridesText(shift.rides)),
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
                Text(stringResource(R.string.common_profit), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    UpSheet(stringResource(R.string.shift_detail_title, Fmt.dateShort(shift.date)), onDismiss) {
        Text(
            stringResource(R.string.shift_detail_period, Fmt.dateFull(shift.date), Fmt.timeHM(shift.startAt), shift.endAt?.let { Fmt.timeHM(it) } ?: stringResource(R.string.common_now)),
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DetailStat(stringResource(R.string.shift_detail_km), kmText(shift.km), Modifier.weight(1f))
            DetailStat(stringResource(R.string.common_duration), durText(shift.totalSec), Modifier.weight(1f))
            DetailStat(stringResource(R.string.shift_detail_rides), shift.rides.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DetailStat(stringResource(R.string.shift_detail_revenue), Fmt.brl(shift.revenue), Modifier.weight(1f))
            DetailStat(stringResource(R.string.cat_combustivel), Fmt.brl(shift.fuelCost), Modifier.weight(1f))
            DetailStat(stringResource(R.string.cat_outros), Fmt.brl(shift.otherCost), Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DetailStat(stringResource(R.string.shift_detail_profit), Fmt.brl(shift.profit), Modifier.weight(1f), if (shift.profit >= 0) UpGreen else UpRed)
            DetailStat(stringResource(R.string.common_per_km), Fmt.brl(shift.revenuePerKm), Modifier.weight(1f))
            DetailStat(stringResource(R.string.shift_detail_cost_per_km), Fmt.brl(shift.costPerKm), Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        val bd = app.updriver.core.RideRules.breakdown(shift.km, points, rides)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DetailStat(stringResource(R.string.shift_detail_km_free), kmText(bd.livre), Modifier.weight(1f))
            DetailStat(stringResource(R.string.shift_detail_km_pickup), kmText(bd.buscando), Modifier.weight(1f))
            DetailStat(stringResource(R.string.shift_detail_km_with), kmText(bd.comPassageiro), Modifier.weight(1f))
        }
        if (shift.odoStart != null || shift.odoEnd != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.shift_detail_odometer, shift.odoStart?.let { Fmt.num(it, 0) } ?: "—", shift.odoEnd?.let { Fmt.num(it, 0) } ?: "—"),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.shift_detail_route), fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        if (points.size >= 2) {
            RouteMap(
                points.map { LatLng(it.lat, it.lng) },
                live = false,
                dark = prefs.themeDark,
                modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp))
            )
        } else {
            Text(stringResource(R.string.shift_detail_no_points), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (rides.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.shift_detail_rides_title, rides.size), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.shift_detail_edit_ride_hint), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            rides.forEach { r ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { editingRide = r }.padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.route_line, r.origin, r.destination), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(stringResource(R.string.act_ride_km_line, r.platform, Fmt.num(r.km), r.minutes), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Fmt.brl(r.value), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    if (remember(r.id) { app.updriver.core.OfferShots.rideFile(r.id) } != null) {
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = { shotRide = r }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Image, stringResource(R.string.shift_view_shot), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    RideStatusBadge(r.status)
                }
            }
        }
        if (linked.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.shift_detail_costs), fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
            Text(stringResource(R.string.common_notes), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(shift.note, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(18.dp))
        UpButton(stringResource(R.string.shift_detail_delete), { confirmDelete = true }, danger = true, icon = Icons.Filled.Delete)
    }
    if (confirmDelete) {
        ConfirmDialog(
            stringResource(R.string.shift_delete_title),
            stringResource(R.string.shift_delete_body, Fmt.dateFull(shift.date)),
            stringResource(R.string.common_delete),
            onConfirm = { confirmDelete = false; vm.deleteShift(shiftId); onDismiss() },
            onDismiss = { confirmDelete = false },
            danger = true
        )
    }
    editingRide?.let { r -> RideEditSheet(vm, r) { editingRide = null } }
    shotRide?.let { r ->
        OfferShotDialog(app.updriver.core.OfferShots.rideFile(r.id), stringResource(R.string.shot_title, Fmt.brl(r.value))) { shotRide = null }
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
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } },
        title = { Text(title, fontSize = 15.sp) },
        text = {
            Column {
                val b = bmp
                if (b != null) {
                    androidx.compose.foundation.Image(
                        b, stringResource(R.string.shot_description),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Text(stringResource(R.string.shot_loading), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.shot_kept_local),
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

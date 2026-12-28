package app.updriver.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.updriver.core.RideRules
import app.updriver.data.Ride
import app.updriver.ui.Fmt
import app.updriver.ui.ScreenVm
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.preview.PreviewData
import app.updriver.ui.components.ConfirmDialog
import app.updriver.ui.components.UpButton
import app.updriver.ui.components.UpChip
import app.updriver.ui.components.UpField
import app.updriver.ui.components.UpSelect
import app.updriver.ui.components.UpSheet
import app.updriver.ui.theme.UpAmber
import app.updriver.ui.theme.UpCyan
import app.updriver.ui.theme.UpGreen
import app.updriver.ui.theme.UpRed

fun rideStatusColor(status: String): Color = when (status) {
    RideRules.BUSCANDO -> UpAmber
    RideRules.EM_VIAGEM -> UpCyan
    RideRules.CONCLUIDA -> UpGreen
    else -> UpRed
}

@Composable
fun RideStatusBadge(status: String, modifier: Modifier = Modifier) {
    val c = rideStatusColor(status)
    Row(
        modifier.clip(CircleShape).background(c.copy(alpha = 0.14f)).border(1.dp, c.copy(alpha = 0.4f), CircleShape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(5.dp))
        Text(RideRules.label(status), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c)
    }
}

@Composable
fun RideCompleteSheet(vm: ScreenVm, ride: Ride, onDismiss: () -> Unit) {
    val active by vm.active.collectAsState()
    val track = active?.track ?: emptyList()
    val gpsKm = if (ride.boardedAt != null) RideRules.kmBetween(track, ride.boardedAt, null) else 0.0
    val gpsMin = ride.boardedAt?.let { ((System.currentTimeMillis() - it) / 60000).toInt() } ?: 0
    var value by remember { mutableStateOf(if (ride.value > 0) Fmt.num(ride.value, 2) else "") }
    var km by remember { mutableStateOf(if (ride.km > 0) Fmt.num(ride.km) else if (gpsKm > 0.01) Fmt.num(gpsKm) else "") }
    var minutes by remember { mutableStateOf(if (ride.minutes > 0) ride.minutes.toString() else if (gpsMin > 0) gpsMin.toString() else "") }
    var error by remember { mutableStateOf<String?>(null) }
    UpSheet("Finalizar viagem", onDismiss) {
        Text(
            "${ride.origin} → ${ride.destination} · ${ride.platform}",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        UpField(value, { value = it }, "Valor recebido", keyboardType = KeyboardType.Decimal, suffix = "R$")
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            UpField(km, { km = it }, "Km", keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f))
            UpField(minutes, { minutes = it }, "Duração (min)", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
        }
        if (ride.boardedAt != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Km e duração sugeridos pelo GPS desta etapa com passageiro. Ajuste se precisar.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = UpRed, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        UpButton("Passageiro chegou ao destino", onClick = {
            val v = value.replace(",", ".").toDoubleOrNull()
            if (v == null || v < 0) error = "Informe o valor recebido."
            else {
                vm.completeRide(ride.id, v, km.replace(",", ".").toDoubleOrNull() ?: 0.0, minutes.toIntOrNull() ?: 0)
                onDismiss()
            }
        }, gradient = true)
    }
}

@Composable
fun RideCancelSheet(vm: ScreenVm, ride: Ride, onDismiss: () -> Unit) {
    var byPassenger by remember { mutableStateOf(true) }
    var fee by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    UpSheet("Cancelar viagem", onDismiss) {
        Text("Quem cancelou a viagem?", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UpChip("Passageiro", byPassenger, { byPassenger = true }, color = UpAmber)
            UpChip("Eu (motorista)", !byPassenger, { byPassenger = false }, color = UpRed)
        }
        Spacer(Modifier.height(12.dp))
        if (byPassenger) {
            Text(
                "Quando o passageiro cancela, você recebe apenas a taxa de cancelamento. Informe o valor que caiu no app.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            UpField(fee, { fee = it }, "Taxa de cancelamento recebida", keyboardType = KeyboardType.Decimal, suffix = "R$")
        } else {
            Text(
                "Cancelamento pelo motorista não gera receita.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = UpRed, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        UpButton("Confirmar cancelamento", onClick = {
            val f = if (byPassenger) fee.replace(",", ".").toDoubleOrNull() ?: 0.0 else 0.0
            if (byPassenger && fee.isNotBlank() && f < 0) error = "Taxa inválida."
            else {
                vm.cancelRide(ride.id, byPassenger, f)
                onDismiss()
            }
        }, danger = true)
    }
}

@Composable
fun RideEditSheet(vm: ScreenVm, ride: Ride, onDismiss: () -> Unit) {
    var platform by remember { mutableStateOf(ride.platform) }
    var origin by remember { mutableStateOf(ride.origin) }
    var destination by remember { mutableStateOf(ride.destination) }
    var value by remember { mutableStateOf(Fmt.num(ride.value, 2)) }
    var km by remember { mutableStateOf(Fmt.num(ride.km)) }
    var minutes by remember { mutableStateOf(ride.minutes.toString()) }
    var status by remember { mutableStateOf(ride.status) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    UpSheet("Editar viagem", onDismiss) {
        UpSelect("Plataforma", listOf("Uber" to "Uber", "99" to "99", "inDrive" to "inDrive", "Particular" to "Particular"), platform, { platform = it })
        Spacer(Modifier.height(10.dp))
        UpField(origin, { origin = it }, "Origem")
        Spacer(Modifier.height(10.dp))
        UpField(destination, { destination = it }, "Destino")
        Spacer(Modifier.height(10.dp))
        UpField(value, { value = it }, "Valor recebido", keyboardType = KeyboardType.Decimal, suffix = "R$")
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            UpField(km, { km = it }, "Km", keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f))
            UpField(minutes, { minutes = it }, "Duração (min)", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        UpSelect("Situação", RideRules.ALL.map { it to RideRules.label(it) }, status, { status = it })
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = UpRed, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        UpButton("Salvar alterações", onClick = {
            val v = value.replace(",", ".").toDoubleOrNull()
            if (v == null || v < 0) error = "Informe um valor válido."
            else {
                vm.editRide(
                    ride.copy(
                        platform = platform, origin = origin.ifBlank { "—" }, destination = destination.ifBlank { "—" },
                        value = v, km = km.replace(",", ".").toDoubleOrNull() ?: 0.0,
                        minutes = minutes.toIntOrNull() ?: 0, status = status
                    )
                )
                onDismiss()
            }
        }, gradient = true)
        Spacer(Modifier.height(10.dp))
        UpButton("Excluir viagem", { confirmDelete = true }, danger = true, icon = Icons.Filled.Delete)
    }
    if (confirmDelete) {
        ConfirmDialog(
            "Excluir viagem?",
            "${ride.origin} → ${ride.destination} (${Fmt.brl(ride.value)}) será removida. Você pode desfazer.",
            "Excluir",
            onConfirm = { confirmDelete = false; vm.deleteRide(ride.id); onDismiss() },
            onDismiss = { confirmDelete = false },
            danger = true
        )
    }
}

@Preview(name = "Sheet: concluir viagem", showBackground = true, heightDp = 900)
@Composable
private fun RideCompleteSheetPreview() = PreviewFrame { RideCompleteSheet(PreviewVm(), PreviewData.rideLive) {} }

@Preview(name = "Sheet: cancelar viagem", showBackground = true, heightDp = 900)
@Composable
private fun RideCancelSheetPreview() = PreviewFrame { RideCancelSheet(PreviewVm(), PreviewData.rideLive) {} }

@Preview(name = "Sheet: editar viagem", showBackground = true, heightDp = 1000)
@Composable
private fun RideEditSheetPreview() = PreviewFrame { RideEditSheet(PreviewVm(), PreviewData.rideDone) {} }

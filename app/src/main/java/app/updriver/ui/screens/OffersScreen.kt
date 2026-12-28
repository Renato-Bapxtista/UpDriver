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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.updriver.core.GainRules
import app.updriver.data.Offer
import app.updriver.service.OfferCaptureService
import app.updriver.ui.Fmt
import app.updriver.ui.ScreenVm
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.components.ConfirmDialog
import app.updriver.ui.components.UpButton
import app.updriver.ui.components.UpCard
import app.updriver.ui.theme.UpAmber
import app.updriver.ui.theme.UpCyan
import app.updriver.ui.theme.UpGreen
import app.updriver.ui.theme.UpRed
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun OffersScreen(vm: ScreenVm) {
    val active by vm.active.collectAsState()
    val offers by vm.offers.collectAsState()
    val ctx = LocalContext.current
    var captureOn by remember { mutableStateOf(OfferCaptureService.isEnabled(ctx)) }
    var lastRead by remember { mutableStateOf(OfferCaptureService.lastRead) }
    LaunchedEffect(Unit) {
        while (isActive) {
            captureOn = OfferCaptureService.isEnabled(ctx)
            lastRead = OfferCaptureService.lastRead
            delay(1500)
        }
    }
    val a = active
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.navigate(if (a == null) "dashboard" else "active") }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
            }
            Column(Modifier.weight(1f)) {
                Text("Ofertas capturadas", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    if (a != null) "Turno de ${Fmt.dateShort(a.date)}" else "Sem turno aberto",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (a == null) {
            UpCard {
                Text("Nenhum turno aberto", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = UpAmber)
                Spacer(Modifier.height(8.dp))
                Text(
                    "As ofertas continuam sendo capturadas e guardadas nesta lista. Abra um turno para registrá-las como viagem feita. " +
                        "Ao encerrar um turno, as ofertas não registradas são apagadas.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!captureOn) {
            UpCard {
                Text("Leitura de tela desativada", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = UpAmber)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Ative o serviço de acessibilidade do UpDriver para capturar automaticamente as ofertas da Uber, 99 e inDrive. " +
                        "A captura é restrita a esses apps e nenhum dado sai deste aparelho.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                UpButton("Ativar nas configurações", onClick = { ctx.startActivity(OfferCaptureService.settingsIntent()) }, gradient = true)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(UpGreen))
                Spacer(Modifier.width(6.dp))
                Text("Leitura de tela ativa · só lê enquanto a oferta da plataforma está na tela", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val lr = lastRead
            if (lr != null) {
                Text(
                    "Última leitura: ${lr.platform} ${Fmt.timeHM(lr.at)} · ${lr.textCount} textos · " +
                        if (lr.recognized) "oferta reconhecida" else "oferta não reconhecida",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (offers.isEmpty()) {
            UpCard {
                Text("Nenhuma oferta capturada ainda.", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Cada oferta que aparecer na tela da plataforma entra nesta lista — inclusive as recusadas. " +
                        "Depois, registre como viagem feita com um clique.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        offers.forEach { o -> OfferCard(vm, o) }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun OfferCard(vm: ScreenVm, o: Offer) {
    var confirmDelete by remember { mutableStateOf(false) }
    var showShot by remember { mutableStateOf(false) }
    val hasShot = remember(o.id) { app.updriver.core.OfferShots.offerFile(o.id) != null }
    val basis by vm.gainBasis.collectAsState()
    val margin by vm.gainMargin.collectAsState()
    val gain = GainRules.gain(o, basis)
    val good = GainRules.accept(gain, margin)
    val signal = if (good) UpGreen else UpRed
    UpCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(o.platform, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = UpCyan)
            Spacer(Modifier.width(8.dp))
            Text(Fmt.timeHM(o.at), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (o.shiftId == 0L) {
                Spacer(Modifier.width(8.dp))
                Text("sem turno", fontSize = 11.sp, color = UpAmber)
            }
            Spacer(Modifier.weight(1f))
            if (o.rating != null) {
                Text("Nota ${Fmt.num(o.rating, 2)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (hasShot) {
                IconButton(onClick = { showShot = true }, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Filled.Image, "Ver print da oferta",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)
                    )
                }
            }
            IconButton(onClick = { confirmDelete = true }, modifier = Modifier.size(30.dp)) {
                Icon(
                    Icons.Filled.Delete, "Excluir oferta",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(Fmt.brl(o.value), fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = UpGreen)
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(signal.copy(alpha = 0.12f)).padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GainMini("R$/km", Fmt.brl(gain.perKm), Modifier.weight(1f))
            GainMini("R$/hora", Fmt.brl(gain.perHour), Modifier.weight(1f))
            GainMini("Lucro est.", Fmt.brl(gain.profit), Modifier.weight(1f), signal)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(signal))
            Spacer(Modifier.width(6.dp))
            Text(
                if (good) "Dentro da sua margem de lucro" else "Fora da sua margem de lucro",
                fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = signal
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Margem: ≥ ${Fmt.brl(margin.minPerKm)}/km e ≥ ${Fmt.brl(margin.minPerHour)}/h · " +
                "exceção ≥ ${Fmt.brl(margin.greatPerHour)}/h com ≥ ${Fmt.brl(margin.relaxPerKm)}/km",
            fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Custo estimado ${Fmt.brl(gain.cost)} · base ${Fmt.brl(basis.perKm)}/km " +
                "(combustível + fixo ÷ ${Fmt.num(basis.avgShiftKm, 0)} km médios por turno)",
            fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Text(o.origin, fontSize = 12.sp)
        Text("${o.minPickup} min · ${Fmt.num(o.kmPickup)} km até o embarque", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(o.destination, fontSize = 12.sp)
        Text("${o.minTrip} min · ${Fmt.num(o.kmTrip)} km com passageiro", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        UpButton("Registrar como viagem feita", { vm.registerOffer(o) }, gradient = true)
    }
    if (confirmDelete) {
        ConfirmDialog(
            "Excluir oferta?",
            "A oferta de ${Fmt.brl(o.value)} das ${Fmt.timeHM(o.at)} sai da lista. Se houver print dela, também é removido.",
            "Excluir",
            onConfirm = { confirmDelete = false; vm.deleteOffer(o.id) },
            onDismiss = { confirmDelete = false },
            danger = true
        )
    }
    if (showShot) {
        OfferShotDialog(app.updriver.core.OfferShots.offerFile(o.id), "Print da oferta · ${Fmt.brl(o.value)}") { showShot = false }
    }
}

@Composable
private fun GainMini(label: String, value: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Column(modifier) {
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Preview(name = "Ofertas", showBackground = true, heightDp = 1700)
@Composable
private fun OffersPreview() = PreviewFrame { OffersScreen(PreviewVm()) }

package app.updriver.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.updriver.core.Peer
import app.updriver.ui.ScreenVm
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.components.SectionHeader
import app.updriver.ui.components.UpButton
import app.updriver.ui.components.UpCard
import app.updriver.ui.components.UpField
import app.updriver.ui.components.UpSheet
import app.updriver.ui.theme.UpGreen
import app.updriver.ui.theme.UpInk
import app.updriver.ui.theme.UpRed

@Composable
fun SyncScreen(vm: ScreenVm) {
    val serverOn by vm.sync.serverOn.collectAsState()
    val peers by vm.sync.peers.collectAsState()
    val status by vm.sync.status.collectAsState()
    var addr by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var pairPeer by remember { mutableStateOf<Peer?>(null) }
    var pairCode by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        vm.sync.startDiscovery()
        onDispose { vm.sync.stopDiscovery() }
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.navigate("profile") }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = MaterialTheme.colorScheme.primary)
            }
            Text("Sincronizar aparelhos", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }

        UpCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Servidor neste aparelho", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text("Recebe alterações de outros aparelhos da mesma rede.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = serverOn,
                    onCheckedChange = { if (it) vm.sync.startServer() else vm.sync.stopServer() },
                    colors = SwitchDefaults.colors(checkedTrackColor = UpGreen, checkedThumbColor = UpInk)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text("Código de pareamento deste aparelho", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(vm.sync.pairingCode, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
            Text(
                "Quem sincronizar com este aparelho precisa informar este código. Sem ele, ninguém na rede lê ou grava seus dados.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionHeader("Aparelhos")
        UpCard {
            if (peers.isEmpty()) {
                Text(
                    "Nenhum aparelho encontrado. Ligue o servidor no outro aparelho e deixe os dois na mesma rede Wi-Fi, ou adicione o endereço manualmente.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            peers.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(p.address + if (p.paired) " · pareado" else " · sem código", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (p.paired) {
                        UpButton("Sincronizar", { vm.syncWith(p) }, Modifier.width(120.dp))
                        Spacer(Modifier.width(6.dp))
                        UpButton("Esquecer", { vm.sync.forgetPeer(p.address) }, Modifier.width(110.dp), danger = true)
                    } else {
                        UpButton("Parear", { pairPeer = p; pairCode = "" }, Modifier.width(110.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        SectionHeader("Adicionar manualmente")
        UpCard {
            Text(
                "Use quando a busca automática não encontrar o outro aparelho (redes diferentes ou emuladores). Endereço no formato ip:porta.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            UpField(addr, { addr = it }, "Endereço (ex.: 192.168.0.12:8765)")
            Spacer(Modifier.height(10.dp))
            UpField(code, { code = it }, "Código do outro aparelho")
            Spacer(Modifier.height(10.dp))
            UpField(name, { name = it }, "Nome (opcional)")
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error!!, color = UpRed, fontSize = 13.sp)
            }
            Spacer(Modifier.height(12.dp))
            UpButton("Adicionar aparelho", onClick = {
                val parts = addr.trim().split(":")
                val host = parts.getOrNull(0)?.trim() ?: ""
                val port = parts.getOrNull(1)?.trim()?.toIntOrNull()
                when {
                    host.isEmpty() || port == null -> error = "Informe endereço e porta, ex.: 192.168.0.12:8765"
                    code.trim().isEmpty() -> error = "Informe o código mostrado no outro aparelho."
                    else -> {
                        error = null
                        vm.sync.addManualPeer(host, port, code.trim(), name.trim().ifEmpty { host })
                        addr = ""; code = ""; name = ""
                    }
                }
            }, gradient = true)
        }

        if (status.isNotEmpty()) {
            Text(status, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(20.dp))
    }

    val p = pairPeer
    if (p != null) {
        UpSheet("Parear com ${p.name}", { pairPeer = null }) {
            Text("Digite o código de pareamento mostrado em ${p.name}.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            UpField(pairCode, { pairCode = it }, "Código")
            Spacer(Modifier.height(16.dp))
            UpButton("Salvar código", onClick = {
                if (pairCode.isBlank()) return@UpButton
                vm.sync.addManualPeer(p.host, p.port, pairCode.trim(), p.name)
                pairPeer = null
            }, gradient = true)
        }
    }
}

@Preview(name = "Sincronizar", showBackground = true, heightDp = 1300)
@Composable
private fun SyncPreview() = PreviewFrame { SyncScreen(PreviewVm()) }

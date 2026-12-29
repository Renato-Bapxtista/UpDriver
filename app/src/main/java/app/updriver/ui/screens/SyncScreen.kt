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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.updriver.core.Peer
import app.updriver.core.SyncManager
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
    var pairError by remember { mutableStateOf<String?>(null) }

    val clipboard = LocalClipboardManager.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // O servidor de sync só existe enquanto esta tela está no ar: ao sair da tela ou mandar o app
    // para segundo plano a porta 8765 fecha, e nada na rede consegue bater nela.
    DisposableEffect(lifecycle) {
        vm.sync.startDiscovery()
        if (vm.sync.accepting) vm.sync.startServer()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (vm.sync.accepting) vm.sync.startServer()
                Lifecycle.Event.ON_STOP -> vm.sync.stopServer()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            vm.sync.stopDiscovery()
            vm.sync.stopServer()
        }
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
                    Text("Aceitar conexões", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(
                        if (serverOn) "Servidor aberto na porta ${SyncManager.PORT} enquanto esta tela estiver ativa."
                        else "Neste aparelho o servidor fica fechado: ele só abre com a tela aberta e este item ligado.",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = vm.sync.accepting,
                    onCheckedChange = { vm.sync.setAccepting(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = UpGreen, checkedThumbColor = UpInk)
                )
            }
            Spacer(Modifier.height(12.dp))
            if (vm.sync.keyRotated) {
                Text(
                    "Seu código de pareamento ficou mais longo nesta versão. Os aparelhos já pareados precisam digitar o código novo um do outro.",
                    fontSize = 12.sp, color = UpRed
                )
                Spacer(Modifier.height(6.dp))
                UpButton("Entendi", { vm.sync.ackKeyRotation() })
                Spacer(Modifier.height(12.dp))
            }
            Text("Código de pareamento deste aparelho", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(vm.sync.pairingCode, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = {
                    clipboard.setText(AnnotatedString(vm.sync.pairingCode))
                    vm.toast("Código copiado")
                }) {
                    Icon(Icons.Filled.ContentCopy, "Copiar código", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
            Text(
                "Quem sincronizar com este aparelho precisa informar este código. Sem ele, ninguém na rede lê ou grava seus dados. Depois de 8 códigos errados o aparelho fica bloqueado por 15 minutos.",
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
                        UpButton("Sincronizar", { vm.syncWith(p) }, Modifier.widthIn(min = 96.dp, max = 136.dp), inline = true)
                        Spacer(Modifier.width(6.dp))
                        UpButton("Esquecer", { vm.sync.forgetPeer(p.address) }, Modifier.widthIn(min = 96.dp, max = 136.dp), danger = true, inline = true)
                    } else {
                        UpButton("Parear", { pairPeer = p; pairCode = ""; pairError = null }, Modifier.widthIn(min = 96.dp, max = 136.dp), inline = true)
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
                val norm = vm.sync.normalizeCode(code)
                when {
                    host.isEmpty() || port == null -> error = "Informe endereço e porta, ex.: 192.168.0.12:8765"
                    norm == null -> error = "O código tem 16 caracteres (4 grupos de 4). Confira o que aparece no outro aparelho."
                    else -> {
                        error = null
                        vm.sync.addManualPeer(host, port, norm, name.trim().ifEmpty { host })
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
            if (pairError != null) {
                Spacer(Modifier.height(8.dp))
                Text(pairError!!, color = UpRed, fontSize = 13.sp)
            }
            Spacer(Modifier.height(16.dp))
            UpButton("Salvar código", onClick = {
                val norm = vm.sync.normalizeCode(pairCode)
                if (norm == null) pairError = "O código tem 16 caracteres (4 grupos de 4)."
                else {
                    vm.sync.addManualPeer(p.host, p.port, norm, p.name)
                    pairPeer = null
                }
            }, gradient = true)
        }
    }
}

@Preview(name = "Sincronizar", showBackground = true, heightDp = 1300)
@Composable
private fun SyncPreview() = PreviewFrame { SyncScreen(PreviewVm()) }

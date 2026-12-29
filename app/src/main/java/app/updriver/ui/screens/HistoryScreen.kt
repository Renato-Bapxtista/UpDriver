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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.updriver.data.ChangeLog
import app.updriver.ui.ScreenVm
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.components.UpButton
import app.updriver.ui.components.UpCard
import app.updriver.ui.theme.UpAmber
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val STAMP = DateTimeFormatter.ofPattern("dd/MM HH:mm")

private fun stamp(at: Long): String =
    Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(STAMP)

private fun label(e: ChangeLog): String {
    val subject = when (e.tableName) {
        "expenses" -> "Custo"
        "maintenance" -> "Manutenção"
        "vehicles" -> "Veículo"
        "vehicle_drivers" -> "Acesso ao veículo"
        "shifts" -> "Turno"
        "points" -> "Ponto da rota"
        "rides" -> "Corrida"
        "users" -> "Conta"
        else -> e.tableName
    }
    val verb = when {
        e.tableName == "vehicle_drivers" -> if (e.op == "delete") "removido" else "concedido"
        e.op == "delete" -> "excluído"
        e.before == null -> "adicionado"
        else -> "atualizado"
    }
    return "$subject $verb"
}

@Composable
fun HistoryScreen(vm: ScreenVm) {
    val entries by vm.history.collectAsState()
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.navigate("profile") }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
            Text("Histórico de alterações", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Text(
            "Cada mudança fica registrada neste aparelho. Alterações recentes podem ser desfeitas; o registro também alimenta a sincronização entre aparelhos.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (entries.isEmpty()) {
            UpCard { Text("Nenhuma alteração registrada ainda.", fontSize = 13.sp) }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(entries, key = { it.id }) { e ->
                UpCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(label(e), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(2.dp))
                            Text(stamp(e.at), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        when {
                            e.undone -> Text("Desfeito", fontSize = 12.sp, color = UpAmber, fontWeight = FontWeight.SemiBold)
                            vm.canUndo(e) -> UpButton("Desfazer", { vm.undo(e.id) }, Modifier.widthIn(min = 104.dp, max = 168.dp), inline = true)
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Histórico", showBackground = true, heightDp = 1200)
@Composable
private fun HistoryPreview() = PreviewFrame { HistoryScreen(PreviewVm()) }

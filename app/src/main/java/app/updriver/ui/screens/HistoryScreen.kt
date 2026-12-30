package app.updriver.ui.screens
import app.updriver.R
import androidx.compose.ui.res.stringResource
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
import androidx.compose.ui.platform.LocalContext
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

// "Corrida adicionada", "Custo adicionado": o verbo segue o gênero de quem mudou.
private val FEMININE = setOf("rides", "users", "maintenance")

private fun labelIds(e: ChangeLog): Pair<Int, Int> {
    val subject = when (e.tableName) {
        "expenses" -> R.string.hist_subject_expense
        "maintenance" -> R.string.cat_manutencao
        "vehicles" -> R.string.nav_vehicle
        "vehicle_drivers" -> R.string.hist_subject_access
        "shifts" -> R.string.hist_subject_shift
        "points" -> R.string.hist_subject_point
        "rides" -> R.string.hist_subject_ride
        "users" -> R.string.hist_subject_user
        else -> 0
    }
    val fem = e.tableName in FEMININE
    val verb = when {
        e.tableName == "vehicle_drivers" -> if (e.op == "delete") R.string.hist_verb_revoked else R.string.hist_verb_granted
        e.op == "delete" -> if (fem) R.string.hist_verb_deleted_f else R.string.hist_verb_deleted
        e.before == null -> if (fem) R.string.hist_verb_added_f else R.string.hist_verb_added
        else -> if (fem) R.string.hist_verb_updated_f else R.string.hist_verb_updated
    }
    return subject to verb
}

@Composable
private fun label(e: ChangeLog): String {
    val (subjectId, verbId) = labelIds(e)
    val subject = if (subjectId == 0) e.tableName else stringResource(subjectId)
    return stringResource(R.string.hist_line, subject, stringResource(verbId))
}

@Composable
fun HistoryScreen(vm: ScreenVm) {
    val entries by vm.history.collectAsState()
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.navigate("profile") }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) }
            Text(stringResource(R.string.hist_title), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Text(
            stringResource(R.string.hist_body),
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (entries.isEmpty()) {
            UpCard { Text(stringResource(R.string.hist_empty), fontSize = 13.sp) }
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
                            e.undone -> Text(stringResource(R.string.hist_undone), fontSize = 12.sp, color = UpAmber, fontWeight = FontWeight.SemiBold)
                            vm.canUndo(e) -> UpButton(stringResource(R.string.common_undo), { vm.undo(e.id) }, Modifier.widthIn(min = 104.dp, max = 168.dp), inline = true)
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

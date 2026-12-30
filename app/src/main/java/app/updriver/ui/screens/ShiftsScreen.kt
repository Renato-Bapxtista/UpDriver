package app.updriver.ui.screens
import app.updriver.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.updriver.ui.Fmt
import app.updriver.ui.kmText
import app.updriver.ui.Stats
import app.updriver.ui.ScreenVm
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.components.EmptyState
import app.updriver.ui.components.SectionHeader
import app.updriver.ui.components.UpCard
import app.updriver.ui.components.UpChip
import app.updriver.ui.components.UpField
import app.updriver.ui.theme.UpGreen
import java.time.LocalDate

@Composable
fun ShiftsScreen(vm: ScreenVm) {
    val ctx = LocalContext.current
    val shifts by vm.shifts.collectAsState()
    val prefs by vm.prefs.collectAsState()
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("recentes") }
    var detailId by remember { mutableStateOf<Long?>(null) }

    val ended = Stats.ended(shifts)
    val from = when (prefs.shiftFilter) {
        "semana" -> LocalDate.now().minusDays(6).toString()
        "mes" -> LocalDate.now().withDayOfMonth(1).toString()
        else -> "0000"
    }
    val q = query.trim().lowercase()
    val filtered = ended
        .filter { it.date >= from }
        .filter { s ->
            q.isEmpty() ||
                Fmt.dateFull(s.date).lowercase().contains(q) ||
                Fmt.dateShort(s.date).lowercase().contains(q) ||
                s.date.contains(q) ||
                s.note.lowercase().contains(q) ||
                Fmt.weekday(s.date).lowercase().contains(q)
        }
        .let { list ->
            when (sort) {
                stringResource(R.string.common_profit) -> list.sortedByDescending { it.profit }
                "km" -> list.sortedByDescending { it.km }
                else -> list.sortedByDescending { it.startAt }
            }
        }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.nav_shifts), fontWeight = FontWeight.Bold, fontSize = 22.sp)
        UpField(query, { query = it }, stringResource(R.string.shifts_search), leadingIcon = Icons.Filled.Search)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UpChip(stringResource(R.string.shifts_filter_all), prefs.shiftFilter == "todos", { vm.setShiftFilter("todos") })
            UpChip(stringResource(R.string.shifts_filter_week), prefs.shiftFilter == "semana", { vm.setShiftFilter("semana") })
            UpChip(stringResource(R.string.shifts_filter_month), prefs.shiftFilter == "mes", { vm.setShiftFilter("mes") })
            UpChip(stringResource(R.string.shifts_sort_recent), sort == "recentes", { sort = "recentes" }, color = app.updriver.ui.theme.UpCyan)
            UpChip(ctx.getString(R.string.shifts_sort_profit), sort == ctx.getString(R.string.common_profit), { sort = ctx.getString(R.string.common_profit) }, color = app.updriver.ui.theme.UpCyan)
            UpChip(stringResource(R.string.shifts_sort_km), sort == "km", { sort = "km" }, color = app.updriver.ui.theme.UpCyan)
        }
        UpCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(stringResource(if (filtered.size == 1) R.string.shifts_one else R.string.shifts_many, filtered.size), fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.shifts_in_filter), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                    Text(kmText(filtered.sumOf { it.km }), fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.shifts_km_done), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                    Text(Fmt.brl(filtered.sumOf { it.profit }), fontWeight = FontWeight.Bold, color = UpGreen)
                    Text(stringResource(R.string.shifts_total_profit), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (filtered.isEmpty()) {
            EmptyState(Icons.Filled.WorkHistory, stringResource(R.string.shifts_empty_title), stringResource(R.string.shifts_empty_sub))
        } else {
            SectionHeader(stringResource(R.string.shifts_history))
            filtered.forEach { s -> ShiftRow(s) { detailId = s.id } }
        }
        Spacer(Modifier.height(20.dp))
    }

    detailId?.let { id -> ShiftDetailSheet(vm, id) { detailId = null } }
}

@Preview(name = "Turnos", showBackground = true, heightDp = 1400)
@Composable
private fun ShiftsPreview() = PreviewFrame { ShiftsScreen(PreviewVm(withActive = false)) }

package app.updriver.ui.screens
import app.updriver.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.updriver.ui.Fmt
import app.updriver.ui.ScreenVm
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.components.UpButton
import app.updriver.ui.components.UpCard
import app.updriver.ui.components.UpField
import app.updriver.ui.theme.UpGreen
import app.updriver.ui.theme.UpRed

@Composable
fun MarginScreen(vm: ScreenVm) {
    val ctx = LocalContext.current
    val prefs by vm.prefs.collectAsState()
    var perKm by remember { mutableStateOf(Fmt.num(prefs.marginPerKm, 2)) }
    var perHour by remember { mutableStateOf(Fmt.num(prefs.marginPerHour, 2)) }
    var greatHour by remember { mutableStateOf(Fmt.num(prefs.marginGreatHour, 2)) }
    var relaxKm by remember { mutableStateOf(Fmt.num(prefs.marginRelaxKm, 2)) }
    var error by remember { mutableStateOf<String?>(null) }

    fun parse(s: String): Double? = s.replace(",", ".").toDoubleOrNull()

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.navigate("profile") }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back))
            }
            Text(stringResource(R.string.margin_title), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }

        UpCard {
            Text(
                stringResource(R.string.margin_body),
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        UpCard {
            Text(stringResource(R.string.margin_main_rule), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            UpField(perKm, { perKm = it }, stringResource(R.string.margin_min_km), keyboardType = KeyboardType.Decimal, suffix = stringResource(R.string.common_per_km))
            Spacer(Modifier.height(10.dp))
            UpField(perHour, { perHour = it }, stringResource(R.string.margin_min_hour), keyboardType = KeyboardType.Decimal, suffix = stringResource(R.string.margin_min_hour_suffix))
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.margin_exception), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.margin_exception_note),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            UpField(greatHour, { greatHour = it }, stringResource(R.string.margin_great_from), keyboardType = KeyboardType.Decimal, suffix = stringResource(R.string.margin_min_hour_suffix))
            Spacer(Modifier.height(10.dp))
            UpField(relaxKm, { relaxKm = it }, stringResource(R.string.margin_relax_km), keyboardType = KeyboardType.Decimal, suffix = stringResource(R.string.common_per_km))
        }

        val pk = parse(perKm); val ph = parse(perHour); val gh = parse(greatHour); val rk = parse(relaxKm)
        UpCard {
            Text(stringResource(R.string.margin_decision), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            if (pk != null && ph != null && gh != null && rk != null) {
                Text(
                    stringResource(R.string.margin_accept_line, Fmt.brl(pk), Fmt.brl(ph)),
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = UpGreen
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.margin_exception_line, Fmt.brl(gh), Fmt.brl(rk)),
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = UpGreen
                )
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.margin_refuse_line), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = UpRed)
            } else {
                Text(stringResource(R.string.margin_fill_four), fontSize = 13.sp, color = UpRed)
            }
        }

        if (error != null) Text(error!!, color = UpRed, fontSize = 13.sp)

        UpButton(stringResource(R.string.margin_save), onClick = {
            val a = parse(perKm); val b = parse(perHour); val c = parse(greatHour); val d = parse(relaxKm)
            when {
                a == null || b == null || c == null || d == null || a <= 0 || b <= 0 || c <= 0 || d <= 0 ->
                    error = ctx.getString(R.string.margin_err_four)
                d > a -> error = ctx.getString(R.string.margin_err_relax)
                c < b -> error = ctx.getString(R.string.margin_err_hour)
                else -> {
                    error = null
                    vm.setMargin(a, b, c, d)
                    vm.navigate("profile")
                }
            }
        }, gradient = true)
        Spacer(Modifier.height(20.dp))
    }
}

@Preview(name = "Margem de lucro", showBackground = true, heightDp = 1500)
@Composable
private fun MarginPreview() = PreviewFrame { MarginScreen(PreviewVm()) }

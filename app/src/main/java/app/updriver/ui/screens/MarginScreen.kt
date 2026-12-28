package app.updriver.ui.screens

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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
            }
            Text("Margem de lucro", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }

        UpCard {
            Text(
                "O semáforo das ofertas (balão flutuante e lista de ofertas) segue estes mínimos. " +
                    "A oferta só é ACEITAR quando bate os dois valores juntos — ou quando a hora é excelente " +
                    "e o km ainda paga a exceção. O custo do seu veículo continua aparecendo como referência.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        UpCard {
            Text("Regra principal", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            UpField(perKm, { perKm = it }, "Mínimo por km", keyboardType = KeyboardType.Decimal, suffix = "R$/km")
            Spacer(Modifier.height(10.dp))
            UpField(perHour, { perHour = it }, "Mínimo por hora", keyboardType = KeyboardType.Decimal, suffix = "R$/h")
            Spacer(Modifier.height(12.dp))
            Text("Exceção: hora excelente", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Se a oferta pagar pelo menos este valor por hora, aceita um km menor:",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            UpField(greatHour, { greatHour = it }, "Hora excelente a partir de", keyboardType = KeyboardType.Decimal, suffix = "R$/h")
            Spacer(Modifier.height(10.dp))
            UpField(relaxKm, { relaxKm = it }, "Km aceito na exceção", keyboardType = KeyboardType.Decimal, suffix = "R$/km")
        }

        val pk = parse(perKm); val ph = parse(perHour); val gh = parse(greatHour); val rk = parse(relaxKm)
        UpCard {
            Text("Como fica a decisão", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            if (pk != null && ph != null && gh != null && rk != null) {
                Text(
                    "ACEITAR: ≥ ${Fmt.brl(pk)}/km e ≥ ${Fmt.brl(ph)}/hora",
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = UpGreen
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "ACEITAR (exceção): ≥ ${Fmt.brl(gh)}/hora com ≥ ${Fmt.brl(rk)}/km",
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = UpGreen
                )
                Spacer(Modifier.height(4.dp))
                Text("RECUSAR: qualquer oferta fora dessas duas condições", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = UpRed)
            } else {
                Text("Preencha os quatro valores com números válidos.", fontSize = 13.sp, color = UpRed)
            }
        }

        if (error != null) Text(error!!, color = UpRed, fontSize = 13.sp)

        UpButton("Salvar margem", onClick = {
            val a = parse(perKm); val b = parse(perHour); val c = parse(greatHour); val d = parse(relaxKm)
            when {
                a == null || b == null || c == null || d == null || a <= 0 || b <= 0 || c <= 0 || d <= 0 ->
                    error = "Informe os quatro valores com números maiores que zero."
                d > a -> error = "O km da exceção não pode ser maior que o mínimo por km."
                c < b -> error = "A hora excelente não pode ser menor que o mínimo por hora."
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

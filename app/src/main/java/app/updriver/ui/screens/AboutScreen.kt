package app.updriver.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.updriver.R
import app.updriver.core.PixBrCode
import app.updriver.ui.ScreenVm
import app.updriver.ui.components.InitialsAvatar
import app.updriver.ui.components.SectionHeader
import app.updriver.ui.components.UpButton
import app.updriver.ui.components.UpCard
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.theme.UpGreen

@Composable
fun AboutScreen(vm: ScreenVm) {
    val ctx = LocalContext.current

    fun copy(label: String, text: String) {
        ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
        vm.toast("$label copiado")
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.navigate("dashboard") }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
            }
            Text("Sobre o UpDriver", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }

        UpCard {
            Text("Feito por uma pessoa só", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                "Cada tela, cada cálculo de custo e cada teste do UpDriver é trabalho meu. O app lê a " +
                    "oferta que aparece na tela do Uber, 99 ou inDrive, mede os quilômetros pelo GPS e " +
                    "mostra quanto sobra de lucro depois de combustível, manutenção e custo fixo do carro.",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Bullet("Nada vai para servidor: turnos, custos e os prints das ofertas ficam apenas no seu aparelho.")
            Bullet("Sem assinatura, sem publicidade e sem cadastro em nuvem.")
            Bullet("A sincronização entre dois celulares acontece pela rede local, protegida por chave de pareamento.")
        }

        UpCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InitialsAvatar("Renato Batista", size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Renato Batista", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        "Desenvolvedor independente · Várzea Paulista, SP",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "O projeto é aberto e você pode acompanhar o que muda nele.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            UpButton(
                "Abrir o projeto no GitHub",
                onClick = {
                    val ok = runCatching {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PixBrCode.GITHUB_URL)))
                    }.isSuccess
                    if (!ok) copy("Link do GitHub", PixBrCode.GITHUB_URL)
                },
                icon = Icons.AutoMirrored.Filled.OpenInNew
            )
        }

        SectionHeader("Apoie o projeto")
        UpCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                        .background(UpGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.FavoriteBorder, null, tint = UpGreen, modifier = Modifier.size(19.dp)) }
                Spacer(Modifier.width(10.dp))
                Text("Doação pelo PIX", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Se o UpDriver está te ajudando a ver o lucro real de cada jornada, uma doação paga as " +
                    "horas que eu dedico a manter o app atualizado. O valor é livre: você escolhe na hora " +
                    "de pagar, no app do seu banco.",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            // Fundo branco e QR quadrado: é o que os leitores de QR dos bancos toleram melhor.
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.pix_doacao),
                    contentDescription = "QR Code PIX para doação",
                    modifier = Modifier.fillMaxWidth().widthIn(max = 260.dp).aspectRatio(1f)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text("Chave PIX aleatória", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    PixBrCode.PIX_KEY,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { copy("Chave PIX", PixBrCode.PIX_KEY) }) {
                    Icon(Icons.Filled.ContentCopy, "Copiar chave PIX", modifier = Modifier.size(19.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            UpButton(
                "Copiar código PIX (copia e cola)",
                onClick = { copy("Código PIX", PixBrCode.payload()) },
                gradient = true,
                icon = Icons.Filled.QrCode2
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "No banco: pagar com QR Code e apontar para esta tela, ou pagar com PIX copia e cola.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(76.dp))
    }
}

@Composable
private fun Bullet(text: String) {
    Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.Top) {
        Text("•", color = UpGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
    }
}

@Preview(name = "Sobre o desenvolvedor", showBackground = true, heightDp = 1600)
@Composable
private fun AboutScreenPreview() = PreviewFrame { AboutScreen(PreviewVm()) }

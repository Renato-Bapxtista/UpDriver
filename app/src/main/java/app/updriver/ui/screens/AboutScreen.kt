package app.updriver.ui.screens

import androidx.compose.ui.res.stringResource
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
        vm.toast(ctx.getString(R.string.common_copied, label))
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.navigate("dashboard") }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back))
            }
            Text(stringResource(R.string.about_title), fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }

        UpCard {
            Text(stringResource(R.string.about_solo_title), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.about_solo_body),
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Bullet(stringResource(R.string.about_bullet_local))
            Bullet(stringResource(R.string.about_bullet_free))
            Bullet(stringResource(R.string.about_bullet_lan))
        }

        UpCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InitialsAvatar(stringResource(R.string.about_developer), size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.about_developer), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        stringResource(R.string.about_developer_role),
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.about_open_source),
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            UpButton(
                stringResource(R.string.about_github),
                onClick = {
                    val ok = runCatching {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PixBrCode.GITHUB_URL)))
                    }.isSuccess
                    if (!ok) copy(ctx.getString(R.string.about_github_label), PixBrCode.GITHUB_URL)
                },
                icon = Icons.AutoMirrored.Filled.OpenInNew
            )
        }

        SectionHeader(stringResource(R.string.about_support_header))
        UpCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                        .background(UpGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.FavoriteBorder, null, tint = UpGreen, modifier = Modifier.size(19.dp)) }
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.about_pix_title), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.about_pix_body),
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
                    contentDescription = stringResource(R.string.about_pix_qr_desc),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 260.dp).aspectRatio(1f)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.about_pix_key_label), style = MaterialTheme.typography.labelMedium)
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
                IconButton(onClick = { copy(ctx.getString(R.string.about_clip_pix_key), PixBrCode.PIX_KEY) }) {
                    Icon(Icons.Filled.ContentCopy, stringResource(R.string.about_copy_key), modifier = Modifier.size(19.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            UpButton(
                stringResource(R.string.about_copy_payload),
                onClick = { copy(ctx.getString(R.string.about_clip_pix_code), PixBrCode.payload()) },
                gradient = true,
                icon = Icons.Filled.QrCode2
            )
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.about_how_to_pay),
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

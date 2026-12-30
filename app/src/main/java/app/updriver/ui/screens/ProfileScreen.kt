package app.updriver.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.updriver.ui.Fmt
import app.updriver.ui.ScreenVm
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.components.ConfirmDialog
import app.updriver.ui.components.InitialsAvatar
import app.updriver.ui.components.SectionHeader
import app.updriver.ui.components.UpButton
import app.updriver.ui.components.UpCard
import app.updriver.ui.components.UpField
import app.updriver.ui.components.UpSelect
import app.updriver.ui.components.UpSheet
import app.updriver.ui.theme.UpGreen
import app.updriver.ui.theme.UpInk
import app.updriver.ui.theme.UpRed
import java.time.LocalDate

@Composable
fun ProfileScreen(vm: ScreenVm) {
    val ctx = LocalContext.current
    val prefs by vm.prefs.collectAsState()
    val user by vm.user.collectAsState()
    var showEdit by remember { mutableStateOf(false) }
    var showGoal by remember { mutableStateOf(false) }
    var showFolga by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }

    val exportLauncher = if (LocalInspectionMode.current) null else rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) vm.exportBackup(uri) }
    val importLauncher = if (LocalInspectionMode.current) null else rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) vm.importBackup(uri) }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Perfil", fontWeight = FontWeight.Bold, fontSize = 22.sp)

        UpCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InitialsAvatar(user?.name ?: "", 56.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(user?.name ?: "", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(user?.email ?: "", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${user?.city ?: ""} · ${user?.phone ?: ""}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { showEdit = true }) { Icon(Icons.Filled.Edit, "Editar perfil", tint = MaterialTheme.colorScheme.primary) }
            }
        }

        SectionHeader("Preferências")
        UpCard {
            SettingRow(Icons.Filled.DarkMode, "Tema escuro", "Visual com menos brilho para dirigir à noite") {
                Switch(
                    checked = prefs.themeDark,
                    onCheckedChange = { vm.setTheme(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = UpGreen, checkedThumbColor = UpInk)
                )
            }
            Spacer(Modifier.height(12.dp))
            SettingRow(Icons.Filled.Notifications, "Notificações", "Avisos de turno e metas") {
                Switch(
                    checked = prefs.notifications,
                    onCheckedChange = { vm.setNotifications(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = UpGreen, checkedThumbColor = UpInk)
                )
            }
            Spacer(Modifier.height(12.dp))
            SettingRow(Icons.Filled.Flag, "Meta diária", Fmt.brl(user?.goalDaily ?: 600.0)) {
                UpButton("Alterar", { showGoal = true }, Modifier.widthIn(min = 104.dp, max = 168.dp), inline = true)
            }
            Spacer(Modifier.height(12.dp))
            SettingRow(
                Icons.Filled.CalendarMonth, "Folgas por semana",
                if ((user?.daysOffPerWeek ?: 0) == 0) "Sem folga fixa · custo fixo em 30 dias/mês"
                else "${user?.daysOffPerWeek} dia(s) · custo fixo só nos dias trabalhados"
            ) {
                UpButton("Alterar", { showFolga = true }, Modifier.widthIn(min = 104.dp, max = 168.dp), inline = true)
            }
            Spacer(Modifier.height(12.dp))
            SettingRow(
                Icons.Filled.Tune, "Margem de lucro",
                "≥ ${Fmt.brl(prefs.marginPerKm)}/km e ≥ ${Fmt.brl(prefs.marginPerHour)}/h · exceção ≥ ${Fmt.brl(prefs.marginGreatHour)}/h com ≥ ${Fmt.brl(prefs.marginRelaxKm)}/km"
            ) {
                UpButton("Configurar", { vm.navigate("margin") }, Modifier.widthIn(min = 104.dp, max = 168.dp), inline = true)
            }
        }

        SectionHeader("Backup e dados")
        UpCard {
            Text(
                "Seus dados ficam somente neste aparelho. Exporte um backup JSON para guardar ou transferir.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            UpButton("Histórico de alterações", { vm.navigate("history") }, icon = Icons.Filled.History)
            Spacer(Modifier.height(10.dp))
            UpButton("Sincronizar aparelhos", { vm.navigate("sync") }, icon = Icons.Filled.Sync)
            Spacer(Modifier.height(10.dp))
            UpButton("Exportar backup", { exportLauncher?.launch("updriver-backup-${LocalDate.now()}.json") }, icon = Icons.Filled.Download)
            Spacer(Modifier.height(10.dp))
            UpButton("Importar backup", { importLauncher?.launch(arrayOf("application/json")) }, icon = Icons.Filled.Upload)
            Spacer(Modifier.height(10.dp))
            UpButton("Restaurar demonstração", { confirmReset = true }, icon = Icons.Filled.Restore)
            Spacer(Modifier.height(10.dp))
            UpButton("Copiar diagnóstico de leitura", {
                val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                cm.setPrimaryClip(
                    android.content.ClipData.newPlainText("UpDriver leituras", app.updriver.service.OfferCaptureService.readLog(ctx))
                )
                vm.toast("Diagnóstico copiado")
            }, icon = Icons.Filled.Description)
        }

        UpCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Backup, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("UpDriver 1.0", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text("Gerenciamento de jornada para motoristas de aplicativo.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        UpButton("Sobre o desenvolvedor e doação", { vm.navigate("about") }, icon = Icons.Filled.FavoriteBorder)
        Spacer(Modifier.height(10.dp))

        UpButton("Sair da conta", { confirmLogout = true }, danger = true, icon = Icons.AutoMirrored.Filled.Logout)
        Spacer(Modifier.height(20.dp))
    }

    if (showEdit) ProfileEditSheet(vm) { showEdit = false }
    if (showGoal) GoalSheet(vm, user?.goalDaily ?: 600.0) { showGoal = false }
    if (showFolga) FolgaSheet(vm, user?.daysOffPerWeek ?: 0) { showFolga = false }
    if (confirmReset) {
        ConfirmDialog(
            "Restaurar demonstração?",
            "Todos os turnos, custos e manutenções atuais serão substituídos pelos dados de exemplo. Exporte um backup antes se quiser guardá-los.",
            "Restaurar",
            onConfirm = { confirmReset = false; vm.resetDemo() },
            onDismiss = { confirmReset = false },
            danger = true
        )
    }
    if (confirmLogout) {
        ConfirmDialog(
            "Sair da conta?",
            "Seus dados continuam salvos no aparelho. Você pode entrar novamente quando quiser.",
            "Sair",
            onConfirm = { confirmLogout = false; vm.logout() },
            onDismiss = { confirmLogout = false }
        )
    }
}

@Composable
private fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, control: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(sub, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        control()
    }
}

@Composable
fun ProfileEditSheet(vm: ScreenVm, onDismiss: () -> Unit) {
    val user by vm.user.collectAsState()
    var name by remember { mutableStateOf(user?.name ?: "") }
    var email by remember { mutableStateOf(user?.email ?: "") }
    var city by remember { mutableStateOf(user?.city ?: "") }
    var phone by remember { mutableStateOf(user?.phone ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    UpSheet("Editar perfil", onDismiss) {
        UpField(name, { name = it }, "Nome")
        Spacer(Modifier.height(10.dp))
        UpField(email, { email = it }, "E-mail", keyboardType = KeyboardType.Email)
        Spacer(Modifier.height(10.dp))
        UpField(city, { city = it }, "Cidade")
        Spacer(Modifier.height(10.dp))
        UpField(phone, { phone = it }, "Telefone", keyboardType = KeyboardType.Phone)
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = UpRed, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        UpButton("Salvar perfil", onClick = {
            if (name.isBlank() || !email.contains("@")) error = "Informe nome e um e-mail válido."
            else {
                vm.updateProfile(name.trim(), email.trim(), city.trim(), phone.trim())
                onDismiss()
            }
        }, gradient = true)
    }
}

@Composable
fun GoalSheet(vm: ScreenVm, current: Double, onDismiss: () -> Unit) {
    var goal by remember { mutableStateOf(Fmt.num(current, 2)) }
    var error by remember { mutableStateOf<String?>(null) }
    UpSheet("Meta diária", onDismiss) {
        Text("A meta aparece no progresso do painel e avisa quando você a alcança.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        UpField(goal, { goal = it }, "Meta de faturamento", keyboardType = KeyboardType.Decimal, suffix = "R$")
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = UpRed, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        UpButton("Salvar meta", onClick = {
            val g = goal.replace(",", ".").toDoubleOrNull()
            if (g == null || g <= 0) error = "Informe um valor válido."
            else {
                vm.setGoal(g)
                onDismiss()
            }
        }, gradient = true)
    }
}

@Composable
fun FolgaSheet(vm: ScreenVm, current: Int, onDismiss: () -> Unit) {
    var folga by remember { mutableStateOf(current.toString()) }
    UpSheet("Folgas por semana", onDismiss) {
        Text(
            "Quantos dias de folga você tira por semana? O custo fixo do veículo (seguro, financiamento, documentação e outros) passa a ser dividido pelos dias que você trabalha.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        UpSelect(
            "Dias de folga por semana",
            (0..6).map { it.toString() to if (it == 0) "0 · trabalho todos os dias" else "$it dia${if (it > 1) "s" else ""} por semana" },
            folga, { folga = it }
        )
        Spacer(Modifier.height(16.dp))
        UpButton("Salvar", onClick = {
            vm.setDaysOffPerWeek(folga.toIntOrNull() ?: 0)
            onDismiss()
        }, gradient = true)
    }
}

@Preview(name = "Perfil", showBackground = true, heightDp = 1500)
@Composable
private fun ProfilePreview() = PreviewFrame { ProfileScreen(PreviewVm()) }

@Preview(name = "Sheet: editar perfil", showBackground = true, heightDp = 900)
@Composable
private fun ProfileEditSheetPreview() = PreviewFrame { ProfileEditSheet(PreviewVm()) {} }

@Preview(name = "Sheet: meta diária", showBackground = true, heightDp = 700)
@Composable
private fun GoalSheetPreview() = PreviewFrame { GoalSheet(PreviewVm(), 300.0) {} }

@Preview(name = "Sheet: folgas por semana", showBackground = true, heightDp = 700)
@Composable
private fun FolgaSheetPreview() = PreviewFrame { FolgaSheet(PreviewVm(), 1) {} }

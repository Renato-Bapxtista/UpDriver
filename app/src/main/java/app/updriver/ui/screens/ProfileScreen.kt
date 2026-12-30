package app.updriver.ui.screens
import app.updriver.BuildConfig
import app.updriver.R
import androidx.compose.ui.res.stringResource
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

// "1 dia" / "2 dias": o recurso escolhido depende do número, então a escolha é aqui na tela.
@Composable
private fun daysOffText(n: Int): String =
    if (n == 0) stringResource(R.string.prof_days_off_none)
    else if (n == 1) stringResource(R.string.prof_days_off_one, n) else stringResource(R.string.prof_days_off_many, n)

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
        Text(stringResource(R.string.nav_profile), fontWeight = FontWeight.Bold, fontSize = 22.sp)

        UpCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InitialsAvatar(user?.name ?: "", 56.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(user?.name ?: "", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(user?.email ?: "", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.fmt_pair, user?.city ?: "", user?.phone ?: ""), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { showEdit = true }) { Icon(Icons.Filled.Edit, stringResource(R.string.prof_edit_desc), tint = MaterialTheme.colorScheme.primary) }
            }
        }

        SectionHeader(stringResource(R.string.prof_header))
        UpCard {
            SettingRow(Icons.Filled.DarkMode, stringResource(R.string.prof_dark), stringResource(R.string.prof_dark_sub)) {
                Switch(
                    checked = prefs.themeDark,
                    onCheckedChange = { vm.setTheme(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = UpGreen, checkedThumbColor = UpInk)
                )
            }
            Spacer(Modifier.height(12.dp))
            SettingRow(Icons.Filled.Notifications, stringResource(R.string.prof_notifications), stringResource(R.string.prof_notifications_sub)) {
                Switch(
                    checked = prefs.notifications,
                    onCheckedChange = { vm.setNotifications(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = UpGreen, checkedThumbColor = UpInk)
                )
            }
            Spacer(Modifier.height(12.dp))
            SettingRow(Icons.Filled.Flag, stringResource(R.string.prof_daily_goal), Fmt.brl(user?.goalDaily ?: 600.0)) {
                UpButton(stringResource(R.string.common_change), { showGoal = true }, Modifier.widthIn(min = 104.dp, max = 168.dp), inline = true)
            }
            Spacer(Modifier.height(12.dp))
            SettingRow(
                Icons.Filled.CalendarMonth, stringResource(R.string.prof_days_off),
                daysOffText(user?.daysOffPerWeek ?: 0)
            ) {
                UpButton(stringResource(R.string.common_change), { showFolga = true }, Modifier.widthIn(min = 104.dp, max = 168.dp), inline = true)
            }
            Spacer(Modifier.height(12.dp))
            SettingRow(
                Icons.Filled.Tune, stringResource(R.string.prof_margin),
                stringResource(R.string.prof_margin_sub, Fmt.brl(prefs.marginPerKm), Fmt.brl(prefs.marginPerHour), Fmt.brl(prefs.marginGreatHour), Fmt.brl(prefs.marginRelaxKm))
            ) {
                UpButton(stringResource(R.string.common_configure), { vm.navigate("margin") }, Modifier.widthIn(min = 104.dp, max = 168.dp), inline = true)
            }
        }

        SectionHeader(stringResource(R.string.prof_backup_header))
        UpCard {
            Text(
                stringResource(R.string.prof_backup_body),
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            UpButton(stringResource(R.string.prof_history), { vm.navigate("history") }, icon = Icons.Filled.History)
            Spacer(Modifier.height(10.dp))
            UpButton(stringResource(R.string.prof_sync), { vm.navigate("sync") }, icon = Icons.Filled.Sync)
            Spacer(Modifier.height(10.dp))
            UpButton(stringResource(R.string.prof_export), { exportLauncher?.launch("updriver-backup-${LocalDate.now()}.json") }, icon = Icons.Filled.Download)
            Spacer(Modifier.height(10.dp))
            UpButton(stringResource(R.string.prof_import), { importLauncher?.launch(arrayOf("application/json")) }, icon = Icons.Filled.Upload)
            Spacer(Modifier.height(10.dp))
            UpButton(stringResource(R.string.prof_reset), { confirmReset = true }, icon = Icons.Filled.Restore)
            Spacer(Modifier.height(10.dp))
            UpButton(stringResource(R.string.prof_diagnostic), {
                val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                cm.setPrimaryClip(
                    android.content.ClipData.newPlainText(ctx.getString(R.string.prof_diagnostic_clip), app.updriver.service.OfferCaptureService.readLog(ctx))
                )
                vm.toast(ctx.getString(R.string.prof_diagnostic_copied))
            }, icon = Icons.Filled.Description)
        }

        UpCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Backup, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(stringResource(R.string.prof_version, BuildConfig.VERSION_NAME), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(stringResource(R.string.prof_tagline), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        UpButton(stringResource(R.string.prof_about), { vm.navigate("about") }, icon = Icons.Filled.FavoriteBorder)
        Spacer(Modifier.height(10.dp))

        UpButton(stringResource(R.string.prof_logout), { confirmLogout = true }, danger = true, icon = Icons.AutoMirrored.Filled.Logout)
        Spacer(Modifier.height(20.dp))
    }

    if (showEdit) ProfileEditSheet(vm) { showEdit = false }
    if (showGoal) GoalSheet(vm, user?.goalDaily ?: 600.0) { showGoal = false }
    if (showFolga) FolgaSheet(vm, user?.daysOffPerWeek ?: 0) { showFolga = false }
    if (confirmReset) {
        ConfirmDialog(
            stringResource(R.string.prof_reset_title),
            stringResource(R.string.prof_reset_body),
            stringResource(R.string.prof_reset_confirm),
            onConfirm = { confirmReset = false; vm.resetDemo() },
            onDismiss = { confirmReset = false },
            danger = true
        )
    }
    if (confirmLogout) {
        ConfirmDialog(
            stringResource(R.string.prof_logout_title),
            stringResource(R.string.prof_logout_body),
            stringResource(R.string.prof_logout_confirm),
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
    val ctx = LocalContext.current
    val user by vm.user.collectAsState()
    var name by remember { mutableStateOf(user?.name ?: "") }
    var email by remember { mutableStateOf(user?.email ?: "") }
    var city by remember { mutableStateOf(user?.city ?: "") }
    var phone by remember { mutableStateOf(user?.phone ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    UpSheet(stringResource(R.string.prof_edit_desc), onDismiss) {
        UpField(name, { name = it }, stringResource(R.string.common_name))
        Spacer(Modifier.height(10.dp))
        UpField(email, { email = it }, stringResource(R.string.common_email), keyboardType = KeyboardType.Email)
        Spacer(Modifier.height(10.dp))
        UpField(city, { city = it }, stringResource(R.string.common_city))
        Spacer(Modifier.height(10.dp))
        UpField(phone, { phone = it }, stringResource(R.string.common_phone), keyboardType = KeyboardType.Phone)
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = UpRed, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        UpButton(stringResource(R.string.prof_save), onClick = {
            if (name.isBlank() || !email.contains("@")) error = ctx.getString(R.string.prof_err_profile)
            else {
                vm.updateProfile(name.trim(), email.trim(), city.trim(), phone.trim())
                onDismiss()
            }
        }, gradient = true)
    }
}

@Composable
fun GoalSheet(vm: ScreenVm, current: Double, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var goal by remember { mutableStateOf(Fmt.num(current, 2)) }
    var error by remember { mutableStateOf<String?>(null) }
    UpSheet(stringResource(R.string.prof_daily_goal), onDismiss) {
        Text(stringResource(R.string.prof_goal_note), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        UpField(goal, { goal = it }, stringResource(R.string.prof_goal_field), keyboardType = KeyboardType.Decimal, suffix = "R$")
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = UpRed, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        UpButton(stringResource(R.string.prof_goal_save), onClick = {
            val g = goal.replace(",", ".").toDoubleOrNull()
            if (g == null || g <= 0) error = ctx.getString(R.string.common_err_value)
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
    UpSheet(stringResource(R.string.prof_days_off), onDismiss) {
        Text(
            stringResource(R.string.prof_days_off_body),
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        UpSelect(
            stringResource(R.string.prof_days_off_field),
            (0..6).map {
                it.toString() to if (it == 0) stringResource(R.string.prof_days_off_zero)
                else stringResource(if (it == 1) R.string.prof_days_off_opt_one else R.string.prof_days_off_opt_many, it)
            },
            folga, { folga = it }
        )
        Spacer(Modifier.height(16.dp))
        UpButton(stringResource(R.string.common_save), onClick = {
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

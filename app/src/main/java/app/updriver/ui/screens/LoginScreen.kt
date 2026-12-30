package app.updriver.ui.screens
import app.updriver.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.updriver.data.DemoStore
import app.updriver.ui.ScreenVm
import androidx.compose.ui.tooling.preview.Preview
import app.updriver.ui.preview.PreviewFrame
import app.updriver.ui.preview.PreviewVm
import app.updriver.ui.components.GradientHero
import app.updriver.ui.components.UpButton
import app.updriver.ui.components.UpCard
import app.updriver.ui.components.UpField
import app.updriver.ui.theme.UpGreen
import app.updriver.ui.theme.UpInk

@Composable
fun LoginScreen(vm: ScreenVm) {
    val demoExists by vm.demoExists.collectAsState()
    var registerMode by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(DemoStore.DEMO_EMAIL) }
    var city by remember { mutableStateOf("") }
    var password by remember { mutableStateOf(DemoStore.DEMO_PASS) }
    val error by vm.authError.collectAsState()

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(36.dp))
            Box(
                Modifier.size(72.dp).clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(app.updriver.ui.theme.UpGradient)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.TrendingUp, null, tint = UpInk, modifier = Modifier.size(38.dp)) }
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.app_name), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.login_slogan),
                fontSize = 16.sp, color = UpGreen, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.login_subtitle),
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(26.dp))
            UpCard {
                Text(
                    if (registerMode) stringResource(R.string.login_create) else stringResource(R.string.login_sign_in),
                    fontWeight = FontWeight.Bold, fontSize = 18.sp
                )
                Spacer(Modifier.height(14.dp))
                if (registerMode) {
                    UpField(name, { name = it }, stringResource(R.string.common_name), leadingIcon = Icons.Filled.Person)
                    Spacer(Modifier.height(10.dp))
                    UpField(city, { city = it }, stringResource(R.string.common_city), placeholder = stringResource(R.string.login_city_hint), leadingIcon = Icons.Filled.Place)
                    Spacer(Modifier.height(10.dp))
                }
                UpField(email, { email = it }, stringResource(R.string.common_email), keyboardType = KeyboardType.Email, leadingIcon = Icons.Filled.Email)
                Spacer(Modifier.height(10.dp))
                UpField(password, { password = it }, stringResource(R.string.login_password), keyboardType = KeyboardType.Password, leadingIcon = Icons.Filled.Lock, password = true)
                if (error != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(error!!, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                }
                Spacer(Modifier.height(16.dp))
                UpButton(
                    if (registerMode) stringResource(R.string.login_create_and_enter) else stringResource(R.string.login_sign_in),
                    onClick = {
                        if (registerMode) vm.register(name, email, city, password) else vm.login(email, password)
                    },
                    gradient = true
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    if (registerMode) stringResource(R.string.login_have_account) else stringResource(R.string.login_no_account),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .clickable {
                            registerMode = !registerMode
                            if (registerMode) {
                                if (email == DemoStore.DEMO_EMAIL) email = ""
                                if (password == DemoStore.DEMO_PASS) password = ""
                            }
                        }
                        .padding(6.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
            Spacer(Modifier.height(12.dp))
            UpButton(stringResource(R.string.login_sync_other), { vm.navigate("sync") }, icon = Icons.Filled.Sync)
            Spacer(Modifier.height(14.dp))
            if (!registerMode && demoExists) {
                GradientHero {
                    Text(stringResource(R.string.login_demo_title), color = UpInk, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.login_demo_creds, DemoStore.DEMO_EMAIL, DemoStore.DEMO_PASS), color = UpInk.copy(alpha = 0.85f), fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.login_demo_data), color = UpInk.copy(alpha = 0.7f), fontSize = 12.sp)
                }
            } else {
                Text(
                    stringResource(R.string.login_new_account),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Preview(name = "Login", showBackground = true, heightDp = 900)
@Composable
private fun LoginPreview() = PreviewFrame { LoginScreen(PreviewVm(loggedIn = false)) }

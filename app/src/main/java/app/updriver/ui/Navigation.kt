package app.updriver.ui

import app.updriver.R
import androidx.compose.ui.res.stringResource
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.updriver.ui.screens.AboutScreen
import app.updriver.ui.screens.ActiveShiftScreen
import app.updriver.ui.screens.DashboardScreen
import app.updriver.ui.screens.EndShiftScreen
import app.updriver.ui.screens.ExpensesScreen
import app.updriver.ui.screens.HistoryScreen
import app.updriver.ui.screens.LoginScreen
import app.updriver.ui.screens.MarginScreen
import app.updriver.ui.screens.OffersScreen
import app.updriver.ui.screens.ProfileScreen
import app.updriver.ui.screens.ShiftsScreen
import app.updriver.ui.screens.SyncScreen
import app.updriver.ui.screens.VehicleScreen
import app.updriver.ui.theme.UpGreen

private data class Tab(val route: String, val labelId: Int, val icon: ImageVector)

private val TABS = listOf(
    Tab("dashboard", R.string.nav_dashboard, Icons.Filled.Dashboard),
    Tab("shifts", R.string.nav_shifts, Icons.Filled.WorkHistory),
    Tab("expenses", R.string.nav_expenses, Icons.Filled.ReceiptLong),
    Tab("vehicle", R.string.nav_vehicle, Icons.Filled.DirectionsCar),
    Tab("profile", R.string.nav_profile, Icons.Filled.Person)
)

@Composable
fun UpDriverRoot(vm: ScreenVm) {
    val ctx = LocalContext.current
    val route by vm.route.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    LaunchedEffect(prefs.currentUserId) {
        if (prefs.currentUserId != 0L || route == "sync") {
            val perms = mutableListOf(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            )
            if (Build.VERSION.SDK_INT >= 33) {
                perms.add(android.Manifest.permission.POST_NOTIFICATIONS)
                perms.add(android.Manifest.permission.NEARBY_WIFI_DEVICES)
            }
            permLauncher.launch(perms.toTypedArray())
        }
    }

    val hasActive = active != null
    LaunchedEffect(hasActive) {
        if (hasActive) vm.ensureShiftService()
    }

    LaunchedEffect(Unit) {
        vm.snack.collect { s ->
            val result = snackbarHostState.showSnackbar(
                message = s.message,
                actionLabel = s.actionLabel,
                duration = if (s.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) s.action?.invoke()
        }
    }

    BackHandler(enabled = route != "dashboard" && route != "login") {
        vm.navigate(
            when (route) {
                "end" -> "active"
                "offers" -> "active"
                "history" -> "profile"
                "margin" -> "profile"
                "sync" -> if (prefs.currentUserId != 0L) "profile" else "login"
                "about" -> "dashboard"
                else -> "dashboard"
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (route != "login") {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    TABS.forEach { tab ->
                        val selected = route == tab.route || (route in listOf("active", "end") && tab.route == "dashboard")
                        NavigationBarItem(
                            selected = selected,
                            onClick = { vm.navigate(tab.route) },
                            icon = {
                                Box {
                                    Icon(tab.icon, stringResource(tab.labelId), modifier = Modifier.size(23.dp))
                                    if (tab.route == "dashboard" && active != null) {
                                        Box(
                                            Modifier.align(Alignment.TopEnd).size(8.dp).clip(CircleShape).background(UpGreen)
                                        )
                                    }
                                }
                            },
                            label = { Text(stringResource(tab.labelId), fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        },
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    actionColor = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).background(MaterialTheme.colorScheme.background)) {
            when (route) {
                "login" -> LoginScreen(vm)
                "active" -> ActiveShiftScreen(vm)
                "offers" -> OffersScreen(vm)
                "end" -> EndShiftScreen(vm)
                "shifts" -> ShiftsScreen(vm)
                "expenses" -> ExpensesScreen(vm)
                "vehicle" -> VehicleScreen(vm)
                "profile" -> ProfileScreen(vm)
                "history" -> HistoryScreen(vm)
                "margin" -> MarginScreen(vm)
                "sync" -> SyncScreen(vm)
                "about" -> AboutScreen(vm)
                else -> DashboardScreen(vm)
            }
        }
    }
}
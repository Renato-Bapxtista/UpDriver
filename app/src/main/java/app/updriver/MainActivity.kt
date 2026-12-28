package app.updriver

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.updriver.ui.UpDriverRoot
import app.updriver.ui.UpDriverViewModel
import app.updriver.ui.theme.UpDriverTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val app = applicationContext as UpDriverApp
            val vm: UpDriverViewModel = viewModel { UpDriverViewModel(app) }
            val prefs by vm.prefs.collectAsStateWithLifecycle()
            UpDriverTheme(dark = prefs.themeDark) {
                UpDriverRoot(vm)
            }
        }
    }
}
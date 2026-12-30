package app.updriver.ui.theme
import app.updriver.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val UpGreen = Color(0xFF10C98F)
val UpGreenHi = Color(0xFF2EE6A8)
val UpTeal = Color(0xFF0D9F8C)
val UpCyan = Color(0xFF22D3EE)
val UpBlue = Color(0xFF3B82F6)
val UpAmber = Color(0xFFF5A623)
val UpOrange = Color(0xFFF97316)
val UpRed = Color(0xFFE5484D)
val UpPurple = Color(0xFFA855F7)
val UpInk = Color(0xFF03271D)

val UpGradient = listOf(Color(0xFF1FD89E), Color(0xFF12B586), Color(0xFF0D9F8C))

private val DarkColors = darkColorScheme(
    primary = UpGreen,
    onPrimary = UpInk,
    primaryContainer = Color(0xFF0E3A2E),
    onPrimaryContainer = UpGreenHi,
    secondary = UpCyan,
    onSecondary = Color(0xFF04222B),
    tertiary = UpAmber,
    onTertiary = Color(0xFF2A1B02),
    background = Color(0xFF04070C),
    onBackground = Color(0xFFF1F6F4),
    surface = Color(0xFF0C1219),
    onSurface = Color(0xFFF1F6F4),
    surfaceVariant = Color(0xFF121C26),
    onSurfaceVariant = Color(0xFF8B99A7),
    surfaceContainerLowest = Color(0xFF070B11),
    surfaceContainerLow = Color(0xFF0A1017),
    surfaceContainer = Color(0xFF0E1620),
    surfaceContainerHigh = Color(0xFF131E29),
    surfaceContainerHighest = Color(0xFF182531),
    outline = Color(0xFF1B2634),
    outlineVariant = Color(0xFF141E29),
    error = UpRed,
    onError = Color(0xFF2B0708),
    scrim = Color(0xCC020509)
)

private val LightColors = lightColorScheme(
    primary = UpTeal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3F5EA),
    onPrimaryContainer = Color(0xFF065F4E),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    background = Color(0xFFF2F6F4),
    onBackground = Color(0xFF0B1622),
    surface = Color.White,
    onSurface = Color(0xFF0B1622),
    surfaceVariant = Color(0xFFE7EEEB),
    onSurfaceVariant = Color(0xFF5B6B78),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7FAF8),
    surfaceContainer = Color(0xFFEFF4F1),
    surfaceContainerHigh = Color(0xFFE7EEEB),
    surfaceContainerHighest = Color(0xFFDFE8E4),
    outline = Color(0xFFD3DDD8),
    outlineVariant = Color(0xFFE3EBE7),
    error = Color(0xFFDC2626),
    onError = Color.White,
    scrim = Color(0x990B1622)
)

val UpShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun UpDriverTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        shapes = UpShapes,
        content = content
    )
}

fun catColor(category: String): Color = when (category) {
    "combustivel" -> UpAmber
    "aluguel" -> UpBlue
    "manutencao" -> UpOrange
    "alimentacao" -> UpGreen
    "lavagem" -> UpCyan
    else -> UpPurple
}

@Composable
fun catLabel(category: String): String {
    val id = catLabelId(category)
    return if (id == 0) category else stringResource(id)
}

fun catLabel(ctx: android.content.Context, category: String): String {
    val id = catLabelId(category)
    return if (id == 0) category else ctx.getString(id)
}

// 0 = categoria que não é do app (o texto salvo vem do histórico ou de outro aparelho).
fun catLabelId(category: String): Int = when (category) {
    "combustivel" -> R.string.cat_combustivel
    "aluguel" -> R.string.cat_aluguel
    "manutencao" -> R.string.cat_manutencao
    "alimentacao" -> R.string.cat_alimentacao
    "lavagem" -> R.string.cat_lavagem
    "outros" -> R.string.cat_outros
    else -> 0
}

val CATEGORIES = listOf("combustivel", "aluguel", "manutencao", "alimentacao", "lavagem", "outros")

@Composable
fun statusLabel(status: String): String = stringResource(statusLabelId(status))

fun statusLabel(ctx: android.content.Context, status: String): String = ctx.getString(statusLabelId(status))

fun statusLabelId(status: String): Int = when (status) {
    "online" -> R.string.status_online
    "viagem" -> R.string.status_trip
    "pausado" -> R.string.status_paused
    else -> R.string.status_offline
}

fun statusColor(status: String): Color = when (status) {
    "online" -> UpGreen
    "viagem" -> UpCyan
    "pausado" -> UpAmber
    else -> Color(0xFF8B99A7)
}
package app.updriver.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import app.updriver.R
import app.updriver.ui.Fmt
import app.updriver.ui.theme.catLabel
import kotlin.math.atan2
import kotlin.math.sqrt

// carrega a categoria e não o rótulo: o texto mora em strings.xml e é resolvido na tela.
data class Slice(val category: String, val value: Double, val color: Color)

@Composable
fun AreaChart(
    values: List<Double>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    color: Color = app.updriver.ui.theme.UpGreen,
    height: Dp = 150.dp
) {
    val anim = remember(values) { Animatable(0f) }
    LaunchedEffect(values) { anim.animateTo(1f, tween(700)) }
    val grid = MaterialTheme.colorScheme.outline
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            if (values.size < 2) return@Canvas
            val max = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0) * 1.15
            val n = values.size
            val stepX = size.width / (n - 1)
            val pts = values.mapIndexed { i, v ->
                Offset(i * stepX, size.height - (v / max * size.height * anim.value).toFloat())
            }
            for (g in 1..3) {
                val y = size.height * g / 4f
                drawLine(grid.copy(alpha = 0.5f), Offset(0f, y), Offset(size.width, y), 1f)
            }
            val line = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) {
                    val prev = pts[i - 1]
                    val cur = pts[i]
                    val mid = Offset((prev.x + cur.x) / 2, (prev.y + cur.y) / 2)
                    quadraticBezierTo(prev.x, prev.y, mid.x, mid.y)
                }
                lineTo(pts.last().x, pts.last().y)
            }
            val fill = Path().apply {
                addPath(line)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.32f), color.copy(alpha = 0.02f))))
            drawPath(line, color, style = Stroke(3f, cap = StrokeCap.Round))
            pts.forEachIndexed { i, p ->
                drawCircle(color, if (i == pts.lastIndex) 5f else 3f, p)
                if (i == pts.lastIndex) drawCircle(color.copy(alpha = 0.25f), 10f, p)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { l ->
                Text(
                    l, Modifier.weight(1f), textAlign = TextAlign.Center,
                    fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun BarChart(
    values: List<Double>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    color: Color = app.updriver.ui.theme.UpCyan,
    highlight: Int = -1,
    height: Dp = 150.dp
) {
    val anim = remember(values) { Animatable(0f) }
    LaunchedEffect(values) { anim.animateTo(1f, tween(700)) }
    val grid = MaterialTheme.colorScheme.outline
    val hi = app.updriver.ui.theme.UpGreen
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            if (values.isEmpty()) return@Canvas
            val max = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0) * 1.15
            val n = values.size
            val slot = size.width / n
            val barW = slot * 0.52f
            for (g in 1..3) {
                val y = size.height * g / 4f
                drawLine(grid.copy(alpha = 0.5f), Offset(0f, y), Offset(size.width, y), 1f)
            }
            values.forEachIndexed { i, v ->
                val h = (v / max * size.height * anim.value).toFloat()
                val x = slot * i + (slot - barW) / 2
                drawRoundRect(
                    if (i == highlight) hi else color.copy(alpha = 0.75f),
                    topLeft = Offset(x, size.height - h),
                    size = Size(barW, h.coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(7f, 7f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { l ->
                Text(
                    l, Modifier.weight(1f), textAlign = TextAlign.Center,
                    fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun DonutChart(
    slices: List<Slice>,
    centerValue: String,
    centerTitle: String,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 168.dp,
    onSlice: ((Int) -> Unit)? = null
) {
    val total = slices.sumOf { it.value }.coerceAtLeast(0.0001)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier.size(sizeDp), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.size(sizeDp).pointerInput(slices) {
                detectTapGestures { off ->
                    if (onSlice == null) return@detectTapGestures
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val dx = off.x - c.x
                    val dy = off.y - c.y
                    val r = sqrt(dx * dx + dy * dy)
                    val minDim = minOf(size.width, size.height)
                    val stroke = minDim * 0.16f
                    val outer = (minDim - stroke) / 2 + stroke / 2
                    val inner = outer - stroke
                    if (r < inner || r > outer) return@detectTapGestures
                    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                    if (angle < 0) angle += 360f
                    var acc = 0f
                    slices.forEachIndexed { i, s ->
                        val sweep = (s.value / total * 360).toFloat()
                        if (angle >= acc && angle < acc + sweep) onSlice(i)
                        acc += sweep
                    }
                }
            }
        ) {
            val stroke = size.minDimension * 0.16f
            val radius = (size.minDimension - stroke) / 2
            val topLeft = Offset((size.width - radius * 2) / 2, (size.height - radius * 2) / 2)
            val arcSize = Size(radius * 2, radius * 2)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            var start = -90f
            slices.forEach { s ->
                val sweep = (s.value / total * 360).toFloat()
                if (sweep > 0.5f) {
                    drawArc(
                        s.color, start + 1.5f, (sweep - 3f).coerceAtLeast(0.5f), false,
                        topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                }
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerValue, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(centerTitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ChartLegend(slices: List<Slice>, modifier: Modifier = Modifier, onSlice: ((Int) -> Unit)? = null) {
    val total = slices.sumOf { it.value }.coerceAtLeast(0.0001)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        slices.forEachIndexed { i, s ->
            Row(
                Modifier.fillMaxWidth().then(
                    if (onSlice != null) Modifier.clip(CircleShape).clickable { onSlice(i) }.padding(2.dp) else Modifier
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(s.color))
                Spacer(Modifier.width(8.dp))
                Text(catLabel(s.category), fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(Fmt.brl(s.value), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.fmt_percent, Fmt.num(s.value / total * 100, 0)),
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.widthIn(min = 36.dp), textAlign = TextAlign.End
                )
            }
        }
    }
}

/**
 * Rosca + legenda. Com fonte grande ou tela estreita a legenda desce para baixo:
 * ao lado ela não tem largura para o nome da categoria e o valor, e os textos se atropelam.
 */
@Composable
fun DonutWithLegend(
    slices: List<Slice>,
    centerValue: String,
    centerTitle: String,
    legendSlices: List<Slice> = slices,
    sizeDp: Dp = 168.dp,
    onSlice: ((Int) -> Unit)? = null
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val aoLado = maxWidth >= sizeDp + 230.dp
        if (aoLado) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DonutChart(slices, centerValue, centerTitle, sizeDp = sizeDp, onSlice = onSlice)
                Spacer(Modifier.width(14.dp))
                ChartLegend(legendSlices, Modifier.weight(1f), onSlice)
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                DonutChart(slices, centerValue, centerTitle, sizeDp = sizeDp, onSlice = onSlice)
                Spacer(Modifier.height(12.dp))
                ChartLegend(legendSlices, Modifier.fillMaxWidth(), onSlice)
            }
        }
    }
}

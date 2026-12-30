package app.updriver.ui.components

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import app.updriver.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.updriver.core.LatLng
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polyline
import kotlin.math.roundToInt

@Composable
fun RouteMap(points: List<LatLng>, live: Boolean, dark: Boolean, modifier: Modifier = Modifier) {
    // osmdroid não roda no layoutlib do Android Studio: no preview mostra um placeholder.
    if (LocalInspectionMode.current) {
        Box(modifier.background(Color(if (dark) 0xFF101820 else 0xFFE8EEF2))) {
            Text(
                stringResource(R.string.map_route_line, points.size),
                modifier = Modifier.align(Alignment.Center),
                color = Color(if (dark) 0xFF5B7080 else 0xFF7A8C99),
                fontSize = 12.sp
            )
        }
        return
    }
    val context = LocalContext.current
    val mapView = remember {
        MapView(context).apply {
            setTileSource(org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(15.5)
            controller.setCenter(GeoPoint(-23.5614, -46.6559))
            minZoomLevel = 4.0
        }
    }
    DisposableEffect(mapView) {
        onDispose { mapView.onDetach() }
    }
    val lastCount = remember { intArrayOf(-1) }
    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { mv ->
            mv.overlays.clear()
            val filter = if (dark) {
                ColorMatrixColorFilter(
                    ColorMatrix(
                        floatArrayOf(
                            -1f, 0f, 0f, 0f, 255f,
                            0f, -1f, 0f, 0f, 255f,
                            0f, 0f, -1f, 0f, 255f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            } else null
            mv.overlayManager.tilesOverlay.setColorFilter(filter)
            if (points.isNotEmpty()) {
                val geo = points.map { GeoPoint(it.lat, it.lng) }
                val poly = Polyline().apply {
                    outlinePaint.color = android.graphics.Color.parseColor("#10C98F")
                    outlinePaint.strokeWidth = 11f
                    outlinePaint.isAntiAlias = true
                    setPoints(geo)
                }
                mv.overlays.add(poly)
                mv.overlays.add(object : Overlay() {
                    override fun draw(canvas: android.graphics.Canvas, map: MapView, shadow: Boolean) {
                        if (shadow) return
                        val pj = map.projection
                        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                        val first = pj.toPixels(geo.first(), null)
                        paint.color = android.graphics.Color.parseColor("#2EE6A8")
                        canvas.drawCircle(first.x.toFloat(), first.y.toFloat(), 13f, paint)
                        paint.color = android.graphics.Color.parseColor("#04120C")
                        canvas.drawCircle(first.x.toFloat(), first.y.toFloat(), 6f, paint)
                        val last = pj.toPixels(geo.last(), null)
                        val endColor = if (live) "#22D3EE" else "#E5484D"
                        if (live) {
                            paint.color = android.graphics.Color.parseColor("#3322D3EE")
                            canvas.drawCircle(last.x.toFloat(), last.y.toFloat(), 26f, paint)
                        }
                        paint.color = android.graphics.Color.parseColor(endColor)
                        canvas.drawCircle(last.x.toFloat(), last.y.toFloat(), 13f, paint)
                        paint.color = android.graphics.Color.WHITE
                        canvas.drawCircle(last.x.toFloat(), last.y.toFloat(), 5f, paint)
                    }
                })
                if (live) {
                    mv.controller.animateTo(geo.last())
                } else if (geo.size != lastCount[0]) {
                    lastCount[0] = geo.size
                    val box = BoundingBox.fromGeoPointsSafe(geo)
                    mv.post {
                        mv.zoomToBoundingBox(box.increaseByScale(1.35f), false, 48)
                    }
                }
            }
            mv.invalidate()
        }
    )
}
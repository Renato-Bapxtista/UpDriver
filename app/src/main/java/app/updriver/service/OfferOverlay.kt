package app.updriver.service
import app.updriver.R
import androidx.compose.ui.res.stringResource
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

// Semáforo sobre a tela da plataforma: janela do próprio serviço de acessibilidade,
// sem permissão de sobreposição. Texto sem "R$", "min" ou parênteses para não contaminar o OCR.
object OfferOverlay {
    private val handler = Handler(Looper.getMainLooper())
    private var view: View? = null
    private val hide = Runnable { dismiss() }

    fun show(context: Context, value: Double, perKm: Double, perHour: Double, profit: Double, good: Boolean, noShift: Boolean = false) {
        handler.post {
            dismiss()
            val wm = context.getSystemService(WindowManager::class.java) ?: return@post
            val signal = if (good) Color.parseColor("#10C98F") else Color.parseColor("#E5484D")
            val ink = Color.parseColor("#03271D")
            val density = context.resources.displayMetrics.density
            fun dp(v: Int) = (v * density).toInt()
            fun n(v: Double) = String.format(Locale("pt", "BR"), "%.2f", v)

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    setColor(signal)
                }
                setPadding(dp(20), dp(14), dp(20), dp(14))
                setOnClickListener { dismiss() }
            }
            val title = TextView(context).apply {
                text = context.getString(if (good) R.string.overlay_accept else R.string.overlay_refuse) + " · " + n(value)
                setTextColor(ink)
                textSize = 22f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            val detail = TextView(context).apply {
                text = context.getString(R.string.overlay_detail, n(perKm), n(perHour), n(profit))
                setTextColor(ink)
                textSize = 15f
            }
            root.addView(title)
            root.addView(detail)
            if (noShift) {
                root.addView(TextView(context).apply {
                    text = context.getString(R.string.overlay_no_shift)
                    setTextColor(ink)
                    textSize = 12f
                })
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = dp(28)
            }
            runCatching { wm.addView(root, params) }.onSuccess {
                view = root
                handler.postDelayed(hide, 8000)
            }
        }
    }

    fun refresh() {
        handler.removeCallbacks(hide)
        if (view != null) handler.postDelayed(hide, 8000)
    }

    fun dismiss() {
        handler.removeCallbacks(hide)
        val v = view ?: return
        view = null
        runCatching {
            (v.context.getSystemService(WindowManager::class.java))?.removeView(v)
        }
    }
}
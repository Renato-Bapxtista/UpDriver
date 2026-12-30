package app.updriver.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.updriver.MainActivity
import app.updriver.R
import app.updriver.UpDriverApp
import app.updriver.ui.Res
import app.updriver.ui.theme.statusLabelId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class ShiftService : Service() {
    companion object {
        const val ACTION_TOGGLE_PAUSE = "app.updriver.TOGGLE_PAUSE"
        // Id estável: já foi o texto do rótulo, que mudava com o idioma e criava canal fantasma.
        const val CHANNEL_ID = "shift"
        private const val NOTIF_ID = 42

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, ShiftService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ShiftService::class.java))
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var lastNotifSec = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val engine = (application as UpDriverApp).engine
        if (intent?.action == ACTION_TOGGLE_PAUSE) {
            val s = engine.state.value
            if (s != null) engine.setStatus(if (s.status == "pausado") "online" else "pausado")
        }
        val initial = buildNotification(engine.state.value?.km ?: 0.0, engine.state.value?.totalSec ?: 0, engine.state.value?.status ?: "online")
        ServiceCompat.startForeground(
            this, NOTIF_ID, initial,
            if (android.os.Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        )
        scope.launch {
            engine.state.collect { s ->
                if (s == null) {
                    ServiceCompat.stopForeground(this@ShiftService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@collect
                }
                val bucket = s.totalSec / 5
                if (bucket != lastNotifSec) {
                    lastNotifSec = bucket
                    val nm = getSystemService(NotificationManager::class.java)
                    nm.notify(NOTIF_ID, buildNotification(s.km, s.totalSec, s.status))
                }
            }
        }
        return START_STICKY
    }

    private fun buildNotification(km: Double, totalSec: Int, status: String): android.app.Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggle = PendingIntent.getService(
            this, 1, Intent(this, ShiftService::class.java).setAction(ACTION_TOGGLE_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val statusLabel = getString(statusLabelId(status))
        val toggleLabel = getString(if (status == "pausado") R.string.notif_resume else R.string.notif_pause)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(getString(R.string.notif_shift_title))
            .setContentText(
                getString(R.string.notif_body, statusLabel, Res.km(this, km), Res.dur(this, totalSec))
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, toggleLabel, toggle)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
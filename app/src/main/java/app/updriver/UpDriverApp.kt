package app.updriver

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import app.updriver.core.ShiftEngine
import app.updriver.data.AppDatabase
import app.updriver.data.Prefs
import app.updriver.data.Repo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration

class UpDriverApp : Application() {
    lateinit var prefs: Prefs
        private set
    lateinit var repo: Repo
        private set
    lateinit var engine: ShiftEngine
        private set
    lateinit var sync: app.updriver.core.SyncManager
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        app.updriver.core.OfferShots.dir = java.io.File(filesDir, "offer_shots").apply { mkdirs() }
        val db = AppDatabase.build(this)
        repo = Repo(db, prefs.deviceId)
        engine = ShiftEngine(this, repo, appScope)
        sync = app.updriver.core.SyncManager(this, repo, prefs, appScope)

        Configuration.getInstance().load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = packageName
        Configuration.getInstance().osmdroidBasePath = cacheDir
        Configuration.getInstance().osmdroidTileCache = java.io.File(cacheDir, "tiles")

        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                getString(R.string.shift_channel),
                "Turno em andamento",
                NotificationManager.IMPORTANCE_LOW
            )
            channel.description = "Mostra km e tempo do turno ativo"
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        appScope.launch {
            app.updriver.core.OfferShots.sweep()
            repo.demo.seedIfEmpty(prefs)
            repo.offers.repairImplausibleKm()
            repo.offers.mergeDuplicateOffers()
            repo.costs.reconcileAllCosts()
            repo.actorGid = repo.users.userById(prefs.state.value.currentUserId)?.gid ?: ""
            repo.journal.stampLegacyJournal()
            repo.journal.baselineJournal(prefs.longMap("syncCursors").values.maxOrNull() ?: 0L)
            engine.resume()
        }
    }
}
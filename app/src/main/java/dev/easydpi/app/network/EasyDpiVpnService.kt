package dev.easydpi.app.network

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import dev.easydpi.app.MainActivity
import dev.easydpi.app.R
import dev.easydpi.app.controller.ConnectionController
import dev.easydpi.app.data.SettingsRepository
import dev.easydpi.app.data.defaultProfiles
import dev.easydpi.app.data.platformDomains
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class EasyDpiVpnService : VpnService() {
    companion object {
        const val ACTION_START = "dev.easydpi.app.START"
        const val ACTION_STOP = "dev.easydpi.app.STOP"
        private const val CHANNEL = "tunnel"
        private const val NOTIFICATION_ID = 1
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var controller: ConnectionController

    override fun onCreate() {
        super.onCreate()
        controller = ConnectionController(ByeDpiHevEngine(applicationContext))
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "EasyDPI tunnel", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) stopTunnel() else startTunnel()
        return START_NOT_STICKY
    }

    private fun startTunnel() {
        EngineRuntime.log("step: service start")
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } catch (e: Exception) {
            EngineRuntime.log("error: foreground service refused: ${e.javaClass.simpleName}: ${e.message}")
            EngineRuntime.status.value = EngineStatus.Failed(e.message ?: "foreground service refused")
            stopSelf()
            return
        }
        scope.launch {
            val repo = SettingsRepository(applicationContext)
            val settings = repo.settings.first()
            val profile = repo.profiles.first().firstOrNull { it.id == settings.defaultProfileId } ?: defaultProfiles.first()
            val platforms = repo.enabledPlatforms.first()
            val domains = platforms.flatMap { platformDomains[it].orEmpty() } + repo.hosts.first().map { it.hostname }
            val config = EngineConfig(
                profileId = profile.id,
                byedpiArgs = profile.args.trim().split(Regex("\\s+")).filter { it.isNotEmpty() },
                enabledPlatforms = platforms,
                dnsMode = settings.dnsMode,
                customDns = settings.customDns,
                scope = settings.scope,
                quic = settings.quic,
                domains = domains
            )
            controller.start(config) { establish() }
            if (EngineRuntime.status.value !is EngineStatus.Running) {
                ServiceCompat.stopForeground(this@EasyDpiVpnService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun stopTunnel() {
        scope.launch {
            controller.stop()
            ServiceCompat.stopForeground(this@EasyDpiVpnService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun establish(): ParcelFileDescriptor? {
        val b = Builder()
            .setSession("EasyDPI")
            .setMtu(ByeDpiHevEngine.MTU)
            .addAddress(ByeDpiHevEngine.TUN_V4, 32)
            .addAddress(ByeDpiHevEngine.TUN_V6, 128)
            .addRoute("0.0.0.0", 0)
            .addRoute("::", 0)
            .addDnsServer(ByeDpiHevEngine.DNS_V4)
        // ByeDPI runs in this app's UID; it must reach the real network directly.
        runCatching { b.addDisallowedApplication(packageName) }
        return b.establish()
    }

    private fun notification() = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_dot)
        .setContentTitle("EasyDPI")
        .setContentText("DPI bypass tunnel")
        .setOngoing(true)
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE))
        .addAction(0, "Stop", PendingIntent.getService(this, 1,
            Intent(this, EasyDpiVpnService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE))
        .build()

    override fun onRevoke() { stopTunnel() }

    override fun onDestroy() {
        scope.cancel()
        if (EngineRuntime.status.value != EngineStatus.Stopped) {
            CoroutineScope(Dispatchers.IO).launch { controller.stop() }
        }
        super.onDestroy()
    }
}

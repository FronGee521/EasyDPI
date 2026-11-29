package dev.easydpi.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.easydpi.app.network.EasyDpiVpnService
import dev.easydpi.app.network.EngineRuntime
import dev.easydpi.app.ui.EasyDpiApp
import dev.easydpi.app.ui.EasyDpiViewModel
import dev.easydpi.app.ui.Ui

class MainActivity : ComponentActivity() {
    private val vpnConsent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) launchService() else EngineRuntime.log("vpn: permission was not granted")
    }
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        requestVpn() // the tunnel works without the notification permission
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            val vm: EasyDpiViewModel = viewModel()
            Surface(Modifier.fillMaxSize(), color = Ui.BG) {
                EasyDpiApp(vm, onStart = ::startTunnel, onStop = ::stopTunnel, onExit = { finish() })
            }
        }
    }

    private fun startTunnel() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else requestVpn()
    }

    private fun requestVpn() {
        val consent = VpnService.prepare(this)
        if (consent != null) vpnConsent.launch(consent) else launchService()
    }

    private fun launchService() {
        ContextCompat.startForegroundService(this,
            Intent(this, EasyDpiVpnService::class.java).setAction(EasyDpiVpnService.ACTION_START))
    }

    private fun stopTunnel() {
        startService(Intent(this, EasyDpiVpnService::class.java).setAction(EasyDpiVpnService.ACTION_STOP))
    }
}

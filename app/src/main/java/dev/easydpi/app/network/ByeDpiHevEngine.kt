package dev.easydpi.app.network

import android.content.Context
import android.os.ParcelFileDescriptor
import hev.htproxy.TProxyService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

/**
 * Data path:  apps -> TUN -> hev-socks5-tunnel (JNI) -> 127.0.0.1:PORT -> ByeDPI (child process) -> network
 * The app's own UID is excluded from the VPN, so ByeDPI's outgoing sockets bypass the TUN.
 */
class ByeDpiHevEngine(private val context: Context) : NetworkEngine {
    companion object {
        const val PORT = 1080
        const val TUN_V4 = "198.18.0.1"
        const val TUN_V6 = "fc00::1"
        const val DNS_V4 = "198.18.0.2"
        const val MTU = 8500
        private const val BYEDPI = "libbyedpi.so"

        fun missingComponents(context: Context): List<String> = buildList {
            if (!File(context.applicationInfo.nativeLibraryDir, BYEDPI).exists()) add(BYEDPI)
            if (!TProxyService.available) add("libhev-socks5-tunnel.so")
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var proc: Process? = null
    private var pump: Job? = null
    private var tun: ParcelFileDescriptor? = null
    private var tunnelStarted = false

    override suspend fun start(config: EngineConfig, establishTun: () -> ParcelFileDescriptor?) =
        withContext(Dispatchers.IO) {
            val missing = missingComponents(context)
            if (missing.isNotEmpty()) {
                throw EngineNotConfigured("Missing native components: ${missing.joinToString()}. See docs/NATIVE_BUILD.md")
            }
            try {
                startProxy(config)
                val fd = establishTun() ?: error("VPN permission was revoked or the TUN could not be created")
                tun = fd
                val conf = File(context.filesDir, "hev-socks5-tunnel.yml").also { it.writeText(hevConfig()) }
                TProxyService.TProxyStartService(conf.absolutePath, fd.fd)
                tunnelStarted = true
                EngineRuntime.log("tunnel: started (mtu $MTU)")
                delay(300)
                val p = proc
                if (p == null || !p.isAlive) error("ByeDPI exited right after the tunnel started")
            } catch (t: Throwable) {
                stopInternal()
                throw t
            }
        }

    private suspend fun startProxy(config: EngineConfig) {
        val exe = File(context.applicationInfo.nativeLibraryDir, BYEDPI)
        val cmd = listOf(exe.absolutePath, "--ip", "127.0.0.1", "--port", PORT.toString()) + config.byedpiArgs
        EngineRuntime.log("byedpi: ${cmd.drop(1).joinToString(" ")}")
        val p = ProcessBuilder(cmd).redirectErrorStream(true).start()
        proc = p
        pump = scope.launch {
            runCatching { p.inputStream.bufferedReader().forEachLine { EngineRuntime.log("byedpi: $it") } }
        }
        repeat(50) {                       // up to ~5 s
            if (!p.isAlive) error("ByeDPI exited with code ${p.exitValue()}")
            val ok = runCatching { Socket().use { it.connect(InetSocketAddress("127.0.0.1", PORT), 200) } }.isSuccess
            if (ok) { EngineRuntime.log("byedpi: listening on 127.0.0.1:$PORT"); return }
            delay(100)
        }
        error("ByeDPI did not start listening on port $PORT")
    }

    private fun hevConfig() = """
        tunnel:
          mtu: $MTU
          ipv4: $TUN_V4
          ipv6: '$TUN_V6'
        socks5:
          port: $PORT
          address: 127.0.0.1
        mapdns:
          address: $DNS_V4
          port: 53
          network: 100.64.0.0
          netmask: 255.192.0.0
          cache-size: 10000
        misc:
          log-level: warn
    """.trimIndent() + "\n"

    override suspend fun stop() = withContext(Dispatchers.IO) { stopInternal() }

    @Synchronized
    private fun stopInternal() {
        if (tunnelStarted) {
            runCatching { TProxyService.TProxyStopService() }
            tunnelStarted = false
        }
        runCatching { tun?.close() }
        tun = null
        proc?.let { p ->
            p.destroy()
            if (!runCatching { p.waitFor(2, TimeUnit.SECONDS) }.getOrDefault(false)) p.destroyForcibly()
        }
        proc = null
        pump?.cancel(); pump = null
    }
}

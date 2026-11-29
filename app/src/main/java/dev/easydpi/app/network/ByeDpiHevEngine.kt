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
 * hev does NOT close an externally supplied TUN fd (src/hev-socks5-tunnel.c), so we close it after stopping.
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
    private val hevLog get() = File(context.filesDir, "hev.log")

    override suspend fun start(config: EngineConfig, establishTun: () -> ParcelFileDescriptor?) =
        withContext(Dispatchers.IO) {
            val missing = missingComponents(context)
            if (missing.isNotEmpty()) {
                throw EngineNotConfigured("Missing native components: ${missing.joinToString()}. See docs/NATIVE_BUILD.md")
            }
            try {
                startProxy(config)
                EngineRuntime.log("step: proxy ready, creating TUN")
                val fd = establishTun() ?: error("VPN permission was revoked or the TUN could not be created")
                tun = fd
                val conf = File(context.filesDir, "hev-socks5-tunnel.yml").also { it.writeText(hevConfig()) }
                hevLog.delete()
                EngineRuntime.log("step: starting tunnel (fd ${fd.fd})")
                if (!TProxyService.TProxyStartService(conf.absolutePath, fd.fd)) error("hev-socks5-tunnel refused to start")
                tunnelStarted = true
                delay(500)
                if (!TProxyService.TProxyIsRunning()) error("tunnel stopped right after start")
                val p = proc
                if (p == null || !p.isAlive) error("ByeDPI exited right after the tunnel started")
                EngineRuntime.log("tunnel: running (mtu $MTU, scope ${config.scope}, quic ${config.quic})")
            } catch (t: Throwable) {
                dumpHevLog()
                stopInternal()
                throw t
            }
        }

    private fun writeHosts(config: EngineConfig): String? {
        if (config.scope != "LISTS") return null
        val domains = config.domains.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
        if (domains.isEmpty()) {
            EngineRuntime.log("scope: LISTS has no domains (enable a platform or add hosts); applying to all traffic")
            return null
        }
        return File(context.filesDir, "hosts.txt").also { it.writeText(domains.joinToString("\n") + "\n") }.absolutePath
    }

    private suspend fun startProxy(config: EngineConfig) {
        val exe = File(context.applicationInfo.nativeLibraryDir, BYEDPI)
        val args = ByeDpiArgs.build(config, PORT, writeHosts(config))
        EngineRuntime.log("byedpi: ${args.joinToString(" ")}")
        val p = ProcessBuilder(listOf(exe.absolutePath) + args).redirectErrorStream(true).start()
        proc = p
        pump = scope.launch {
            runCatching { p.inputStream.bufferedReader().forEachLine { EngineRuntime.log("byedpi: $it") } }
        }
        repeat(50) {                       // up to ~5 s
            if (!p.isAlive) error("ByeDPI exited with code ${p.exitValue()} (check the arguments in the log)")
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
          udp: 'udp'
        mapdns:
          address: $DNS_V4
          port: 53
          network: 100.64.0.0
          netmask: 255.192.0.0
          cache-size: 10000
        misc:
          log-file: ${hevLog.absolutePath}
          log-level: warn
    """.trimIndent() + "\n"

    private fun dumpHevLog() {
        runCatching { hevLog.readLines().takeLast(15).forEach { EngineRuntime.log("hev: $it") } }
    }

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

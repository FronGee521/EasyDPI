package dev.easydpi.app.network

import android.content.Context
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.URL
import java.util.concurrent.TimeUnit

data class ScanResult(val args: String, val ok: Int, val total: Int, val error: String? = null)
data class ScanState(
    val running: Boolean = false, val done: Int = 0, val total: Int = 0,
    val current: String = "", val results: List<ScanResult> = emptyList()
)

object ScanRuntime { val state = MutableStateFlow(ScanState()) }

/** Starter ByeDPI argument sets. Unknown/invalid ones simply fail and are shown as errors. */
object StrategyCandidates {
    val list = listOf(
        "", // baseline: no desync, shows what already works
        "--disorder 1", "--disorder 1+s", "--disorder 3",
        "--split 1", "--split 1+s", "--split 2",
        "--oob 1", "--oob 1+s",
        "--tlsrec 1+s", "--tlsrec 3+h",
        "--split 1+s --tlsrec 1+s", "--disorder 1 --tlsrec 1+s", "--disorder 1+s --tlsrec 1+s",
        "--oob 1 --tlsrec 1+s", "--split 3+s --tlsrec 3+s",
        "--fake -1 --ttl 8", "--fake -1 --ttl 5", "--fake 1 --ttl 8",
        "--fake -1 --ttl 8 --tlsrec 1+s", "--fake -1 --ttl 8 --disorder 1+s", "--fake -1 --ttl 6 --split 1+s"
    )
}

/**
 * For each candidate: start ByeDPI on its own port, fetch HTTPS HEAD of every probe host through
 * its SOCKS5 port, count hosts that answered. Any HTTP status counts (TLS + HTTP reached the server).
 * Note: if DNS itself is poisoned, even the baseline and every strategy will fail.
 */
class StrategyScanner(private val context: Context) {
    private val port = 1081

    suspend fun run(hosts: List<String>) = withContext(Dispatchers.IO) {
        val exe = File(context.applicationInfo.nativeLibraryDir, "libbyedpi.so")
        if (!exe.exists()) { EngineRuntime.log("scan: libbyedpi.so is missing (docs/NATIVE_BUILD.md)"); return@withContext }
        val list = StrategyCandidates.list
        ScanRuntime.state.value = ScanState(true, 0, list.size)
        EngineRuntime.log("scan: ${list.size} strategies x ${hosts.size} hosts")
        try {
            for ((i, args) in list.withIndex()) {
                ensureActive()
                ScanRuntime.state.update { it.copy(current = args.ifBlank { "(no bypass)" }, done = i) }
                val r = test(exe, args, hosts)
                ScanRuntime.state.update { it.copy(results = (it.results + r).sortedByDescending { x -> x.ok }) }
            }
            EngineRuntime.log("scan: finished")
        } finally {
            ScanRuntime.state.update { it.copy(running = false, current = "", done = it.results.size) }
        }
    }

    private suspend fun test(exe: File, args: String, hosts: List<String>): ScanResult = coroutineScope {
        val cmd = listOf(exe.absolutePath, "--ip", "127.0.0.1", "--port", port.toString()) +
            args.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val p = try { ProcessBuilder(cmd).redirectErrorStream(true).start() }
        catch (e: Exception) { return@coroutineScope ScanResult(args, 0, hosts.size, e.message ?: "start failed") }
        val drain = launch(Dispatchers.IO) {
            runCatching { val b = ByteArray(1024); while (p.inputStream.read(b) >= 0) { } }
        }
        try {
            var ready = false
            repeat(20) {
                if (ready || !p.isAlive) return@repeat
                ready = runCatching { Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 200) } }.isSuccess
                if (!ready) delay(100)
            }
            if (!ready) return@coroutineScope ScanResult(args, 0, hosts.size, "ByeDPI did not start (bad arguments?)")
            val oks = hosts.map { h -> async(Dispatchers.IO) { probe(h) } }.awaitAll()
            ScanResult(args, oks.count { it }, hosts.size)
        } finally {
            drain.cancel()
            p.destroy()
            if (!runCatching { p.waitFor(1, TimeUnit.SECONDS) }.getOrDefault(false)) p.destroyForcibly()
        }
    }

    private fun probe(host: String): Boolean = try {
        val proxy = Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", port))
        val c = URL("https://$host/").openConnection(proxy) as HttpURLConnection
        c.connectTimeout = 4000; c.readTimeout = 4000
        c.instanceFollowRedirects = false; c.requestMethod = "HEAD"
        c.responseCode
        c.disconnect(); true
    } catch (_: Exception) { false }
}

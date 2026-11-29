package dev.easydpi.app.network

/**
 * Builds the ByeDPI command line. Every form below was run against upstream ciadpi (see docs/NATIVE_BUILD.md).
 *  ALL   : <strategy>
 *  LISTS : --hosts <file> <strategy> --auto=none     (strategy only for listed domains, rest passes untouched)
 *  AUTO  : --auto=torst -T 3 <strategy>               (strategy only after a reset/timeout is detected)
 * QUIC: BLOCK adds -U (UDP associate refused, apps fall back to TCP); FAKE adds --udp-fake 3; PASS relays UDP as is.
 */
object ByeDpiArgs {
    fun build(config: EngineConfig, port: Int, hostsFile: String?): List<String> {
        val out = mutableListOf("--ip", "127.0.0.1", "--port", port.toString())
        if (config.quic == "BLOCK") out += "-U"
        val strategy = config.byedpiArgs.toMutableList()
        if (config.quic == "FAKE") strategy += listOf("--udp-fake", "3")
        if (strategy.isEmpty()) return out
        when {
            config.scope == "LISTS" && hostsFile != null -> { out += listOf("--hosts", hostsFile); out += strategy; out += "--auto=none" }
            config.scope == "AUTO" -> { out += listOf("--auto=torst", "-T", "3"); out += strategy }
            else -> out += strategy
        }
        return out
    }
}

package dev.easydpi.app.network

import android.os.ParcelFileDescriptor

data class EngineConfig(
    val profileId: String,
    val byedpiArgs: List<String>,
    val enabledPlatforms: Set<String>,
    val dnsMode: String,
    val customDns: String,
    val scope: String,
    val quic: String,
    val domains: List<String>
)

sealed interface EngineStatus {
    data object Stopped : EngineStatus
    data object Starting : EngineStatus
    data object Running : EngineStatus
    data object Stopping : EngineStatus
    data class Failed(val reason: String) : EngineStatus
}

/**
 * Boundary between the Android service and the native engine.
 * [start] must bring the local proxy up and confirm it accepts connections BEFORE
 * it calls [establishTun], so no routes are installed while nothing can forward traffic.
 * [stop] must be idempotent and release everything it owns (processes, TUN fd).
 */
interface NetworkEngine {
    suspend fun start(config: EngineConfig, establishTun: () -> ParcelFileDescriptor?)
    suspend fun stop()
}

class EngineNotConfigured(message: String) : IllegalStateException(message)

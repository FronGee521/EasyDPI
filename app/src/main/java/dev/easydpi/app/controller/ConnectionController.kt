package dev.easydpi.app.controller

import android.os.ParcelFileDescriptor
import dev.easydpi.app.network.*

/** Explicit state machine. RUNNING is only reported after the engine returned from start(). */
class ConnectionController(private val engine: NetworkEngine) {
    private val status get() = EngineRuntime.status

    suspend fun start(config: EngineConfig, establishTun: () -> ParcelFileDescriptor?) {
        if (status.value == EngineStatus.Starting || status.value == EngineStatus.Running) return
        status.value = EngineStatus.Starting
        try {
            engine.start(config, establishTun)
            status.value = EngineStatus.Running
        } catch (t: Throwable) {
            val reason = t.message ?: "Startup failed"
            EngineRuntime.log("error: $reason")
            status.value = EngineStatus.Failed(reason)
        }
    }

    suspend fun stop() {
        if (status.value == EngineStatus.Stopped) return
        status.value = EngineStatus.Stopping
        try {
            engine.stop()
            status.value = EngineStatus.Stopped
            EngineRuntime.log("tunnel: stopped")
        } catch (t: Throwable) {
            status.value = EngineStatus.Failed(t.message ?: "Shutdown failed")
        }
    }
}

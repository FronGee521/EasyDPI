package dev.easydpi.app.controller

import android.os.ParcelFileDescriptor
import dev.easydpi.app.network.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Serializes lifecycle operations. A stop requested while startup is in progress waits
 * for startup cleanup to finish, instead of racing the engine's TUN/process ownership.
 */
class ConnectionController(private val engine: NetworkEngine) {
    private val lifecycleMutex = Mutex()
    private val status get() = EngineRuntime.status

    suspend fun start(config: EngineConfig, establishTun: () -> ParcelFileDescriptor?) {
        lifecycleMutex.withLock {
            if (status.value == EngineStatus.Starting || status.value == EngineStatus.Running) return
            status.value = EngineStatus.Starting
            try {
                engine.start(config, establishTun)
                status.value = EngineStatus.Running
            } catch (cancelled: CancellationException) {
                // Cancellation must propagate to the service/caller. The engine is
                // responsible for releasing partially-created native resources.
                status.value = EngineStatus.Stopped
                throw cancelled
            } catch (t: Throwable) {
                val reason = t.message ?: "Startup failed"
                EngineRuntime.log("error: $reason")
                status.value = EngineStatus.Failed(reason)
            }
        }
    }

    suspend fun stop() {
        lifecycleMutex.withLock {
            if (status.value == EngineStatus.Stopped) return
            status.value = EngineStatus.Stopping
            try {
                engine.stop()
                status.value = EngineStatus.Stopped
                EngineRuntime.log("tunnel: stopped")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (t: Throwable) {
                status.value = EngineStatus.Failed(t.message ?: "Shutdown failed")
            }
        }
    }
}

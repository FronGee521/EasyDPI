package dev.easydpi.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.easydpi.app.data.*
import dev.easydpi.app.network.EngineRuntime
import dev.easydpi.app.network.NetworkDiagnostics
import dev.easydpi.app.network.StrategyScanner
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class EasyDpiViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = SettingsRepository(app)
    private val diagnostics = NetworkDiagnostics(app)

    val version: String = runCatching {
        app.packageManager.getPackageInfo(app.packageName, 0).versionName
    }.getOrNull() ?: "?"

    val settings = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())
    val enabledPlatforms = repo.enabledPlatforms.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    val hosts = repo.hosts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val profiles = repo.profiles.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), defaultProfiles)

    /** Writes the result into the log screen instead of keeping separate UI state. */
    fun runDiagnostics() {
        viewModelScope.launch {
            EngineRuntime.log("check: running")
            val r = diagnostics.inspect("example.com")
            EngineRuntime.log("check: network=${r.networkAvailable} validated=${r.validatedInternet} transport=${r.transport}")
            EngineRuntime.log("check: dns example.com=${r.dnsResolved}")
            EngineRuntime.log("check: ${r.detail}")
        }
    }
    private var scanJob: Job? = null
    fun startScan() {
        if (scanJob?.isActive == true) return
        val hosts = (enabledPlatforms.value.flatMap { platformHosts[it].orEmpty() } + this.hosts.value.map { it.hostname })
            .distinct().ifEmpty { platformHosts.getValue("youtube") }
        scanJob = viewModelScope.launch { StrategyScanner(getApplication()).run(hosts) }
    }
    fun stopScan() { scanJob?.cancel() }
    fun clearLogs() = EngineRuntime.clearLogs()
    fun updateSettings(f: (AppSettings) -> AppSettings) { viewModelScope.launch { repo.updateSettings(f) } }
    fun setPlatform(id: String, enabled: Boolean) { viewModelScope.launch { repo.setPlatform(id, enabled) } }
    fun addHost(host: String) { viewModelScope.launch { repo.addHost(host) } }
    fun removeHost(host: String) { viewModelScope.launch { repo.removeHost(host) } }
    fun saveProfile(profile: StrategyProfile) { viewModelScope.launch { repo.saveProfile(profile) } }
    fun removeProfile(id: String) { viewModelScope.launch { repo.removeProfile(id) } }
}

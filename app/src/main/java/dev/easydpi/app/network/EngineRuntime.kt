package dev.easydpi.app.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Process-wide state shared by the VPN service and the UI (same process). */
object EngineRuntime {
    val status = MutableStateFlow<EngineStatus>(EngineStatus.Stopped)
    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs = _logs.asStateFlow()

    fun log(line: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        _logs.update { (it + "$time $line").takeLast(400) }
    }
    fun clearLogs() { _logs.value = emptyList() }
}

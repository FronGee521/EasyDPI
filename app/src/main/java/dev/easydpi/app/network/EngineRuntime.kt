package dev.easydpi.app.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Process-wide state shared by the VPN service and the UI (same process).
 * Lines are also appended to session.log so a crash leaves a trail; the next launch shows it as "prev>".
 */
object EngineRuntime {
    val status = MutableStateFlow<EngineStatus>(EngineStatus.Stopped)
    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs = _logs.asStateFlow()
    @Volatile private var dir: File? = null

    fun attach(filesDir: File) {
        dir = filesDir
        val session = File(filesDir, "session.log")
        val previous = File(filesDir, "previous.log")
        runCatching {
            if (session.exists() && session.readText().contains("step:")) session.copyTo(previous, overwrite = true)
            session.writeText("")
            if (previous.exists()) previous.readLines().takeLast(80).forEach { addPrevious("prev> $it") }
            val crash = File(filesDir, "crash.txt")
            if (crash.exists()) crash.readLines().take(30).forEach { addPrevious("crash> $it") }
        }
    }

    fun addPrevious(line: String) { _logs.update { (it + line).takeLast(400) } }

    fun log(line: String) {
        val entry = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()) + " " + line
        _logs.update { (it + entry).takeLast(400) }
        runCatching { dir?.let { File(it, "session.log").appendText(entry + "\n") } }
    }

    fun clearLogs() {
        _logs.value = emptyList()
        dir?.let { d -> listOf("previous.log", "crash.txt").forEach { File(d, it).delete() } }
    }
}

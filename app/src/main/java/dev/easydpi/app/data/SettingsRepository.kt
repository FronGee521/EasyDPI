package dev.easydpi.app.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import android.util.Base64
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore(name = "easydpi")
class SettingsRepository(private val context: Context) {
    private object K {
        val lang = stringPreferencesKey("lang")
        val dnsMode = stringPreferencesKey("dns_mode")
        val dns = stringPreferencesKey("dns")
        val auto = booleanPreferencesKey("auto")
        val profile = stringPreferencesKey("profile")
        val scope = stringPreferencesKey("scope")
        val quic = stringPreferencesKey("quic")
        val platforms = stringSetPreferencesKey("platforms")
        val hosts = stringSetPreferencesKey("hosts")
        val profiles = stringSetPreferencesKey("profiles")
    }
    val settings: Flow<AppSettings> = context.store.data.map { p ->
        AppSettings(p[K.lang] ?: "RU", p[K.dnsMode] ?: "SYSTEM",
            p[K.dns] ?: "", p[K.auto] ?: false, p[K.profile] ?: "default",
            p[K.scope] ?: "ALL", p[K.quic] ?: "BLOCK")
    }
    val enabledPlatforms: Flow<Set<String>> = context.store.data.map {
        it[K.platforms] ?: defaultPlatforms.filter { e -> e.enabled }.map { e -> e.id }.toSet()
    }
    val hosts: Flow<List<HostEntry>> = context.store.data.map { p ->
        (p[K.hosts] ?: emptySet()).sorted().map { HostEntry(it) }
    }
    val profiles: Flow<List<StrategyProfile>> = context.store.data.map { p ->
        val parsed = (p[K.profiles] ?: emptySet()).mapNotNull(::decodeProfile)
        (if (parsed.isEmpty()) defaultProfiles else parsed).sortedBy { it.name.lowercase() }
    }
    suspend fun updateSettings(f: (AppSettings) -> AppSettings) {
        context.store.edit { p ->
            val old = AppSettings(p[K.lang] ?: "RU", p[K.dnsMode] ?: "SYSTEM",
                p[K.dns] ?: "", p[K.auto] ?: false, p[K.profile] ?: "default",
            p[K.scope] ?: "ALL", p[K.quic] ?: "BLOCK")
            val n = f(old)
            p[K.lang] = n.language; p[K.dnsMode] = n.dnsMode
            p[K.dns] = n.customDns; p[K.auto] = n.autoStart
            p[K.profile] = n.defaultProfileId
            p[K.scope] = n.scope; p[K.quic] = n.quic
        }
    }
    suspend fun setPlatform(id: String, enabled: Boolean) {
        context.store.edit { p ->
            val current = (p[K.platforms] ?: defaultPlatforms.filter { it.enabled }.map { it.id }.toSet()).toMutableSet()
            if (enabled) current.add(id) else current.remove(id)
            p[K.platforms] = current
        }
    }
    suspend fun addHost(host: String) {
        context.store.edit { p ->
            val next = (p[K.hosts] ?: emptySet()).toMutableSet()
            next.add(host.lowercase())
            p[K.hosts] = next
        }
    }
    suspend fun removeHost(host: String) {
        context.store.edit { p ->
            p[K.hosts] = (p[K.hosts] ?: emptySet()) - host
        }
    }
    suspend fun saveProfile(profile: StrategyProfile) {
        context.store.edit { p ->
            val next = (p[K.profiles] ?: setOf(encodeProfile(defaultProfiles.first())))
                .filterNot { decodeProfile(it)?.id == profile.id }.toMutableSet()
            next.add(encodeProfile(profile))
            p[K.profiles] = next
        }
    }
    suspend fun removeProfile(id: String) {
        if (id == "default") return
        context.store.edit { p ->
            p[K.profiles] = (p[K.profiles] ?: emptySet()).filterNot { decodeProfile(it)?.id == id }.toSet()
            if (p[K.profile] == id) p[K.profile] = "default"
        }
    }

    // Versioned Base64 format safely stores names/arguments containing separators or non-Latin text.
    // The legacy pipe-separated format remains readable so existing user profiles are preserved.
    private fun encodeProfile(p: StrategyProfile): String {
        fun enc(value: String) = Base64.encodeToString(
            value.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return "v2.${enc(p.id)}.${enc(p.name)}.${enc(p.args)}"
    }

    private fun decodeProfile(raw: String): StrategyProfile? {
        if (raw.startsWith("v2.")) {
            return runCatching {
                val parts = raw.split(".")
                require(parts.size == 4)
                fun dec(value: String) = String(
                    Base64.decode(value, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING),
                    Charsets.UTF_8
                )
                StrategyProfile(dec(parts[1]), dec(parts[2]),
                    dec(parts[3]).ifBlank { DEFAULT_BYEDPI_ARGS })
            }.getOrNull()
        }
        val parts = raw.split("|", limit = 3)
        if (parts.size < 2) return null
        return StrategyProfile(
            parts[0], parts[1],
            parts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: DEFAULT_BYEDPI_ARGS
        )
    }
}

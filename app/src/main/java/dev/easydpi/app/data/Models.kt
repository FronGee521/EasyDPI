package dev.easydpi.app.data

data class AppSettings(
    val language: String = "EN",
    val dnsMode: String = "SYSTEM",
    val customDns: String = "",
    val autoStart: Boolean = false,
    val defaultProfileId: String = "default"
)

data class PlatformEntry(val id: String, val displayName: String, val enabled: Boolean)
const val DEFAULT_BYEDPI_ARGS = "--disorder 1 --tlsrec 1+s"

/** [args] are ByeDPI command-line options. This starter strategy is NOT tuned for any ISP. */
data class StrategyProfile(val id: String, val name: String, val args: String = DEFAULT_BYEDPI_ARGS)
data class HostEntry(val hostname: String, val note: String = "")

val defaultPlatforms = listOf(
    PlatformEntry("youtube", "YouTube", true),
    PlatformEntry("discord", "Discord", true),
    PlatformEntry("telegram", "Telegram", true),
    PlatformEntry("instagram", "Instagram", false),
    PlatformEntry("x", "X", false)
)
val defaultProfiles = listOf(StrategyProfile("default", "Default", DEFAULT_BYEDPI_ARGS))

/** Probe targets per platform list, used by the strategy scanner. */
val platformHosts = mapOf(
    "youtube" to listOf("www.youtube.com", "i.ytimg.com"),
    "discord" to listOf("discord.com", "gateway.discord.gg"),
    "telegram" to listOf("web.telegram.org", "telegram.org"),
    "instagram" to listOf("www.instagram.com"),
    "x" to listOf("x.com")
)

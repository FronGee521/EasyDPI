package dev.easydpi.app.data

data class AppSettings(
    val language: String = "RU",
    val dnsMode: String = "SYSTEM",
    val customDns: String = "",
    val autoStart: Boolean = false,
    val defaultProfileId: String = "default",
    /** ALL = strategy on all traffic, LISTS = only enabled platforms + custom hosts, AUTO = only after a block is detected. */
    val scope: String = "ALL",
    /** BLOCK = drop UDP so apps fall back to TCP, PASS = relay UDP untouched, FAKE = relay UDP with fake packets. */
    val quic: String = "BLOCK"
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

/** Hosts fetched by the strategy scanner (one HTTPS request each). */
val platformHosts = mapOf(
    "youtube" to listOf("www.youtube.com", "redirector.googlevideo.com", "i.ytimg.com"),
    "discord" to listOf("discord.com", "gateway.discord.gg"),
    "telegram" to listOf("web.telegram.org", "telegram.org"),
    "instagram" to listOf("www.instagram.com"),
    "x" to listOf("x.com")
)

/** Domain suffixes handed to ByeDPI --hosts (a suffix matches its subdomains). Lowercase only. */
val platformDomains = mapOf(
    "youtube" to listOf("youtube.com", "youtu.be", "googlevideo.com", "ytimg.com", "ggpht.com", "youtubei.googleapis.com"),
    "discord" to listOf("discord.com", "discord.gg", "discordapp.com", "discordapp.net", "discord.media", "discordcdn.com"),
    "telegram" to listOf("telegram.org", "t.me", "telegram.me", "telegra.ph", "telesco.pe", "cdn-telegram.org"),
    "instagram" to listOf("instagram.com", "cdninstagram.com", "fbcdn.net", "facebook.com"),
    "x" to listOf("x.com", "twitter.com", "twimg.com", "t.co")
)

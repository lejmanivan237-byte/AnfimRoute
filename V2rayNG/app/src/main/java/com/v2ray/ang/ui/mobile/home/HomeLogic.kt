package com.v2ray.ang.ui.mobile.home

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import java.util.Locale
import kotlin.math.ceil

/** A server as the home screen shows it. */
data class HomeServer(
    val guid: String,
    val name: String,
    val flag: String,
    val protocol: String,
    val delayMillis: Long,
)

data class HomeSubscription(
    val id: String,
    val name: String,
    val serverCount: Int,
    val usage: SubscriptionUsageInfo?,
    val canUpdate: Boolean,
    val preview: List<HomeServer>,
)

data class HomeData(
    val totalServers: Int,
    val selected: HomeServer?,
    val subscriptions: List<HomeSubscription>,
)

/** Progress of the link entered on the first-launch screen. */
sealed interface WelcomeState {
    data object Idle : WelcomeState
    data object Loading : WelcomeState
    data class Done(val serverCount: Int) : WelcomeState
    data class Failed(val reason: ImportFailure) : WelcomeState
}

enum class ImportFailure { NO_SERVERS_RECEIVED, NOTHING_FOUND, ALREADY_ADDED }

enum class LinkProblem { EMPTY, UNENCRYPTED, NOT_A_LINK }

/** Pure functions only, so the home screen logic is covered by plain JVM tests. */
object HomeLogic {
    /** Name the importer gives a subscription added by a bare link. */
    const val PLACEHOLDER_SUBSCRIPTION_NAME = "import sub"

    private const val SECONDS_PER_DAY = 86_400.0
    private const val PREVIEW_SIZE = 3

    private val LINK_SCHEMES = listOf(
        "https://",
        AppConfig.VMESS,
        AppConfig.VLESS,
        AppConfig.TROJAN,
        AppConfig.SHADOWSOCKS,
        AppConfig.SOCKS,
        AppConfig.SOCKS4,
        AppConfig.SOCKS5,
        AppConfig.WIREGUARD,
        AppConfig.TUIC,
        AppConfig.HYSTERIA,
        AppConfig.HYSTERIA2,
        AppConfig.HY2,
        AppConfig.MASQUE,
        AppConfig.V2RAYNFMTS,
    )

    /**
     * Checks text typed into the link field. Several links on separate lines and JSON
     * configurations are accepted, as the importer reads both.
     *
     * @return null when the text can be handed to the importer.
     */
    fun linkProblem(text: String): LinkProblem? {
        val value = text.trim()
        if (value.isEmpty()) return LinkProblem.EMPTY
        if (value.startsWith("{") || value.startsWith("[")) return null
        val lines = value.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.any { it.startsWith(AppConfig.HTTP, ignoreCase = true) && !isLocalHttp(it) }) {
            return LinkProblem.UNENCRYPTED
        }
        val allLinks = lines.all { line ->
            isLocalHttp(line) || LINK_SCHEMES.any { scheme ->
                line.length > scheme.length && line.startsWith(scheme, ignoreCase = true)
            }
        }
        return if (allLinks) null else LinkProblem.NOT_A_LINK
    }

    /** Plain HTTP is only accepted from this device or the local network, like the importer does. */
    private fun isLocalHttp(line: String): Boolean {
        if (!line.startsWith(AppConfig.HTTP, ignoreCase = true)) return false
        val host = line.substring(AppConfig.HTTP.length).substringBefore('/').substringBefore(':')
        val octets = host.split('.').mapNotNull { it.toIntOrNull() }
        if (host.split('.').size != 4 || octets.size != 4) return false
        return octets[0] == 127 || octets[0] == 10 ||
                (octets[0] == 192 && octets[1] == 168) ||
                (octets[0] == 172 && octets[1] in 16..31)
    }

    /**
     * Servers an import brought in: links parsed directly, or the content of the subscriptions it
     * added. A server stored in a new default group is in both, so they are not summed.
     */
    fun importedCount(directCount: Int, newSubscriptionSizes: List<Int>): Int =
        maxOf(directCount, newSubscriptionSizes.sum())

    /** The flag emoji a server name starts with, or an empty string. */
    fun leadingFlag(name: String): String {
        val text = name.trimStart()
        if (text.length < 4) return ""
        val first = text.codePointAt(0)
        val second = text.codePointAt(Character.charCount(first))
        val regional = 0x1F1E6..0x1F1FF
        if (first !in regional || second !in regional) return ""
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    fun nameWithoutFlag(name: String): String {
        val flag = leadingFlag(name)
        if (flag.isEmpty()) return name
        return name.trimStart().removePrefix(flag).trim().ifEmpty { name }
    }

    /** Share of the quota used, or null when the subscription has no quota. */
    fun usedFraction(info: SubscriptionUsageInfo): Float? {
        if (info.total <= 0L) return null
        return (info.used.toDouble() / info.total.toDouble()).coerceIn(0.0, 1.0).toFloat()
    }

    /**
     * Whole days until expiry, rounded up so the last day reads as 1.
     *
     * @return null when there is no expiry date, 0 when it has passed.
     */
    fun daysLeft(expireSeconds: Long, nowSeconds: Long): Int? {
        if (expireSeconds <= 0L) return null
        val left = expireSeconds - nowSeconds
        if (left <= 0L) return 0
        return ceil(left / SECONDS_PER_DAY).coerceAtMost(Int.MAX_VALUE.toDouble()).toInt()
    }

    /** The profile title replaces only the importer's placeholder, never a name the user chose. */
    fun displayName(remarks: String, profileTitle: String?): String =
        if (remarks == PLACEHOLDER_SUBSCRIPTION_NAME && !profileTitle.isNullOrBlank()) profileTitle else remarks

    /** The first few servers, with the selected one always among them. */
    fun previewGuids(guids: List<String>, selected: String?): List<String> {
        val top = guids.take(PREVIEW_SIZE)
        if (selected == null || selected in top || selected !in guids) return top
        return top.dropLast(1) + selected
    }

    /**
     * Seconds since the service reported the connection, from two monotonic clock readings.
     *
     * @return null when no start was recorded or the record is from before a reboot.
     */
    fun connectedSeconds(startedAtMillis: Long, nowMillis: Long): Long? {
        if (startedAtMillis <= 0L || nowMillis < startedAtMillis) return null
        return (nowMillis - startedAtMillis) / 1000
    }

    fun formatDuration(seconds: Long): String =
        String.format(Locale.US, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
}

package com.v2ray.ang.ui.mobile.home

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import java.util.Locale
import kotlin.math.ceil

/** A server as the home screen shows it. */
data class HomeServer(
    val guid: String,
    val name: String,
    val flag: String,
    /** Protocol and transport, for example "VLESS, Reality". */
    val protocol: String,
    val delayMillis: Long,
)

/** The server with the delay a running or just finished test reported for it. */
internal fun HomeServer.withLiveDelay(delays: Map<String, Long>): HomeServer =
    delays[guid]?.let { copy(delayMillis = it) } ?: this

data class HomeSubscription(
    val id: String,
    val name: String,
    val serverCount: Int,
    val usage: SubscriptionUsageInfo?,
    val canUpdate: Boolean,
    val preview: List<HomeServer>,
    /** The subscription has an address that can be copied or shown. */
    val hasLink: Boolean = canUpdate,
)

data class HomeData(
    val totalServers: Int,
    val selected: HomeServer?,
    val subscriptions: List<HomeSubscription>,
    /** Whether the service is set to measure the speed, which the traffic graph needs. */
    val showsSpeed: Boolean = false,
)

/** What the card of a subscription is doing after its update button was pressed. */
enum class RefreshPhase { LOADING, DONE }

data class SubscriptionRefresh(val subscriptionId: String, val phase: RefreshPhase)

/** The check of the live connection: running, or finished with a delay below zero on failure. */
sealed interface ConnectionCheck {
    data object Running : ConnectionCheck
    data class Done(val delayMillis: Long) : ConnectionCheck
}

/** Bytes per second through the tunnel, as the service reports them. */
data class TrafficSpeed(val upload: Long, val download: Long)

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

    /** A request through a server slower than these reads as fair or slow. */
    const val FAIR_DELAY_MILLIS = 250L
    const val SLOW_DELAY_MILLIS = 450L
    private const val GOOD_DELAY_MILLIS = 130L

    private val PROTOCOL_NAMES = mapOf(
        "vless" to "VLESS",
        "vmess" to "VMess",
        "trojan" to "Trojan",
        "shadowsocks" to "Shadowsocks",
        "hysteria" to "Hysteria2",
        "hysteria2" to "Hysteria2",
        "wireguard" to "WireGuard",
        "socks" to "SOCKS",
        "http" to "HTTP",
        "masque" to "MASQUE",
    )
    private val SECURITY_NAMES = mapOf("reality" to "Reality", "tls" to "TLS")
    private val TRANSPORT_NAMES = mapOf(
        "ws" to "WebSocket",
        "grpc" to "gRPC",
        "xhttp" to "XHTTP",
        "splithttp" to "XHTTP",
        "httpupgrade" to "HTTPUpgrade",
        "kcp" to "mKCP",
        "quic" to "QUIC",
        "h2" to "HTTP/2",
    )

    /** One outbound of a configuration, as far as the server list describes it. */
    data class Outbound(val protocol: String?, val network: String?, val security: String?)

    /**
     * "VLESS, Reality": the protocols that carry traffic, then what tells them apart. Helper
     * outbounds (direct, block, DNS) are ignored.
     *
     * @return null when nothing in [outbounds] is a known proxy protocol.
     */
    fun describeOutbounds(outbounds: List<Outbound>): String? {
        val proxies = outbounds.filter { it.protocol?.lowercase(Locale.ROOT) in PROTOCOL_NAMES }
        if (proxies.isEmpty()) return null
        val names = proxies.map { PROTOCOL_NAMES.getValue(it.protocol!!.lowercase(Locale.ROOT)) }.distinct()
        val details = proxies.map { outbound ->
            TRANSPORT_NAMES[outbound.network?.lowercase(Locale.ROOT)]
                ?: SECURITY_NAMES[outbound.security?.lowercase(Locale.ROOT)]
        }.distinct()
        val head = names.take(2).joinToString(" + ")
        val detail = details.singleOrNull()
        // Hysteria2 always runs over its own transport, so naming one adds nothing.
        return if (detail == null || names == listOf("Hysteria2")) head else "$head, $detail"
    }

    /**
     * The outbounds of a stored Xray configuration. Only protocol, transport and security are
     * read; addresses and credentials are left alone.
     */
    fun outboundsOfConfig(raw: String): List<Outbound> = try {
        val root = JsonParser.parseString(raw)
        val outbounds = (root as? JsonObject)?.get("outbounds") as? JsonArray
        outbounds?.mapNotNull { element ->
            val outbound = element as? JsonObject ?: return@mapNotNull null
            val stream = outbound.get("streamSettings") as? JsonObject
            Outbound(outbound.text("protocol"), stream?.text("network"), stream?.text("security"))
        }.orEmpty()
    } catch (_: JsonParseException) {
        // Not JSON; the caller falls back to the profile type.
        emptyList()
    }

    private fun JsonObject.text(name: String): String? =
        (get(name) as? JsonPrimitive)?.takeIf { it.isString }?.asString

    /** Lit signal bars out of four; 0 when the test failed or did not run. */
    fun signalBars(delayMillis: Long): Int = when {
        delayMillis <= 0L -> 0
        delayMillis > SLOW_DELAY_MILLIS -> 1
        delayMillis > FAIR_DELAY_MILLIS -> 2
        delayMillis > GOOD_DELAY_MILLIS -> 3
        else -> 4
    }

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

    /** Samples the traffic graph keeps; the service reports one about every three seconds. */
    const val SPEED_HISTORY_SIZE = 30

    fun appendSample(history: List<TrafficSpeed>, sample: TrafficSpeed): List<TrafficSpeed> =
        (history + sample).takeLast(SPEED_HISTORY_SIZE)

    /**
     * Heights of the graph points as parts of the plot, oldest first. The scale follows the largest
     * value of both directions but never drops below [floor], so idle noise stays flat.
     */
    fun graphLevels(values: List<Long>, peak: Long, floor: Long = 32L * 1024L): List<Float> {
        val top = maxOf(peak, floor).toFloat()
        return values.map { (it.coerceAtLeast(0L) / top).coerceAtMost(1f) }
    }

    /** A provider message without blank lines, so the folded form shows as much text as it can. */
    fun collapsedNote(text: String): String =
        text.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")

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

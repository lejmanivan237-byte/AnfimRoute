package com.v2ray.ang.handler

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.util.Locale

/**
 * Finds the TCP address a custom Xray configuration connects to, so that a dead server can be
 * recognised in a second instead of after the native test's timeouts.
 *
 * Only the first outbound is read: the native delay test drops routing, so it measures that one.
 */
object OutboundEndpointParser {
    data class Endpoint(val host: String, val port: Int)

    private val UDP_PROTOCOLS = setOf("hysteria", "hysteria2", "wireguard")
    private val UDP_NETWORKS = setOf("kcp", "mkcp", "quic", "hysteria", "xdrive")

    /**
     * @return null when the first outbound has no address a plain TCP connection can check: it
     * runs over UDP, goes through another outbound or the configuration is not understood.
     */
    fun tcpEndpoint(raw: String): Endpoint? = firstOutbound(raw)?.takeUnless(::usesUdp)?.let(::endpointOf)

    /** The address the first outbound dials directly, over whatever transport. */
    fun endpoint(raw: String): Endpoint? = firstOutbound(raw)?.let(::endpointOf)

    private fun firstOutbound(raw: String): JsonObject? = try {
        val root = JsonParser.parseString(raw) as? JsonObject
        (root?.get("outbounds") as? JsonArray)?.firstObject()
    } catch (_: JsonParseException) {
        // Not JSON; there is nothing to check ahead of the real test.
        null
    }

    private fun usesUdp(outbound: JsonObject): Boolean {
        if (outbound.text("protocol")?.lowercase(Locale.ROOT) in UDP_PROTOCOLS) return true
        val stream = outbound.get("streamSettings") as? JsonObject
        if (stream?.text("network")?.lowercase(Locale.ROOT) in UDP_NETWORKS) return true
        // XHTTP over HTTP/3 is QUIC.
        val alpn = (stream?.get("tlsSettings") as? JsonObject)?.get("alpn") as? JsonArray
        return alpn != null && alpn.size() == 1 && (alpn[0] as? JsonPrimitive)?.asString == "h3"
    }

    private fun endpointOf(outbound: JsonObject): Endpoint? {
        if (outbound.text("protocol") == null) return null
        val stream = outbound.get("streamSettings") as? JsonObject
        val dialer = (stream?.get("sockopt") as? JsonObject)?.text("dialerProxy")
        if (!dialer.isNullOrEmpty() || outbound.get("proxySettings") is JsonObject) return null

        val settings = outbound.get("settings") as? JsonObject ?: return null
        val server = (settings.get("vnext") as? JsonArray)?.firstObject()
            ?: (settings.get("servers") as? JsonArray)?.firstObject()
            ?: settings
        val host = server.text("address")?.trim()?.ifEmpty { null } ?: return null
        val port = (server.get("port") as? JsonPrimitive)?.asString?.toIntOrNull() ?: return null
        return if (port in 1..65535) Endpoint(host, port) else null
    }

    private fun JsonArray.firstObject(): JsonObject? = if (size() > 0) get(0) as? JsonObject else null

    private fun JsonObject.text(name: String): String? =
        (get(name) as? JsonPrimitive)?.takeIf { it.isString }?.asString
}

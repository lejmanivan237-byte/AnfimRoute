package com.v2ray.ang.handler

import com.v2ray.ang.handler.OutboundEndpointParser.Endpoint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class OutboundEndpointParserTest {
    private fun config(outbound: String) = """{"outbounds":[$outbound,{"protocol":"freedom"}]}"""

    @Test
    fun readsVnextServersAndFlatSettings() {
        val vless = config("""{"protocol":"vless","settings":{"vnext":[{"address":"a.example","port":443}]}}""")
        assertEquals(Endpoint("a.example", 443), OutboundEndpointParser.tcpEndpoint(vless))
        val trojan = config("""{"protocol":"trojan","settings":{"servers":[{"address":"b.example","port":"8443"}]}}""")
        assertEquals(Endpoint("b.example", 8443), OutboundEndpointParser.tcpEndpoint(trojan))
        val flat = config("""{"protocol":"vless","settings":{"address":"c.example","port":2053}}""")
        assertEquals(Endpoint("c.example", 2053), OutboundEndpointParser.tcpEndpoint(flat))
    }

    @Test
    fun skipsWhatTcpCannotCheck() {
        val server = """"settings":{"vnext":[{"address":"a.example","port":443}]}"""
        listOf(
            """{"protocol":"hysteria",$server}""",
            """{"protocol":"vless",$server,"streamSettings":{"network":"kcp"}}""",
            """{"protocol":"vless",$server,"streamSettings":{"network":"xhttp","tlsSettings":{"alpn":["h3"]}}}""",
            """{"protocol":"vless",$server,"streamSettings":{"sockopt":{"dialerProxy":"other"}}}""",
            """{"protocol":"vless",$server,"proxySettings":{"tag":"other"}}""",
            """{"protocol":"freedom","settings":{}}""",
        ).forEach { assertNull(OutboundEndpointParser.tcpEndpoint(config(it)), it) }
        assertNull(OutboundEndpointParser.tcpEndpoint("{broken"))
        assertNull(OutboundEndpointParser.tcpEndpoint("[1]"))
        assertNull(OutboundEndpointParser.tcpEndpoint("""{"outbounds":[]}"""))
    }
}

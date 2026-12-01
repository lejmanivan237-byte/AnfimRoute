package com.v2ray.ang.handler

import com.v2ray.ang.enums.PingType
import com.v2ray.ang.handler.OutboundEndpointParser.Endpoint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PingTest {
    @Test
    fun pingType_defaultsToTcp() {
        assertEquals(PingType.TCP, PingType.fromValue(null))
        assertEquals(PingType.TCP, PingType.fromValue("unknown"))
        PingType.entries.forEach { assertEquals(it, PingType.fromValue(it.value)) }
    }

    @Test
    fun parsePingTime_readsTheRoundTrip() {
        val answer = "64 bytes from 192.0.2.1: icmp_seq=1 ttl=55 time=23.7 ms"
        assertEquals(23L, SpeedtestManager.parsePingTime(answer))
        assertEquals(1L, SpeedtestManager.parsePingTime("64 bytes from 192.0.2.1: time=0.043 ms"))
        assertNull(SpeedtestManager.parsePingTime("1 packets transmitted, 0 received, time 0ms"))
    }

    @Test
    fun endpoint_alsoReadsOutboundsThatRunOverUdp() {
        val raw = """{"outbounds":[{"protocol":"hysteria2",
            |"settings":{"servers":[{"address":"h.example","port":443}]}}]}""".trimMargin()
        assertNull(OutboundEndpointParser.tcpEndpoint(raw))
        assertEquals(Endpoint("h.example", 443), OutboundEndpointParser.endpoint(raw))
    }
}

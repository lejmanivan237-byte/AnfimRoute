package com.v2ray.ang.ui.main

import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import com.v2ray.ang.ui.mobile.home.HomeLogic
import com.v2ray.ang.ui.mobile.home.LinkProblem
import com.v2ray.ang.ui.mobile.home.TrafficSpeed
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class HomeLogicTest {
    @Test
    fun linkProblem_acceptsWhatTheImporterReads() {
        assertNull(HomeLogic.linkProblem("https://example.com/sub"))
        assertNull(HomeLogic.linkProblem("  vless://id@example.com:443#name \n"))
        assertNull(HomeLogic.linkProblem("vless://a@h:1\ntrojan://b@h:2"))
        assertNull(HomeLogic.linkProblem("{\"outbounds\": []}"))
        assertNull(HomeLogic.linkProblem("http://192.168.1.5:8080/sub"))
        assertNull(HomeLogic.linkProblem("http://127.0.0.1/sub"))
    }

    @Test
    fun linkProblem_explainsRejections() {
        assertEquals(LinkProblem.EMPTY, HomeLogic.linkProblem("   "))
        assertEquals(LinkProblem.UNENCRYPTED, HomeLogic.linkProblem("http://example.com/sub"))
        assertEquals(LinkProblem.UNENCRYPTED, HomeLogic.linkProblem("http://10.example.com/sub"))
        assertEquals(LinkProblem.NOT_A_LINK, HomeLogic.linkProblem("hello"))
        assertEquals(LinkProblem.NOT_A_LINK, HomeLogic.linkProblem("https://"))
        assertEquals(LinkProblem.NOT_A_LINK, HomeLogic.linkProblem("vless://a@h:1\nhello"))
    }

    @Test
    fun importedCount_countsOnlyWhatTheImportBrought() {
        assertEquals(0, HomeLogic.importedCount(0, emptyList()))
        assertEquals(0, HomeLogic.importedCount(0, listOf(0)))
        assertEquals(2, HomeLogic.importedCount(2, emptyList()))
        assertEquals(55, HomeLogic.importedCount(0, listOf(55)))
        assertEquals(3, HomeLogic.importedCount(3, listOf(3)))
    }

    @Test
    fun leadingFlag_splitsFlagFromName() {
        val flag = "🇳🇱"
        assertEquals(flag, HomeLogic.leadingFlag("$flag Netherlands"))
        assertEquals("Netherlands", HomeLogic.nameWithoutFlag("$flag Netherlands"))
        assertEquals("", HomeLogic.leadingFlag("Netherlands"))
        assertEquals("Netherlands", HomeLogic.nameWithoutFlag("Netherlands"))
        assertEquals(flag, HomeLogic.nameWithoutFlag(flag))
        assertEquals("", HomeLogic.leadingFlag(""))
    }

    @Test
    fun usedFraction_needsAQuotaAndIsCapped() {
        assertNull(HomeLogic.usedFraction(SubscriptionUsageInfo(download = 5)))
        assertEquals(0.5f, HomeLogic.usedFraction(SubscriptionUsageInfo(upload = 2, download = 3, total = 10)))
        assertEquals(1f, HomeLogic.usedFraction(SubscriptionUsageInfo(download = 30, total = 10)))
    }

    @Test
    fun daysLeft_roundsUpAndStopsAtZero() {
        assertNull(HomeLogic.daysLeft(0, 1_000))
        assertEquals(0, HomeLogic.daysLeft(1_000, 1_000))
        assertEquals(0, HomeLogic.daysLeft(900, 1_000))
        assertEquals(1, HomeLogic.daysLeft(1_001, 1_000))
        assertEquals(1, HomeLogic.daysLeft(87_400, 1_000))
        assertEquals(2, HomeLogic.daysLeft(87_401, 1_000))
    }

    @Test
    fun displayName_keepsUserChoice() {
        assertEquals("Panel", HomeLogic.displayName("import sub", "Panel"))
        assertEquals("import sub", HomeLogic.displayName("import sub", null))
        assertEquals("Mine", HomeLogic.displayName("Mine", "Panel"))
    }

    @Test
    fun previewGuids_alwaysContainsSelected() {
        val all = listOf("a", "b", "c", "d", "e")
        assertEquals(listOf("a", "b", "c"), HomeLogic.previewGuids(all, null))
        assertEquals(listOf("a", "b", "c"), HomeLogic.previewGuids(all, "b"))
        assertEquals(listOf("a", "b", "e"), HomeLogic.previewGuids(all, "e"))
        assertEquals(listOf("a", "b", "c"), HomeLogic.previewGuids(all, "other"))
        assertEquals(listOf("a"), HomeLogic.previewGuids(listOf("a"), "a"))
    }

    @Test
    fun describeOutbounds_namesProxyProtocolAndWhatSetsItApart() {
        fun one(protocol: String, network: String? = null, security: String? = null) =
            HomeLogic.describeOutbounds(listOf(HomeLogic.Outbound(protocol, network, security)))
        assertEquals("VLESS, Reality", one("vless", "tcp", "reality"))
        assertEquals("VLESS, XHTTP", one("VLESS", "xhttp", "reality"))
        assertEquals("Trojan, TLS", one("trojan", "tcp", "tls"))
        assertEquals("Hysteria2", one("hysteria", "hysteria", "tls"))
        assertEquals("Shadowsocks", one("shadowsocks"))
        assertNull(one("freedom"))
    }

    @Test
    fun describeOutbounds_skipsHelpersAndDropsDifferingDetails() {
        val outbounds = listOf(
            HomeLogic.Outbound("vless", "tcp", "reality"),
            HomeLogic.Outbound("vless", "ws", "tls"),
            HomeLogic.Outbound("freedom", null, null),
            HomeLogic.Outbound("blackhole", null, null),
        )
        assertEquals("VLESS", HomeLogic.describeOutbounds(outbounds))
        val mixed = listOf(HomeLogic.Outbound("vless", null, null), HomeLogic.Outbound("hysteria2", null, null))
        assertEquals("VLESS + Hysteria2", HomeLogic.describeOutbounds(mixed))
    }

    @Test
    fun outboundsOfConfig_readsProtocolAndStreamOnly() {
        val raw = """{"outbounds":[{"protocol":"vless","streamSettings":{"network":"tcp","security":"reality"}},
            |{"protocol":"freedom"},5]}""".trimMargin()
        assertEquals(
            listOf(HomeLogic.Outbound("vless", "tcp", "reality"), HomeLogic.Outbound("freedom", null, null)),
            HomeLogic.outboundsOfConfig(raw),
        )
        assertEquals(emptyList<HomeLogic.Outbound>(), HomeLogic.outboundsOfConfig("[1]"))
        assertEquals(emptyList<HomeLogic.Outbound>(), HomeLogic.outboundsOfConfig("{broken"))
    }

    @Test
    fun signalBars_followLatency() {
        assertEquals(0, HomeLogic.signalBars(0))
        assertEquals(0, HomeLogic.signalBars(-1))
        assertEquals(4, HomeLogic.signalBars(130))
        assertEquals(3, HomeLogic.signalBars(131))
        assertEquals(2, HomeLogic.signalBars(251))
        assertEquals(1, HomeLogic.signalBars(451))
    }

    @Test
    fun connectedSeconds_ignoresMissingOrStaleStart() {
        assertNull(HomeLogic.connectedSeconds(0, 5_000))
        assertNull(HomeLogic.connectedSeconds(9_000, 5_000))
        assertEquals(4L, HomeLogic.connectedSeconds(1_000, 5_999))
        assertEquals("01:01:05", HomeLogic.formatDuration(3_665))
    }

    @Test
    fun speedHistory_keepsOnlyTheLatestSamples() {
        var history = emptyList<TrafficSpeed>()
        repeat(HomeLogic.SPEED_HISTORY_SIZE + 5) { history = HomeLogic.appendSample(history, TrafficSpeed(0, it.toLong())) }
        assertEquals(HomeLogic.SPEED_HISTORY_SIZE, history.size)
        assertEquals(5L, history.first().download)
        assertEquals(34L, history.last().download)
    }

    @Test
    fun graphLevels_scaleToThePeakButKeepIdleNoiseFlat() {
        assertEquals(listOf(0f, 0.5f, 1f), HomeLogic.graphLevels(listOf(0, 50, 100), peak = 100, floor = 10))
        assertEquals(listOf(0.1f), HomeLogic.graphLevels(listOf(10), peak = 10, floor = 100))
        // A scale still easing up to a new peak must not draw above the plot.
        assertEquals(listOf(1f, 0f), HomeLogic.graphLevels(listOf(200, -1), peak = 100, floor = 10))
    }

    @Test
    fun collapsedNote_dropsBlankLines() {
        assertEquals("first\nsecond", HomeLogic.collapsedNote("first\n\n  \n second \n"))
    }
}

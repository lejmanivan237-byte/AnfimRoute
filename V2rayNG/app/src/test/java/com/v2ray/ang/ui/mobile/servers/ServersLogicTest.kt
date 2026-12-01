package com.v2ray.ang.ui.mobile.servers

import com.v2ray.ang.ui.mobile.home.HomeLogic
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ServersLogicTest {
    private data class Item(val name: String, val delay: Long = 0L, val favorite: Boolean = false, val group: String = "a")

    private fun order(sort: ServerSort, vararg items: Item): List<String> =
        ServersLogic.ordered(items.toList(), sort, { it.favorite }, { it.delay }, { it.name }).map { it.name }

    @Test
    fun `favorites lead every order and keep their own order inside it`() {
        val items = arrayOf(Item("c", 30), Item("a", 20, favorite = true), Item("b", 10), Item("d", 5, favorite = true))
        assertEquals(listOf("a", "d", "c", "b"), order(ServerSort.SUBSCRIPTION, *items))
        assertEquals(listOf("d", "a", "b", "c"), order(ServerSort.PING, *items))
        assertEquals(listOf("a", "d", "b", "c"), order(ServerSort.NAME, *items))
    }

    @Test
    fun `failed and untested servers sort after measured ones`() {
        assertEquals(
            listOf("fast", "slow", "failed", "untested"),
            order(ServerSort.PING, Item("failed", -1), Item("slow", 500), Item("untested"), Item("fast", 40)),
        )
    }

    @Test
    fun `an unknown stored order falls back to the subscription order`() {
        assertEquals(ServerSort.PING, ServerSort.fromValue("ping"))
        assertEquals(ServerSort.SUBSCRIPTION, ServerSort.fromValue(null))
        assertEquals(ServerSort.SUBSCRIPTION, ServerSort.fromValue("speed"))
    }

    @Test
    fun `a favorite is told apart by subscription and name`() {
        assertEquals(ServersLogic.favoriteKey("one", "Germany"), ServersLogic.favoriteKey("one", "Germany"))
        assertFalse(ServersLogic.favoriteKey("one", "Germany") == ServersLogic.favoriteKey("two", "Germany"))
    }

    @Test
    fun `chips let through all, favorites or one protocol`() {
        val protocols = listOf("VLESS", "Shadowsocks")
        assertTrue(ServersLogic.matches(ServerChip.All, favorite = false, protocols = emptyList()))
        assertFalse(ServersLogic.matches(ServerChip.Favorites, favorite = false, protocols = protocols))
        assertTrue(ServersLogic.matches(ServerChip.Favorites, favorite = true, protocols = protocols))
        assertTrue(ServersLogic.matches(ServerChip.Protocol("Shadowsocks"), favorite = false, protocols = protocols))
        assertFalse(ServersLogic.matches(ServerChip.Protocol("Trojan"), favorite = true, protocols = protocols))
    }

    @Test
    fun `cards follow the tab order and a group without a tab is still shown`() {
        val items = listOf(Item("1", group = "x"), Item("2", group = "b"), Item("3", group = "a"), Item("4", group = "b"))
        val sections = ServersLogic.sections(items, listOf("a", "b", "empty")) { it.group }
        assertEquals(listOf("a", "b", "x"), sections.map { it.id })
        assertEquals(listOf("2", "4"), sections[1].items.map { it.name })
    }

    @Test
    fun `a card shows one page and then grows by steps`() {
        assertEquals(ServersLogic.PAGE_SIZE, ServersLogic.shownCount(55, null))
        assertEquals(4, ServersLogic.shownCount(4, null))
        assertEquals(55, ServersLogic.shownCount(55, 65))
        assertEquals(40, ServersLogic.nextStep(40))
        assertEquals(ServersLogic.MORE_STEP, ServersLogic.nextStep(400))
    }

    @Test
    fun `protocol chips name each carrying protocol once and skip helper outbounds`() {
        val outbounds = listOf("vless", "freedom", "VLESS", "blackhole", "hysteria2", "dns")
            .map { HomeLogic.Outbound(it, null, null) }
        assertEquals(listOf("VLESS", "Hysteria2"), HomeLogic.protocolNames(outbounds))
    }
}

package com.v2ray.ang.ui.mobile.servers

/** Which servers the chips under the group tabs let through. */
sealed interface ServerChip {
    data object All : ServerChip
    data object Favorites : ServerChip
    data class Protocol(val name: String) : ServerChip
}

/** The order of a list; favorite servers come first in every one of them. */
enum class ServerSort(val value: String) {
    SUBSCRIPTION("sub"),
    PING("ping"),
    NAME("name");

    companion object {
        fun fromValue(value: String?): ServerSort = entries.firstOrNull { it.value == value } ?: SUBSCRIPTION
    }
}

/** One card of the list: the servers of a subscription. */
data class ServerSection<T>(val id: String, val items: List<T>)

/** Pure functions only, so the servers screen logic is covered by plain JVM tests. */
object ServersLogic {
    /** Rows a card shows before "show more", and how many each tap adds. */
    const val PAGE_SIZE = 15
    const val MORE_STEP = 50

    /**
     * Favorites are remembered by subscription and name: updating a subscription gives every
     * server a new identifier, so the identifier would forget them.
     */
    fun favoriteKey(subscriptionId: String, name: String): String = "$subscriptionId\n$name"

    fun matches(chip: ServerChip, favorite: Boolean, protocols: List<String>): Boolean = when (chip) {
        ServerChip.All -> true
        ServerChip.Favorites -> favorite
        is ServerChip.Protocol -> chip.name in protocols
    }

    /**
     * Favorites first, then the chosen order. Servers without a result sort after the measured
     * ones; equal servers keep the order of the subscription.
     */
    fun <T> ordered(
        items: List<T>,
        sort: ServerSort,
        isFavorite: (T) -> Boolean,
        delayMillis: (T) -> Long,
        name: (T) -> String,
    ): List<T> {
        val sorted = when (sort) {
            ServerSort.SUBSCRIPTION -> items
            ServerSort.PING -> items.sortedBy { item -> delayMillis(item).takeIf { it > 0L } ?: Long.MAX_VALUE }
            ServerSort.NAME -> items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { name(it) })
        }
        val (favorites, others) = sorted.partition(isFavorite)
        return favorites + others
    }

    /**
     * Splits a list into cards, in the order of [groupIds]. Servers of a group that has no tab
     * still get a card, after the others, so nothing disappears from the screen.
     */
    fun <T> sections(items: List<T>, groupIds: List<String>, groupOf: (T) -> String): List<ServerSection<T>> {
        val byGroup = items.groupBy(groupOf)
        val known = groupIds.filter { it in byGroup }
        val others = byGroup.keys.filter { it !in known }
        return (known + others).map { ServerSection(it, byGroup.getValue(it)) }
    }

    /** Rows of a card that are on screen when [requested] were asked for. */
    fun shownCount(total: Int, requested: Int?): Int = minOf(total, requested ?: PAGE_SIZE)

    /** How many rows the next tap on "show more" brings. */
    fun nextStep(rest: Int): Int = minOf(rest, MORE_STEP)
}

package com.v2ray.ang.enums

/** How a server's delay is measured. [value] is what the setting stores. */
enum class PingType(val value: String) {
    /** TCP connect time to the server's address, directly from the phone. Fast and parallel. */
    TCP("tcp"),

    /** A request through the server itself, so it also proves that the profile works. */
    REAL("real"),

    /** ICMP echo to the server's host; many servers do not answer it. */
    ICMP("icmp");

    companion object {
        fun fromValue(value: String?): PingType = entries.firstOrNull { it.value == value } ?: TCP
    }
}

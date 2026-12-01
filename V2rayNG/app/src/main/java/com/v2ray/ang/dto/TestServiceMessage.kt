package com.v2ray.ang.dto

import com.v2ray.ang.enums.PingType
import java.io.Serializable

data class TestServiceMessage(
    val key: Int,
    val subscriptionId: String = "",
    val serverGuids: List<String> = emptyList(),
    val pingType: PingType = PingType.REAL
) : Serializable


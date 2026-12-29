package com.v2ray.ang.ui.mobile

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.v2ray.ang.R

/** The presets store their rule names in Chinese or English; these are shown in the app's language. */
private val PRESET_RULE_NAMES: Map<String, Int> = mapOf(
    "Bypass bittorrent" to R.string.anfim_rule_bittorrent,
    "绕过bittorrent" to R.string.anfim_rule_bittorrent,
    "Block udp443" to R.string.anfim_rule_udp443,
    "阻断udp443" to R.string.anfim_rule_udp443,
    "代理Google" to R.string.anfim_rule_google,
    "Direct LAN IP" to R.string.anfim_rule_lan_ip,
    "绕过局域网IP" to R.string.anfim_rule_lan_ip,
    "Direct LAN domains" to R.string.anfim_rule_lan_domain,
    "绕过局域网域名" to R.string.anfim_rule_lan_domain,
    "代理海外公共DNSIP" to R.string.anfim_rule_foreign_dns_ip,
    "代理海外公共DNS域名" to R.string.anfim_rule_foreign_dns_domain,
    "代理IP" to R.string.anfim_rule_proxy_ip,
    "代理GFW" to R.string.anfim_rule_gfw,
    "最终直连" to R.string.anfim_rule_final_direct,
    "最终代理" to R.string.anfim_rule_final_proxy,
    "绕过中国公共DNSIP" to R.string.anfim_rule_cn_dns_ip,
    "绕过中国公共DNS域名" to R.string.anfim_rule_cn_dns_domain,
    "绕过中国IP" to R.string.anfim_rule_cn_ip,
    "绕过中国域名" to R.string.anfim_rule_cn_domain,
    "Bypass Iran domains" to R.string.anfim_rule_iran_domain,
    "Bypass Iran IP" to R.string.anfim_rule_iran_ip,
    "Bypass Russia domains" to R.string.anfim_rule_russia_domain,
    "Bypass Russia IP" to R.string.anfim_rule_russia_ip,
)

/** A name the person gave is shown as it is. */
@Composable
internal fun ruleTitle(remarks: String?): String =
    PRESET_RULE_NAMES[remarks]?.let { stringResource(it) } ?: remarks.orEmpty()

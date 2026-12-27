package com.xzyht.notifyrelay.base.util

import java.net.Inet4Address
import java.net.NetworkInterface

/** 本机局域网 IPv4 的接口名与地址。 */
data class LanIpv4(
    val interfaceName: String,
    val address: String,
)

/** 返回第一个启用接口上的站点本地 IPv4 地址；读取失败或没有匹配地址时返回 null。 */
fun findLanIpv4(): LanIpv4? {
    val interfaces =
        runCatching { NetworkInterface.getNetworkInterfaces()?.toList().orEmpty() }
            .getOrDefault(emptyList())
    for (iface in interfaces) {
        if (!iface.isUp || iface.isLoopback) continue
        for (address in runCatching { iface.inetAddresses.toList() }.getOrDefault(emptyList())) {
            if (address is Inet4Address && address.isSiteLocalAddress) {
                val host = address.hostAddress ?: continue
                return LanIpv4(iface.name, host)
            }
        }
    }
    return null
}

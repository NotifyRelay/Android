package com.xzyht.notifyrelay.feature.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest

/** 当前活动网络的形态，用于区分普通局域网、热点与 WLAN 直连。 */
internal enum class DiscoveryNetworkType {
    REGULAR,
    HOTSPOT,
    WIFI_DIRECT,
}

/**
 * 设备发现的网络环境观察者。
 *
 * 注册系统默认 [NetworkRequest] 回调：网络可用时总是回调 [onNetworkChanged]；
 * 网络能力变化时仅在进入局域网/WLAN 直连（Wi-Fi、以太网或 Wi-Fi P2P）时回调。
 * 网络类型查询与回调异常按普通局域网处理，不向调用方抛出。
 */
internal class DiscoveryNetworkMonitor(
    private val context: Context,
    private val onNetworkChanged: () -> Unit,
) {
    private val connectivityManager: ConnectivityManager
        get() = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    /** 注册网络回调；每次调用都会替换并注册新的回调。 */
    fun register() {
        val cm = connectivityManager
        networkCallback =
            object : ConnectivityManager.NetworkCallback() {
                private var wasLanNetwork = false

                override fun onAvailable(network: Network) {
                    val capabilities = cm.getNetworkCapabilities(network)
                    val isLanNetwork =
                        capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
                            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true ||
                            capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_WIFI_P2P) == true
                    onNetworkChanged()
                    wasLanNetwork = isLanNetwork
                }

                override fun onLost(network: Network) {
                    wasLanNetwork = false
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities,
                ) {
                    val isLanNetwork =
                        networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                            networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_WIFI_P2P)
                    if (isLanNetwork && !wasLanNetwork) {
                        onNetworkChanged()
                    }
                    wasLanNetwork = isLanNetwork
                }
            }
        cm.registerNetworkCallback(NetworkRequest.Builder().build(), networkCallback!!)
    }

    /** 当前活动网络是否为 WLAN 直连（Wi-Fi P2P）。 */
    fun isWifiDirect(): Boolean = getCurrentNetworkType() == DiscoveryNetworkType.WIFI_DIRECT

    private fun getCurrentNetworkType(): DiscoveryNetworkType {
        try {
            val cm = connectivityManager
            val network = cm.activeNetwork
            val capabilities = cm.getNetworkCapabilities(network)

            if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true &&
                !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            ) {
                return if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_WIFI_P2P)) {
                    DiscoveryNetworkType.WIFI_DIRECT
                } else {
                    DiscoveryNetworkType.HOTSPOT
                }
            }
        } catch (_: Exception) {
        }
        return DiscoveryNetworkType.REGULAR
    }
}

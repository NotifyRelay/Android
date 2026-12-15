package com.xzyht.notifyrelay.feature.sync

import android.content.Context
import android.net.wifi.WifiManager
import com.xzyht.notifyrelay.base.log.Logger

/**
 * 设备发现持有的组播/广播接收锁。
 *
 * Wi-Fi 固件默认过滤组播与广播帧，仅在持有该锁期间放行；不持有时 UDP 广播在
 * 内核/固件层即被丢弃，表现为「对端广播完全收不到、也无任何应用层日志」。
 * 锁由本对象独占持有，不引用计数，与发现线程的启停同生命周期。
 */
internal class DiscoveryMulticastLock(
    private val context: Context,
) {
    private companion object {
        const val TAG = "死神-Discovery"
    }

    private var multicastLock: WifiManager.MulticastLock? = null
    private var multicastLockHeld = false

    /** 获取组播接收锁（重复调用无副作用）；WifiManager 不可用或获取失败时只记日志。 */
    fun acquire() {
        if (multicastLockHeld) return
        try {
            val wifiManager =
                context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                    ?: run {
                        Logger.w(TAG, "[multicastLock] WifiManager 不可用，跳过")
                        return
                    }
            val lock =
                multicastLock ?: wifiManager.createMulticastLock("notifyrelay-discovery").also {
                    it.setReferenceCounted(false)
                    multicastLock = it
                }
            lock.acquire()
            multicastLockHeld = true
            Logger.i(TAG, "[multicastLock] 已获取组播接收锁")
        } catch (e: Exception) {
            Logger.e(TAG, "[multicastLock] 获取组播接收锁失败", e)
        }
    }

    /** 释放组播接收锁（未持有时无副作用）；释放异常仍清除持有标记。 */
    fun release() {
        if (!multicastLockHeld) return
        try {
            multicastLock?.release()
            Logger.i(TAG, "[multicastLock] 已释放组播接收锁")
        } catch (e: Exception) {
            Logger.e(TAG, "[multicastLock] 释放组播接收锁失败", e)
        } finally {
            multicastLockHeld = false
        }
    }
}

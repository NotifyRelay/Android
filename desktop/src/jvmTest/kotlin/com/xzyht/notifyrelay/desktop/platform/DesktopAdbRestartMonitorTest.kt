package com.xzyht.notifyrelay.desktop.platform

import com.xzyht.notifyrelay.desktop.platform.scrcpy.DesktopAdbDeviceResolver
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * tcpip 后的监控重建回调。
 *
 * `adb tcpip` 会重启对端 adbd，设备表基准随之失效；解析器在 tcpip 成功后经该回调
 * 通知常驻服务重置差分基准。回调以注入方式连接两者，故单独锁定注册与触发语义。
 */
class DesktopAdbRestartMonitorTest {
    @Test
    fun 未注册时触发不报错() {
        // 解析器默认回调为空操作：服务未启动时 tcpip 仍可能经按需解析路径发生
        DesktopAdbDeviceResolver.notifyMonitorStale()
    }

    @Test
    fun 注册后触发回调() {
        var count = 0
        DesktopAdbDeviceResolver.setRestartMonitor { count++ }
        DesktopAdbDeviceResolver.notifyMonitorStale()
        DesktopAdbDeviceResolver.notifyMonitorStale()
        assertEquals(2, count)
        // 恢复空操作，避免影响同进程内其它用例
        DesktopAdbDeviceResolver.setRestartMonitor {}
    }

    @Test
    fun 重复注册以后注册者为准() {
        var first = 0
        var second = 0
        DesktopAdbDeviceResolver.setRestartMonitor { first++ }
        DesktopAdbDeviceResolver.setRestartMonitor { second++ }
        DesktopAdbDeviceResolver.notifyMonitorStale()
        assertEquals(0, first)
        assertEquals(1, second)
        DesktopAdbDeviceResolver.setRestartMonitor {}
    }
}

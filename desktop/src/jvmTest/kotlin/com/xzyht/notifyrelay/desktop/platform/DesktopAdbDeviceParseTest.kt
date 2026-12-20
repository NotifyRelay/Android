package com.xzyht.notifyrelay.desktop.platform

import com.xzyht.notifyrelay.desktop.platform.scrcpy.DesktopAdbRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * `adb devices -l` 输出解析与设备类型判定。
 *
 * 解析结果决定常驻轮询的上线下线差分、无线 adb 的连接状态汇总与 scrcpy 的序列号选择，
 * 故对表头、离线行与 mDNS 序列号形态分别锁定。
 */
class DesktopAdbDeviceParseTest {
    @Test
    fun 解析在线设备并取出型号() {
        val devices =
            DesktopAdbRunner.parseDevices(
                "List of devices attached\n" +
                    "R58M12345AB\tdevice product:beyond1 model:SM_G973F device:beyond1 transport_id:1\n" +
                    "192.168.1.5:5555\tdevice product:beyond1 model:SM_G973F device:beyond1 transport_id:2\n",
            )
        assertEquals(2, devices.size)
        assertEquals("R58M12345AB", devices[0].serial)
        assertTrue(devices[0].isOnline)
        assertEquals("SM_G973F", devices[0].model)
        assertFalse(devices[0].isWireless)
    }

    @Test
    fun 离线与未授权行不算在线() {
        val devices =
            DesktopAdbRunner.parseDevices(
                "List of devices attached\n" +
                    "R58M12345AB\toffline\n" +
                    "emulator-5554\tunauthorized\n",
            )
        assertEquals(2, devices.size)
        assertFalse(devices[0].isOnline)
        assertFalse(devices[1].isOnline)
    }

    @Test
    fun 无线序列号判定覆盖冒号与_mdns_形态() {
        val devices =
            DesktopAdbRunner.parseDevices(
                "List of devices attached\n" +
                    "192.168.1.5:5555\tdevice\n" +
                    "adb-R58M12345AB-AbCdEf._adb-tls-connect._tcp\tdevice\n" +
                    "R58M12345AB\tdevice\n",
            )
        assertTrue(devices[0].isWireless)
        assertTrue(devices[1].isWireless)
        assertFalse(devices[2].isWireless)
    }

    @Test
    fun 无线序列号端口取冒号后数值() {
        val devices =
            DesktopAdbRunner.parseDevices(
                "List of devices attached\n" +
                    "192.168.1.5:4321\tdevice\n" +
                    "adb-R58M12345AB-AbCdEf._adb-tls-connect._tcp\tdevice\n",
            )
        assertEquals(4321, devices[0].port)
        assertEquals(5555, devices[1].port)
    }

    @Test
    fun 表头与星号提示行不进结果() {
        val devices =
            DesktopAdbRunner.parseDevices(
                "List of devices attached\n" +
                    "* daemon not running; starting now at tcp:5037\n" +
                    "* daemon started successfully\n",
            )
        assertTrue(devices.isEmpty())
    }
}

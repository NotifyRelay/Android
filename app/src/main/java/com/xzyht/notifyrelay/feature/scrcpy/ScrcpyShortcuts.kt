package com.xzyht.notifyrelay.feature.scrcpy

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import com.xzyht.notifyrelay.core.device.service.state.OnlineDeviceRecord
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceTypePolicy
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyDefaults

/**
 * 设备快捷方式。
 *
 * 固定与动态快捷方式共用同一份目标与参数约定：目标活动是应用自己的全屏投屏活动，
 * 图标由 [ScrcpyIconBitmap] 从 :shared 的矢量描绘。
 */
object ScrcpyShortcuts {
    /** 设备地址参数键。 */
    const val EXTRA_IP = "shortcut_device_ip"

    /** 设备端口参数键。 */
    const val EXTRA_PORT = "shortcut_device_port"

    /** 设备名参数键。 */
    const val EXTRA_NAME = "shortcut_device_name"

    /** 设备标识参数键。 */
    const val EXTRA_UUID = "shortcut_device_uuid"

    private const val MAX_SHORTCUTS = 4

    /**
     * 构造指向全屏投屏活动的启动 Intent。
     *
     * @param context 调用方上下文
     * @param deviceIp 设备地址
     * @param devicePort adb 端口
     * @param deviceName 设备显示名
     * @param deviceUuid 设备标识；无此概念的入口传空
     */
    fun intent(
        context: Context,
        deviceIp: String,
        devicePort: Int = ScrcpyDefaults.ADB_PORT,
        deviceName: String,
        deviceUuid: String = "",
    ): Intent =
        Intent(Intent.ACTION_VIEW).apply {
            component = ComponentName(context, ScrcpyFullscreenActivity::class.java)
            putExtra(EXTRA_IP, deviceIp)
            putExtra(EXTRA_PORT, devicePort)
            putExtra(EXTRA_NAME, deviceName)
            if (deviceUuid.isNotBlank()) putExtra(EXTRA_UUID, deviceUuid)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }

    /**
     * 请求固定一个设备快捷方式。
     *
     * @param context 调用方上下文
     * @param deviceName 设备显示名
     * @param deviceIp 设备地址
     * @param devicePort adb 端口
     * @return 系统是否接受请求
     */
    fun requestPin(
        context: Context,
        deviceName: String,
        deviceIp: String,
        devicePort: Int = ScrcpyDefaults.ADB_PORT,
    ): Boolean {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return false
        if (!manager.isRequestPinShortcutSupported) return false
        val icon = ScrcpyIconBitmap.get(context) ?: return false

        return try {
            val shortcut =
                ShortcutInfo
                    .Builder(context, "pinned_" + deviceIp + "_" + devicePort)
                    .setShortLabel(deviceName)
                    .setLongLabel(deviceName)
                    .setIcon(Icon.createWithBitmap(icon))
                    .setIntent(intent(context, deviceIp, devicePort, deviceName))
                    .build()
            manager.requestPinShortcut(shortcut, null)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * 把在线设备同步为动态快捷方式。
     *
     * @param context 调用方上下文
     * @param onlineDevices 当前在线设备
     */
    fun updateDynamic(
        context: Context,
        onlineDevices: List<OnlineDeviceRecord>,
    ) {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        val icon = ScrcpyIconBitmap.get(context) ?: return

        val shortcuts =
            onlineDevices
                .filter { !DeviceTypePolicy.isPc(it.deviceType) }
                .take(MAX_SHORTCUTS)
                .map { device ->
                    // 携带缓存里的真实设备端口，缺省才回落到 adb 默认端口
                    val target =
                        intent(
                            context = context,
                            deviceIp = device.ip,
                            devicePort = device.port.takeIf { it > 0 } ?: ScrcpyDefaults.ADB_PORT,
                            deviceName = device.displayName,
                            deviceUuid = device.uuid,
                        )
                    ShortcutInfo
                        .Builder(context, "device_" + device.uuid)
                        .setShortLabel(device.displayName)
                        .setIcon(Icon.createWithBitmap(icon))
                        .setIntent(target)
                        .build()
                }

        try {
            manager.dynamicShortcuts = shortcuts
        } catch (_: Exception) {
        }
    }
}

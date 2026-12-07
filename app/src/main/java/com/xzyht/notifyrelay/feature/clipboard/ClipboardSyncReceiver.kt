package com.xzyht.notifyrelay.feature.clipboard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.ToastUtils
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import com.xzyht.notifyrelay.ui.activity.ClipboardSyncActivity

/**
 * 剪贴板同步广播接收器
 * 处理通知中的点击操作
 */
class ClipboardSyncReceiver : BroadcastReceiver() {
    companion object {
        private const val TAG = "ClipboardSyncReceiver"
        const val ACTION_MANUAL_SYNC = "com.xzyht.notifyrelay.CLIPBOARD_MANUAL_SYNC"
        const val ACTION_OPEN_SETTINGS = "com.xzyht.notifyrelay.CLIPBOARD_OPEN_SETTINGS"
    }

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        Logger.d(TAG, "收到广播: ${intent.action}")

        when (intent.action) {
            ACTION_MANUAL_SYNC -> {
                handleManualSync(context)
            }
            ACTION_OPEN_SETTINGS -> {
                handleOpenSettings(context)
            }
        }
    }

    private fun handleManualSync(context: Context) {
        Logger.d(TAG, "执行手动同步")

        try {
            val deviceManager = DeviceConnectionManagerSingleton.getDeviceQuery(context)
            val onlineDevices = deviceManager.getAuthenticatedOnlineCount()

            if (onlineDevices == 0) {
                ToastUtils.showShortToast(context, "没有已连接的设备，无法同步剪贴板")
                Logger.d(TAG, "没有已连接的设备，跳过同步")
                return
            }

            // 启动透明Activity来获取剪贴板数据（解决Android 10+的剪贴板访问限制）
            val syncIntent = Intent(context, ClipboardSyncActivity::class.java)
            syncIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
            context.startActivity(syncIntent)

            // 读取与发送在透明 Activity 里完成，此处不宣称结果
            ToastUtils.showShortToast(context, "正在同步剪贴板")
            Logger.d(TAG, "已启动透明 Activity 读取剪贴板")
        } catch (e: Exception) {
            Logger.e(TAG, "手动同步失败", e)
            ToastUtils.showShortToast(context, "同步失败：${e.message}")
        }
    }

    private fun handleOpenSettings(context: Context) {
        Logger.d(TAG, "打开无障碍服务设置")

        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            context.startActivity(intent)
        } catch (e: Exception) {
            Logger.e(TAG, "打开无障碍设置失败", e)
            try {
                val fallbackIntent =
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = "package:${context.packageName}".toUri()
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                context.startActivity(fallbackIntent)
            } catch (e2: Exception) {
                Logger.e(TAG, "打开应用设置也失败", e2)
            }
        }
    }
}

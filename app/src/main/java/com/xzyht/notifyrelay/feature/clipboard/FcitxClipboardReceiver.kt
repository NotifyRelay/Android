package com.xzyht.notifyrelay.feature.clipboard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import com.xzyht.notifyrelay.feature.share.ClipboardOversizeNotifier
import com.xzyht.notifyrelay.feature.share.ShareIntakeRouter
import notifyrelay.base.log.Logger

class FcitxClipboardReceiver : BroadcastReceiver() {
    companion object {
        private const val TAG = "Fcitx5广播剪切板"
        const val ACTION_CLIPBOARD_BROADCAST = "org.fcitx.fcitx5.android.action.CLIPBOARD_BROADCAST"
        const val EXTRA_ENCRYPTED_DATA = "encrypted_data"
        const val EXTRA_TIMESTAMP = "timestamp"
        const val EXTRA_SENDER_PACKAGE = "sender_package"
    }

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != ACTION_CLIPBOARD_BROADCAST) return

        val encryptedData =
            intent.getByteArrayExtra(EXTRA_ENCRYPTED_DATA) ?: run {
                Logger.w(TAG, "收到 Fcitx5 广播但无加密数据")
                return
            }
        val timestamp = intent.getLongExtra(EXTRA_TIMESTAMP, 0)
        val senderPackage = intent.getStringExtra(EXTRA_SENDER_PACKAGE) ?: return

        Logger.d(TAG, "收到 Fcitx5 剪贴板广播: sender=$senderPackage, timestamp=$timestamp")

        val decryptedText = FcitxClipboardManager.decryptClipboardData(context, encryptedData)
        if (decryptedText == null) return
        // 后台收到超限内容时无法拉起选择界面：改发通知，由用户点击后进入文件通道
        if (decryptedText.toByteArray(Charsets.UTF_8).size > ShareIntakeRouter.CLIPBOARD_THRESHOLD) {
            Logger.d(TAG, "Fcitx5 剪贴板内容超过阈值，转为待发送提示")
            ClipboardOversizeNotifier.notifyOversize(context)
            return
        }
        val deviceManager = DeviceConnectionManagerSingleton.getDeviceQuery(context)
        ClipboardSyncManager.syncTextDirectly(deviceManager, decryptedText, context)
        Logger.d(TAG, "Fcitx5 剪贴板已转发至远端设备")
    }
}

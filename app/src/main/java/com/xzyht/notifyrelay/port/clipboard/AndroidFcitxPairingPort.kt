package com.xzyht.notifyrelay.port.clipboard

import android.content.Context
import com.xzyht.notifyrelay.feature.clipboard.FcitxClipboardManager
import com.xzyht.notifyrelay.shared.platform.port.clipboard.FcitxPairingPort

/**
 * 安卓端 Fcitx5 配对端口。
 *
 * 配对经 Fcitx5 的剪贴板服务完成，密钥落 Android Keystore；
 * 本类只把 [FcitxClipboardManager] 的能力转成界面契约。
 */
internal class AndroidFcitxPairingPort(
    private val context: Context,
) : FcitxPairingPort {
    override fun isPaired(): Boolean = FcitxClipboardManager.isPaired

    override fun restore() {
        FcitxClipboardManager.restorePairedState(context)
    }

    override fun bind() {
        FcitxClipboardManager.bindService(context)
    }

    override fun revoke() {
        FcitxClipboardManager.revokePairing(context)
    }

    override fun requestPairing(
        code: String,
        onResult: (Boolean) -> Unit,
    ) {
        FcitxClipboardManager.requestPairing(context, code, onResult)
    }
}

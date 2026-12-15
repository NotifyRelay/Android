package com.xzyht.notifyrelay.port.clipboard

import android.content.Context
import com.xzyht.notifyrelay.feature.clipboard.FcitxPairingClient
import com.xzyht.notifyrelay.shared.platform.port.clipboard.FcitxPairingPort

/**
 * 安卓端 Fcitx5 配对端口。
 *
 * 配对经 Fcitx5 的剪贴板服务完成，密钥落 Android Keystore；
 * 本类只把 [FcitxPairingClient] 的配对能力转成界面契约。
 */
internal class AndroidFcitxPairingPort(
    private val context: Context,
) : FcitxPairingPort {
    override fun isPaired(): Boolean = FcitxPairingClient.isPaired

    override fun restore() {
        FcitxPairingClient.restorePairedState(context)
    }

    override fun bind() {
        FcitxPairingClient.bindService(context)
    }

    override fun revoke() {
        FcitxPairingClient.revokePairing(context)
    }

    override fun requestPairing(
        code: String,
        onResult: (Boolean) -> Unit,
    ) {
        FcitxPairingClient.requestPairing(context, code, onResult)
    }
}

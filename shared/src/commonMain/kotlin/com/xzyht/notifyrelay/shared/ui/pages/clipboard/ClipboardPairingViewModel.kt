package com.xzyht.notifyrelay.shared.ui.pages.clipboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.xzyht.notifyrelay.shared.platform.port.clipboard.FcitxPairingPort

/**
 * Fcitx5 配对页状态。
 *
 * 配对请求的回调可能晚于页面组合到达（旋转会重建页面，旧的组合作用域已被取消），
 * 因此配对码、配对进度与结果都由本持有者保存：页面只读状态，回调只写状态。
 */
class ClipboardPairingViewModel : ViewModel() {
    /** 是否已完成配对。 */
    var paired by mutableStateOf(false)
        private set

    /** 已输入的六位配对码。 */
    var code by mutableStateOf("")
        private set

    /** 配对进度文案；空串表示没有进行中的提示。 */
    var status by mutableStateOf("")
        private set

    /** 最近一次请求的结果；页面取走后置空并提示。 */
    var lastResult by mutableStateOf<Boolean?>(null)
        private set

    /** 记录用户输入。 */
    fun updateCode(value: String) {
        code = value
    }

    /** 读取端口持久化的配对结果；已配对时不回退为未配对。 */
    fun restore(port: FcitxPairingPort?) {
        port?.restore()
        if (!paired) paired = port?.isPaired() == true
    }

    /**
     * 发起配对。
     *
     * 回调由端口实现决定线程；状态写入对快照是线程安全的，页面在组合期读取。
     */
    fun requestPairing(port: FcitxPairingPort) {
        if (code.length != 6 || status == PAIRING) return
        status = PAIRING
        val submitted = code
        port.requestPairing(submitted) { success ->
            paired = success
            status = if (success) SUCCESS else FAILED
            lastResult = success
        }
    }

    /** 撤销配对并清空页面态。 */
    fun revoke(port: FcitxPairingPort) {
        port.revoke()
        paired = false
        status = ""
        code = ""
    }

    /** 取走最近一次结果；无结果时返回 null。 */
    fun consumeResult(): Boolean? {
        val result = lastResult
        lastResult = null
        return result
    }

    private companion object {
        const val PAIRING = "配对中..."
        const val SUCCESS = "配对成功"
        const val FAILED = "配对失败，请重试"
    }
}

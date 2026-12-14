package com.xzyht.notifyrelay.shared.platform.port.clipboard

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 剪贴板同步端口的平台公共骨架。
 *
 * 持有开关、监听状态与最近结果三个状态流，并实现开关切换的公共流程：更新本地开关状态、
 * 持久化到平台、写入开启/关闭结果文案。子类只需提供初始值与持久化原语。
 *
 * @param initialEnabled 开关初始值。
 * @param initialWatching 监听初始状态。
 * @param persistEnabled 持久化开关值。
 */
abstract class ClipboardSyncPortBase(
    initialEnabled: Boolean,
    initialWatching: Boolean,
) : ClipboardSyncPort {
    private val enabledState = MutableStateFlow(initialEnabled)
    override val enabled: StateFlow<Boolean> = enabledState.asStateFlow()

    private val watchingState = MutableStateFlow(initialWatching)
    override val watching: StateFlow<Boolean> = watchingState.asStateFlow()

    private val resultState = MutableStateFlow<String?>(null)
    override val lastResult: StateFlow<String?> = resultState.asStateFlow()

    /** 由平台实现开关持久化。 */
    protected abstract fun persistEnabled(enabled: Boolean)

    /** 更新监听状态；仅平台生命周期变化时调用。 */
    protected fun setWatching(watching: Boolean) {
        watchingState.value = watching
    }

    /** 写入最近一次同步结果。 */
    protected fun setLastResult(result: String?) {
        resultState.value = result
    }

    override fun setEnabled(enabled: Boolean) {
        enabledState.value = enabled
        persistEnabled(enabled)
        resultState.value = if (enabled) "已开启剪贴板同步" else "已关闭剪贴板同步"
    }
}

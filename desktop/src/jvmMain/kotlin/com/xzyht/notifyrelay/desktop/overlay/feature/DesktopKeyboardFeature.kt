package com.xzyht.notifyrelay.desktop.overlay.feature

import com.xzyht.notifyrelay.desktop.overlay.DesktopOverlayStore
import com.xzyht.notifyrelay.desktop.platform.ui.DesktopOverlaySettings

/**
 * 键盘监控扩展点：封装 [DesktopKeyboardSource] 的生命周期与数据订阅。
 *
 * 启停骨架见 [DesktopOverlayFeature]；两路数据订阅合并为一个关闭句柄。
 */
class DesktopKeyboardFeature(
    val source: DesktopKeyboardSource =
        DesktopKeyboardSource(
            mappingsProvider = { DesktopOverlaySettings.keyboardMappings },
            enabledProvider = { keyboardActive() },
        ),
) : DesktopOverlayFeature(ID) {
    override val available: Boolean get() = source.available

    init {
        register()
    }

    override fun subscribe(): AutoCloseable {
        val stateSubscription = source.observeState { snapshot -> DesktopOverlayStore.putKeyboardState(snapshot) }
        val hintSubscription = source.observeMappingHint { text -> DesktopOverlayStore.putKeyboardHint(text) }
        return AutoCloseable {
            runCatching { stateSubscription.close() }
            runCatching { hintSubscription.close() }
        }
    }

    override fun startSource() {
        source.syncState()
    }

    override fun stopSource() {
        source.uninstall()
    }

    override fun clearSink() {
        DesktopOverlayStore.clearFeatures()
    }

    override fun syncSwitch(enabled: Boolean) {
        source.syncState()
    }

    companion object {
        const val ID = "keyboard"

        /** 键盘项是否处于活动状态：叠加层总开关与键盘项开关同时开启。 */
        fun keyboardActive(): Boolean =
            DesktopOverlaySettings.enabled &&
                DesktopOverlaySettings.keyboardEnabled
    }
}

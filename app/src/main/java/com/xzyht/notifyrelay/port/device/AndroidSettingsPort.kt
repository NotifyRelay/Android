package com.xzyht.notifyrelay.port.device

import com.xzyht.notifyrelay.data.Storage
import com.xzyht.notifyrelay.shared.ui.pages.settings.KEY_DEVELOPER_MODE_ENABLED
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsPort

/** 以 [Storage] 实现 [SettingsPort]。 */
class AndroidSettingsPort : SettingsPort {
    override fun isDeveloperModeEnabled(): Boolean = Storage.getBoolean(KEY_DEVELOPER_MODE_ENABLED, false)

    override fun enableDeveloperMode() {
        Storage.putBoolean(KEY_DEVELOPER_MODE_ENABLED, true)
    }
}

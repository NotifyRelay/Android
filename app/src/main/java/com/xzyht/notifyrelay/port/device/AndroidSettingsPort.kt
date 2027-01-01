package com.xzyht.notifyrelay.port.device

import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.prefBoolean
import com.xzyht.notifyrelay.shared.ui.pages.settings.KEY_DEVELOPER_MODE_ENABLED
import com.xzyht.notifyrelay.shared.ui.pages.settings.SettingsPort

/** 以 [AppPreferences] 实现 [SettingsPort]。 */
class AndroidSettingsPort : SettingsPort {
    override fun isDeveloperModeEnabled(): Boolean = AppPreferences.get(prefBoolean(KEY_DEVELOPER_MODE_ENABLED), false)

    override fun enableDeveloperMode() {
        AppPreferences.set(prefBoolean(KEY_DEVELOPER_MODE_ENABLED), true)
    }
}

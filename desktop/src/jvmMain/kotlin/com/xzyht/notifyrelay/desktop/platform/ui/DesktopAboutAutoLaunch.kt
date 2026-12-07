package com.xzyht.notifyrelay.desktop.platform.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.desktop.platform.window.DesktopToastHost
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.preference.SwitchPreference

/**
 * 关于页的开机自启区块。
 *
 * 读写 [DesktopAutoLaunch]。用户已在系统设置里关闭时勾选态不再强制开启，
 * 改为提示打开系统「启动应用」页手动启用。
 */
@Composable
fun DesktopAboutAutoLaunch() {
    var enabled by remember { mutableStateOf(DesktopAutoLaunch.isEnabled()) }

    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        SwitchPreference(
            title = "开机自启",
            summary = "登录 Windows 后自动启动 NotifyRelay",
            checked = enabled,
            onCheckedChange = { checked ->
                when (DesktopAutoLaunch.setEnabled(checked)) {
                    DesktopAutoLaunch.Outcome.BLOCKED_BY_USER -> {
                        enabled = false
                        DesktopToastHost.show(
                            "开机自启已被系统设置关闭，请到「设置 - 应用 - 启动」中手动启用",
                            DesktopToastHost.Duration.LONG,
                        )
                        DesktopAutoLaunch.openSystemSettings()
                    }

                    DesktopAutoLaunch.Outcome.BLOCKED_BY_POLICY -> {
                        enabled = DesktopAutoLaunch.isEnabled()
                        DesktopToastHost.show(
                            "开机自启被组策略限制，无法在此修改",
                            DesktopToastHost.Duration.LONG,
                        )
                    }

                    DesktopAutoLaunch.Outcome.FAILED -> {
                        enabled = DesktopAutoLaunch.isEnabled()
                        DesktopToastHost.show(
                            "设置开机自启失败，请检查安装状态",
                            DesktopToastHost.Duration.LONG,
                        )
                    }

                    DesktopAutoLaunch.Outcome.CHANGED, DesktopAutoLaunch.Outcome.UNCHANGED ->
                        enabled = DesktopAutoLaunch.isEnabled()
                }
            },
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 8.dp))
    }
}

package com.xzyht.notifyrelay.shared.ui.pages.scrcpy

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.domain.feature.scrcpy.model.ScrcpyDefaults
import com.xzyht.notifyrelay.shared.platform.port.scrcpy.ScrcpySettingsPort
import com.xzyht.notifyrelay.shared.ui.common.glass.rememberAppTextFieldState
import com.xzyht.notifyrelay.shared.ui.common.layout.AppPageLazyColumn
import com.xzyht.notifyrelay.shared.ui.common.layout.SectionSmallTitle
import com.xzyht.notifyrelay.shared.ui.common.theme.UiSpacing
import com.xzyht.notifyrelay.shared.ui.navigation.LocalNavigator
import com.xzyht.notifyrelay.shared.ui.navigation.Route
import com.xzyht.notifyrelay.shared.ui.pages.settings.ScrcpySettingsPageHost
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Clear
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.LocalContentColor

/**
 * 屏幕镜像设置页。
 *
 * 全局字段与按设备字段在同一页编辑：切换设备只重新读取按设备字段，保存时同时写回两份。
 */
@Composable
fun ScrcpySettingsPage() {
    val navigator = LocalNavigator.current
    ScrcpySettingsPageHost(title = "屏幕镜像") { deviceSettings, settingsPort ->
        val settings = deviceSettings.settings
        val update = deviceSettings.update

        val serverRemotePathState = rememberAppTextFieldState(settings.serverRemotePath) { update(settings.copy(serverRemotePath = it)) }

        AppPageLazyColumn(contentPadding = PaddingValues(0.dp), scrollBehavior = null) {
            item {
                SectionSmallTitle("投屏")
                Card {
                    SwitchPreference(
                        title = "启用调试信息",
                        summary = "在全屏界面显示触点数量、设备分辨率和实时 FPS",
                        checked = settings.fullscreenDebugInfoEnabled,
                        onCheckedChange = { update(settings.copy(fullscreenDebugInfoEnabled = it)) },
                    )
                    SwitchPreference(
                        title = "投屏时保持屏幕常亮",
                        summary = "投屏开始后保持本机屏幕常亮，避免锁屏导致 ADB 断开",
                        checked = settings.keepScreenOnWhenStreamingEnabled,
                        onCheckedChange = { update(settings.copy(keepScreenOnWhenStreamingEnabled = it)) },
                    )
                    SwitchPreference(
                        title = "低延迟音频",
                        summary = "启用低延迟音频路径（可能增加功耗）",
                        checked = settings.lowLatency,
                        onCheckedChange = { update(settings.copy(lowLatency = it)) },
                    )
                    ArrowPreference(
                        title = "虚拟按钮排序",
                        summary = "手动排序预览与全屏时的虚拟按钮，并选择哪些按钮展示在外",
                        onClick = { navigator.push(Route.SettingsScrcpyVirtualButtons) },
                    )
                    SwitchPreference(
                        title = "全屏显示虚拟按钮",
                        summary = "在全屏控制页底部显示返回键、主页键等虚拟按钮",
                        checked = settings.showFullscreenVirtualButtons,
                        onCheckedChange = { update(settings.copy(showFullscreenVirtualButtons = it)) },
                    )
                }
            }

            item {
                SectionSmallTitle(if (settingsPort.usesExternalExecutable()) "scrcpy 可执行文件" else "scrcpy-server")
                Card {
                    if (settingsPort.usesExternalExecutable()) {
                        var scrcpyPath by remember(settingsPort) { mutableStateOf(settingsPort.scrcpyExecutablePath()) }
                        var adbPath by remember(settingsPort) { mutableStateOf(settingsPort.adbExecutablePath()) }
                        ToolPathField(
                            title = "scrcpy",
                            path = scrcpyPath,
                            onPick = {
                                settingsPort.pickScrcpyExecutable { picked ->
                                    if (picked != null) {
                                        settingsPort.setScrcpyExecutablePath(picked)
                                        scrcpyPath = picked
                                    }
                                }
                            },
                            onClear = {
                                settingsPort.setScrcpyExecutablePath("")
                                scrcpyPath = ""
                            },
                        )
                        ToolPathField(
                            title = "adb",
                            path = adbPath,
                            onPick = {
                                settingsPort.pickAdbExecutable { picked ->
                                    if (picked != null) {
                                        settingsPort.setAdbExecutablePath(picked)
                                        adbPath = picked
                                    }
                                }
                            },
                            onClear = {
                                settingsPort.setAdbExecutablePath("")
                                adbPath = ""
                            },
                        )
                    } else {
                        Text(
                            text = "自定义 server jar",
                            modifier =
                                Modifier
                                    .padding(horizontal = UiSpacing.CardTitle)
                                    .padding(top = UiSpacing.CardContent, bottom = UiSpacing.FieldLabelBottom),
                            fontWeight = FontWeight.Medium,
                        )
                        ServerUriField(
                            settingsPort = settingsPort,
                            uri = settings.customServerUri,
                            onPicked = { picked -> update(settings.copy(customServerUri = picked)) },
                            onClear = { update(settings.copy(customServerUri = null)) },
                        )
                        Text(
                            text = "设备侧路径",
                            modifier =
                                Modifier
                                    .padding(horizontal = UiSpacing.CardTitle)
                                    .padding(bottom = UiSpacing.FieldLabelBottom),
                            fontWeight = FontWeight.Medium,
                        )
                        TextField(
                            state = serverRemotePathState,
                            label = ScrcpyDefaults.SERVER_REMOTE_PATH,
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = UiSpacing.CardContent)
                                    .padding(bottom = UiSpacing.CardContent),
                        )
                    }
                }
            }

            item {
                SectionSmallTitle("ADB")
                Card {
                    SwitchPreference(
                        title = "配对时自动启用发现服务",
                        summary = "打开配对弹窗后自动搜索可用配对端口",
                        checked = settings.adbPairingAutoDiscoverOnDialogOpen,
                        onCheckedChange = { update(settings.copy(adbPairingAutoDiscoverOnDialogOpen = it)) },
                    )
                    SwitchPreference(
                        title = "自动重连已配对设备",
                        summary = "自动发现开启无线调试的设备并尝试连接",
                        checked = settings.adbAutoReconnectPairedDevice,
                        onCheckedChange = { update(settings.copy(adbAutoReconnectPairedDevice = it)) },
                    )
                    SwitchPreference(
                        title = "局域网发现",
                        summary = "发现服务是否覆盖局域网设备",
                        checked = settings.adbMdnsLanDiscoveryEnabled,
                        onCheckedChange = { update(settings.copy(adbMdnsLanDiscoveryEnabled = it)) },
                    )
                }
            }

            item { Spacer(Modifier.height(UiSpacing.BottomContent)) }
        }
    }
}

/** server jar 的展示与选择；未选择时以默认文件名作占位。 */
@Composable
private fun ServerUriField(
    settingsPort: ScrcpySettingsPort,
    uri: String?,
    onPicked: (String?) -> Unit,
    onClear: () -> Unit,
) {
    TextField(
        state = rememberAppTextFieldState(uri.orEmpty()),
        readOnly = true,
        label = DEFAULT_SERVER_JAR,
        useLabelAsPlaceholder = uri == null,
        lineLimits = TextFieldLineLimits.SingleLine,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = UiSpacing.CardContent)
                .padding(bottom = UiSpacing.CardContent),
        trailingIcon = {
            IconButton(onClick = { if (uri != null) onClear() else settingsPort.pickServerJar(onPicked) }) {
                Symbol(
                    symbol = MiuixIcons.Symbol.Clear,
                    contentDescription = "清空",
                    tint = LocalContentColor.current,
                )
            }
            IconButton(onClick = { settingsPort.pickServerJar(onPicked) }) {
                Symbol(
                    symbol = MiuixIcons.Symbol.Folder,
                    contentDescription = "选择文件",
                    tint = LocalContentColor.current,
                )
            }
        },
    )
}

/** 外部工具路径的展示与选择；未配置时以提示文本占位。 */
@Composable
private fun ToolPathField(
    title: String,
    path: String,
    onPick: () -> Unit,
    onClear: () -> Unit,
) {
    Text(
        text = title,
        modifier =
            Modifier
                .padding(horizontal = UiSpacing.CardTitle)
                .padding(top = UiSpacing.CardContent, bottom = UiSpacing.FieldLabelBottom),
        fontWeight = FontWeight.Medium,
    )
    TextField(
        state = rememberAppTextFieldState(path),
        readOnly = true,
        label = "未配置",
        useLabelAsPlaceholder = path.isBlank(),
        lineLimits = TextFieldLineLimits.SingleLine,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = UiSpacing.CardContent)
                .padding(bottom = UiSpacing.CardContent),
        trailingIcon = {
            IconButton(onClick = onClear) {
                Symbol(
                    symbol = MiuixIcons.Symbol.Clear,
                    contentDescription = "清空",
                    tint = LocalContentColor.current,
                )
            }
            IconButton(onClick = onPick) {
                Symbol(
                    symbol = MiuixIcons.Symbol.Folder,
                    contentDescription = "选择文件",
                    tint = LocalContentColor.current,
                )
            }
        },
    )
}

/** 内置 server jar 的文件名，用作未选择时的占位文本。 */
private const val DEFAULT_SERVER_JAR = "scrcpy-server-v3.3.4"

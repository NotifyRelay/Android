package notifyrelay.shared.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import notifyrelay.shared.ui.common.DoubleClickConfirmButton
import notifyrelay.shared.ui.dialog.PairingCodeInputField
import notifyrelay.shared.ui.port.LocalClipboardSyncPort
import notifyrelay.shared.ui.port.LocalFcitxPairingPort
import notifyrelay.shared.ui.port.LocalFilePickerPort
import notifyrelay.shared.ui.port.LocalToastPort
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 剪贴板同步页。
 *
 * 收发判定（去重、防循环、频率限制、大小阈值）由 Rust core 承担，平台实现经
 * [LocalClipboardSyncPort] 注入。同步开关与 Fcitx5 配对是两件事：关闭同步只停止发送本机内容，
 * 配对保留；撤销配对只能由配对区自己的按钮完成。
 *
 * 三处能力按宿主是否提供端口条件渲染：Fcitx5 配对（仅安卓）、发送文件（两端）、同步开关与状态（两端）。
 *
 * @param modifier 外层修饰符
 */
@Composable
fun ClipboardSyncPage(modifier: Modifier = Modifier) {
    val port = LocalClipboardSyncPort.current ?: error("LocalClipboardSyncPort 未提供")
    val fcitx = LocalFcitxPairingPort.current
    val picker = LocalFilePickerPort.current
    val toast = LocalToastPort.current
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val scope = rememberCoroutineScope()

    val enabled by port.enabled.collectAsState()
    val watching by port.watching.collectAsState()
    val lastResult by port.lastResult.collectAsState()

    // Fcitx5 状态只在有端口时维护；桌面端整段不参与
    var fcitxPaired by remember { mutableStateOf(false) }
    var pairingCode by remember { mutableStateOf("") }
    var pairingState by remember { mutableStateOf("") }

    LaunchedEffect(fcitx) {
        fcitx?.restore()
        fcitxPaired = fcitx?.isPaired() == true
    }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SwitchPreference(
            title = "剪贴板同步",
            summary = "开启后本机与已连接的设备之间自动同步剪贴板文本与图片",
            checked = enabled,
            onCheckedChange = { port.setEnabled(it) },
        )
        Text(
            text =
                when {
                    !enabled -> "已关闭"
                    !watching -> "已开启，但未能监听系统剪贴板"
                    else -> "监听中"
                },
            style = textStyles.body2,
            color = if (enabled && watching) colorScheme.primary else colorScheme.onSurfaceSecondary,
        )
        Button(
            onClick = { port.syncNow() },
            enabled = enabled && watching,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("立即同步当前剪贴板")
        }

        lastResult?.let { result ->
            Text(
                text = result,
                style = textStyles.body2,
                color = colorScheme.onSurfaceSecondary,
            )
        }

        // 发送文件与同步开关无关：本机文件随时可以发给已配对设备
        picker?.let {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Button(onClick = { it.pickFilesToShare() }, modifier = Modifier.fillMaxWidth()) {
                Text("发送文件")
            }
        }

        if (fcitx != null) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(text = "Fcitx5 配对", style = textStyles.body1, color = colorScheme.onSurface)
            Text(
                text = "配对决定输入法剪贴板广播能否被本应用解密；与上面的同步开关互不影响。",
                style = textStyles.body2,
                color = colorScheme.onSurfaceSecondary,
            )
            if (fcitxPaired) {
                Text(text = "配对状态：已配对", style = textStyles.body1, color = colorScheme.primary)
                DoubleClickConfirmButton(
                    text = "撤销配对",
                    confirmText = "确认撤销?",
                    onClick = {},
                    onConfirm = {
                        scope.launch(Dispatchers.IO) {
                            fcitx.revoke()
                            withContext(Dispatchers.Main) {
                                fcitxPaired = false
                                toast.short("已撤销 Fcitx5 配对")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text(text = "配对状态：未配对", style = textStyles.body1, color = colorScheme.error)
                PairingCodeInputField(
                    code = pairingCode,
                    onCodeChange = { pairingCode = it },
                    enabled = pairingState != "配对中...",
                )
                Button(
                    onClick = {
                        if (pairingCode.length != 6) {
                            toast.short("请输入 6 位配对码")
                            return@Button
                        }
                        pairingState = "配对中..."
                        fcitx.requestPairing(pairingCode) { success ->
                            scope.launch(Dispatchers.Main) {
                                if (success) {
                                    fcitxPaired = true
                                    pairingState = "配对成功"
                                    toast.short("Fcitx5 配对成功")
                                } else {
                                    pairingState = "配对失败，请重试"
                                    toast.short("Fcitx5 配对失败")
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("配对")
                }
                if (pairingState.isNotEmpty()) {
                    Text(text = pairingState, style = textStyles.body2, color = colorScheme.onSurfaceSecondary)
                }
            }
        }

        Text(
            text =
                "说明：内容未变、来自对端的回环内容与过于频繁的改动会被自动忽略；" +
                    "超过 2MB 的文本或图片改为文件传输，接收的文件保存到下载目录。",
            style = textStyles.body2,
            color = colorScheme.onSurfaceSecondary,
        )
    }
}

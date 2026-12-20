package com.xzyht.notifyrelay.shared.ui.pages.scrcpy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.xzyht.notifyrelay.shared.ui.common.glass.AppDialog
import com.xzyht.notifyrelay.shared.ui.common.glass.appDigitInputTransformation
import com.xzyht.notifyrelay.shared.ui.common.glass.rememberAppTextFieldState
import com.xzyht.notifyrelay.shared.ui.common.theme.UiSpacing
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField

/**
 * 无线调试配对弹窗。
 *
 * 打开后按 [autoDiscover] 决定是否立即搜索配对端口；自动发现与手动发现共用同一次搜索动作。
 *
 * @param show 是否显示
 * @param enabled 是否可操作
 * @param autoDiscover 打开时是否自动搜索配对端口
 * @param onDiscover 搜索配对端口；返回 null 表示未发现
 * @param onDismissRequest 请求关闭
 * @param onConfirm 确认配对，参数为地址、端口与配对码
 */
@Composable
fun ScrcpyPairingDialog(
    show: Boolean,
    enabled: Boolean,
    autoDiscover: Boolean,
    onDiscover: suspend () -> Pair<String, Int>?,
    onDismissRequest: () -> Unit,
    onConfirm: (host: String, port: String, code: String) -> Unit,
) {
    var host by rememberSaveable(show) { mutableStateOf("") }
    var port by rememberSaveable(show) { mutableStateOf("") }
    var code by rememberSaveable(show) { mutableStateOf("") }
    var discovering by rememberSaveable(show) { mutableStateOf(false) }
    val hostState = rememberAppTextFieldState(host) { host = it }
    val portState = rememberAppTextFieldState(port) { port = it }
    val codeState = rememberAppTextFieldState(code) { code = it }
    val digitTransformation = remember { appDigitInputTransformation() }
    val scope = rememberCoroutineScope()

    suspend fun discover() {
        if (discovering || !enabled) return
        discovering = true
        val found = runCatching { onDiscover() }.getOrNull()
        if (found != null) {
            host = found.first
            port = found.second.toString()
        }
        discovering = false
    }

    LaunchedEffect(show, autoDiscover, enabled) {
        if (show && autoDiscover && !discovering) discover()
    }

    fun clearInputs() {
        host = ""
        port = ""
        code = ""
        discovering = false
    }

    AppDialog(
        show = show,
        title = "使用配对码配对设备",
        summary = "使用六位数的配对码配对新设备",
        onDismissRequest = {
            clearInputs()
            onDismissRequest()
        },
        content = {
            Column {
                TextField(
                    state = hostState,
                    label = "IP 地址",
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth().padding(bottom = UiSpacing.CardContent),
                )
                TextField(
                    state = portState,
                    label = "端口",
                    inputTransformation = digitTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth().padding(bottom = UiSpacing.CardContent),
                )
                TextField(
                    state = codeState,
                    label = "WLAN 配对码",
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth().padding(bottom = UiSpacing.CardContent),
                )
                TextButton(
                    text = if (discovering) "发现中…" else "自动发现",
                    onClick = { scope.launch { discover() } },
                    enabled = enabled && !discovering,
                    modifier = Modifier.fillMaxWidth().padding(bottom = UiSpacing.CardContent),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = UiSpacing.PopupHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(UiSpacing.PopupHorizontal),
                ) {
                    TextButton(
                        text = "取消",
                        onClick = {
                            clearInputs()
                            onDismissRequest()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "配对",
                        onClick = {
                            onConfirm(host.trim(), port.trim(), code.trim())
                            clearInputs()
                        },
                        enabled =
                            enabled &&
                                host.trim().isNotBlank() &&
                                port.trim().isNotBlank() &&
                                code.trim().isNotBlank(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}

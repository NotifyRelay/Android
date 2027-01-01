package com.xzyht.notifyrelay.shared.ui.pages.superisland

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.data.AppPreferences
import com.xzyht.notifyrelay.data.prefBoolean
import com.xzyht.notifyrelay.shared.platform.port.system.LocalSuperIslandDisplayPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalToastPort
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference

/** 测试样本「发送到其他设备」开关的持久化键。 */
const val SUPER_ISLAND_TEST_SEND_TO_DEVICES_KEY = "superisland_send_to_other_devices"

/**
 * 超级岛测试页：按模板库样本逐个触发展示。
 *
 * 样本、开关与分发都在本页：内容来自公共样本定义，展示经 [LocalSuperIslandDisplayPort]；
 * 「发送到其他设备」开启时改走端口的跨设备发送通道。
 */
@Composable
fun SuperIslandTestPage() {
    val displayPort = LocalSuperIslandDisplayPort.current
    val toastPort = LocalToastPort.current
    val variableProgress = remember { mutableStateOf(false) }
    // 直接读持久化值：重启后与界面显示保持一致
    val sendToDevices =
        remember {
            mutableStateOf(AppPreferences.get(prefBoolean(SUPER_ISLAND_TEST_SEND_TO_DEVICES_KEY), false))
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SwitchPreference(
            title = "进度可变",
            summary = if (variableProgress.value) "进度可变 (测试动画效果)" else "进度固定 (测试静态效果)",
            checked = variableProgress.value,
            onCheckedChange = { variableProgress.value = it },
        )

        SwitchPreference(
            title = "发送设置",
            summary = if (sendToDevices.value) "发送到其他设备" else "仅本地测试",
            checked = sendToDevices.value,
            onCheckedChange = {
                sendToDevices.value = it
                AppPreferences.set(prefBoolean(SUPER_ISLAND_TEST_SEND_TO_DEVICES_KEY), it)
            },
        )

        SUPER_ISLAND_TEST_SAMPLE_LABELS.forEach { (sampleId, label) ->
            Button(
                onClick = {
                    val sample = superIslandTestSample(sampleId, variableProgress.value) ?: return@Button
                    val port = displayPort
                    if (port == null) {
                        toastPort.short("未注册超级岛展示端口")
                        return@Button
                    }
                    if (sendToDevices.value) {
                        port.sendToDevices(
                            sourceId = sample.sourceId,
                            title = sample.title,
                            text = sample.text,
                            paramV2Raw = sample.paramV2Raw,
                            picMap = sample.picMap,
                            appName = sample.appName,
                        )
                    } else {
                        port.display(
                            sourceId = sample.sourceId,
                            title = sample.title,
                            text = sample.text,
                            paramV2Raw = sample.paramV2Raw,
                            picMap = sample.picMap,
                            appName = sample.appName,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(label)
            }
        }
    }
}

package com.xzyht.notifyrelay.port.superisland

import android.content.Context
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.feature.device.service.DeviceConnectionManagerSingleton
import com.xzyht.notifyrelay.feature.notification.superisland.SuperIslandConfigUtils
import com.xzyht.notifyrelay.feature.notification.superisland.replica.FloatingReplicaManager
import com.xzyht.notifyrelay.feature.notification.superisland.replica.ReplicaDisplayContent
import com.xzyht.notifyrelay.feature.sync.SuperIslandMessageBuilder
import com.xzyht.notifyrelay.shared.platform.port.system.SuperIslandDisplayPort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 以 [FloatingReplicaManager] 与 [SuperIslandMessageBuilder] 实现超级岛展示端口。
 *
 * 本地展示受「超级岛显示」总开关约束，与自动展示口径一致；
 * 跨设备发送用固定 featureId，使重复点击刷新对端同一张卡片而非新建。
 */
class AndroidSuperIslandDisplayPort(
    private val context: Context,
) : SuperIslandDisplayPort {
    override fun display(
        sourceId: String,
        title: String?,
        text: String?,
        paramV2Raw: String?,
        picMap: Map<String, String>?,
        appName: String?,
    ) {
        if (!SuperIslandConfigUtils.confirmManualRemoteSuperIslandDisplay(context)) return
        FloatingReplicaManager.showFloating(
            context = context,
            content =
                ReplicaDisplayContent(
                    sourceId = sourceId,
                    title = title,
                    text = text,
                    paramV2Raw = paramV2Raw,
                    picMap = picMap,
                    appName = appName,
                ),
        )
    }

    override fun sendToDevices(
        sourceId: String,
        title: String?,
        text: String?,
        paramV2Raw: String?,
        picMap: Map<String, String>?,
        appName: String?,
    ) {
        try {
            val deviceManager = DeviceConnectionManagerSingleton.getDeviceMessage(context)
            // 发送可能涉及图片处理，异步执行避免阻塞界面线程
            CoroutineScope(Dispatchers.IO).launch {
                SuperIslandMessageBuilder.sendSuperIslandData(
                    context = context,
                    superPkg = sourceId,
                    appName = appName,
                    title = title,
                    text = text,
                    time = System.currentTimeMillis(),
                    paramV2Raw = paramV2Raw,
                    picMap = picMap,
                    deviceManager = deviceManager,
                    featureIdOverride = sourceId,
                )
            }
        } catch (e: Exception) {
            Logger.e(TAG, "发送超级岛数据失败: ${e.message}")
        }
    }

    private companion object {
        const val TAG = "超级岛测试"
    }
}

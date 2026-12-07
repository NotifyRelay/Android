package com.xzyht.notifyrelay.desktop.platform.superisland

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.desktop.DataLayerDesktop
import com.xzyht.notifyrelay.desktop.overlay.DesktopOverlayStore
import com.xzyht.notifyrelay.desktop.overlay.SuperIslandEntry
import com.xzyht.notifyrelay.shared.platform.port.system.SuperIslandDisplayPort
import com.xzyht.notifyrelay.superislandui.island.model.core.parseParamV2
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 以叠加层实现超级岛展示端口。
 *
 * 本地展示：桌面端的岛由 GameBar 录制层上的叠加层绘制，展示即写入叠加层状态，
 * 与入站报文走同一条渲染路径，因此形态与远端展示等价。
 *
 * 跨设备发送：与 Android 同一条 DATA_SUPERISLAND 通道，差异计算、合并与 ACK 由 Rust 合并引擎负责，
 * 平台只交全量。
 */
class DesktopSuperIslandDisplayPort : SuperIslandDisplayPort {
    override fun display(
        sourceId: String,
        title: String?,
        text: String?,
        paramV2Raw: String?,
        picMap: Map<String, String>?,
        appName: String?,
    ) {
        val business =
            runCatching {
                paramV2Raw?.let { parseParamV2(it)?.business }
            }.getOrNull()
        DesktopOverlayStore.putSuperIsland(
            SuperIslandEntry(
                sourceKey = sourceId,
                deviceName = appName.orEmpty(),
                title = title,
                text = text,
                paramV2Raw = paramV2Raw,
                pics = picMap?.takeIf { it.isNotEmpty() },
                business = business,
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
        if (!NativeCore.isReady()) return
        val devices = DataLayerDesktop.authenticatedDevices()
        if (devices.isEmpty()) {
            Logger.w(TAG, "没有已认证的设备")
            return
        }
        val content = buildStatePayload(sourceId, appName, title, text, paramV2Raw, picMap)
        devices.forEach { device ->
            runCatching {
                NativeCore.pushSuperislandState(device.uuid, content, false, false)
            }.onFailure { e ->
                Logger.e(TAG, "推送超级岛状态失败: " + device.displayName, e)
            }
        }
    }

    /**
     * 组装全量超级岛状态。
     *
     * 字段名与 Rust 合并引擎对齐，不可改名。
     */
    private fun buildStatePayload(
        superPkg: String,
        appName: String?,
        title: String?,
        text: String?,
        paramV2Raw: String?,
        picMap: Map<String, String>?,
    ): String {
        val payload: JsonObject =
            buildJsonObject {
                put("packageName", superPkg)
                put("appName", appName ?: superPkg)
                put("title", title ?: "")
                put("text", text ?: "")
                put("param_v2_raw", paramV2Raw ?: "")
                put("time", System.currentTimeMillis())
                put("featureIdOverride", superPkg)
                put("isLocked", false)
                if (!picMap.isNullOrEmpty()) {
                    put(
                        "pics",
                        JsonObject(picMap.mapValues { (_, value) -> JsonPrimitive(value) }),
                    )
                }
            }
        return payload.toString()
    }

    private companion object {
        const val TAG = "DesktopSuperIsland"
    }
}

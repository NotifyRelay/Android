package notifyrelay.desktop.overlay

import com.xzyht.notifyrelay.nativecore.NativeCore
import github.xzynine.superislandui.model.core.parseParamV2
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import notifyrelay.base.log.Logger
import notifyrelay.data.database.history.SuperIslandHistoryStore
import notifyrelay.desktop.DataLayerDesktop
import notifyrelay.domain.feature.appslist.InstalledPackagesPortRegistry
import notifyrelay.domain.feature.notification.filter.RemoteFilterPortRegistry
import notifyrelay.domain.feature.notification.history.SuperIslandHistoryContent
import notifyrelay.domain.feature.notification.history.SuperIslandHistoryEntry
import notifyrelay.domain.feature.notification.history.SuperIslandHistoryPortRegistry

/**
 * 桌面端超级岛入站处理。
 *
 * 报文由 Rust core 归一后写入叠加层状态；界面由叠加层窗口用 Compose 渲染。
 */
internal object DesktopSuperIslandInbound {
    private const val TAG = "DesktopSuperIsland"

    private val json = Json { ignoreUnknownKeys = true }

    /** 处理一条超级岛报文。 */
    fun handle(
        deviceUuid: String,
        payload: String,
    ) {
        // 与 Android 一致：先取原包名并映射为本地包名（sourceKey 含包名）
        val rawPkg =
            runCatching {
                (json.parseToJsonElement(payload) as? JsonObject)?.stringField("packageName")
            }.getOrNull().orEmpty()
        val installed = InstalledPackagesPortRegistry.current?.installedPackagesSync() ?: emptySet()
        val mappedPkg =
            runCatching {
                RemoteFilterPortRegistry.current?.mapToLocalPackage(rawPkg, installed)
            }.getOrNull() ?: rawPkg

        val parsed =
            runCatching {
                NativeCore.parseSuperIslandInbound(deviceUuid, mappedPkg, payload)
            }.getOrNull() ?: return

        if (parsed.sourceKey.isBlank()) {
            Logger.w(TAG, "超级岛报文缺少 sourceKey，忽略")
            return
        }

        if (parsed.isEnd) {
            DesktopOverlayStore.removeSuperIsland(parsed.sourceKey)
            return
        }

        val business =
            runCatching {
                parsed.paramV2Raw?.let { parseParamV2(it)?.business }
            }.getOrNull()

        appendHistory(deviceUuid, rawPkg, mappedPkg, parsed, payload)

        val deviceName = DataLayerDesktop.findOnlineDevice(deviceUuid)?.displayName ?: deviceUuid
        DesktopOverlayStore.putSuperIsland(
            SuperIslandEntry(
                sourceKey = parsed.sourceKey,
                deviceName = deviceName,
                title = parsed.title,
                text = parsed.text,
                paramV2Raw = parsed.paramV2Raw,
                pics = parsed.pics.ifEmpty { null },
                business = business,
            ),
        )
    }

    /** 写入超级岛历史并推送刷新信号；与 Android 端 SuperIslandProcessor 同口径，测试数据不入库。 */
    private fun appendHistory(
        deviceUuid: String,
        rawPkg: String,
        mappedPkg: String,
        parsed: com.xzyht.notifyrelay.core.ffi.SuperIslandInbound,
        payload: String,
    ) {
        if (rawPkg.startsWith("test_")) return
        SuperIslandHistoryStore.append(
            SuperIslandHistoryEntry(
                id = System.currentTimeMillis(),
                content =
                    SuperIslandHistoryContent(
                        sourceDeviceUuid = deviceUuid,
                        originalPackage = rawPkg,
                        mappedPackage = mappedPkg,
                        appName = parsed.appName.takeIf { it.isNotBlank() },
                        title = parsed.title?.takeIf { it.isNotBlank() },
                        text = parsed.text?.takeIf { it.isNotBlank() },
                        paramV2Raw = parsed.paramV2Raw?.takeIf { it.isNotBlank() },
                        rawPayload = payload,
                        featureId = parsed.featureId,
                    ),
                picMap = parsed.pics.toMap(),
            ),
        ) {
            SuperIslandHistoryPortRegistry.current?.notifyHistoryChanged()
        }
    }

    /** 读取 JSON 字符串字段。 */
    private fun JsonObject.stringField(field: String): String? = (this[field] as? JsonPrimitive)?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
}

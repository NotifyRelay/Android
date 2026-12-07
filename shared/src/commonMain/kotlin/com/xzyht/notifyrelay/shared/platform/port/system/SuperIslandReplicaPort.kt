package com.xzyht.notifyrelay.shared.platform.port.system

import androidx.compose.runtime.staticCompositionLocalOf
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryEntry

/**
 * 超级岛展示端口。
 *
 * 平台只有这一个展示入口：历史条目复刻与测试样本展示都经它调起平台的超级岛展示能力，
 * 差别只在于内容来自历史还是来自测试样本，转换逻辑留在公共层。
 */
interface SuperIslandDisplayPort {
    /**
     * 展示一条超级岛内容。
     *
     * 实现需自行处理「超级岛显示」总开关：关闭时提示用户并放弃展示。
     *
     * @param sourceId 源标识；同一标识重复展示会刷新原卡片而非新建。
     * @param title 标题。
     * @param text 正文。
     * @param paramV2Raw 超级岛参数原文。
     * @param picMap 图片键到图片原文的映射。
     * @param appName 应用名。
     */
    fun display(
        sourceId: String,
        title: String?,
        text: String?,
        paramV2Raw: String?,
        picMap: Map<String, String>?,
        appName: String? = null,
    )

    /**
     * 把一条超级岛内容发给其他设备。
     *
     * 测试页的「发送到其他设备」用本方法：内容是先在测试机上构造的样板，由对端展示。
     * 平台没有跨设备发送通道时保持默认空实现。
     *
     * @param sourceId 源标识；同一标识重复发送会刷新对端原卡片。
     * @param title 标题。
     * @param text 正文。
     * @param paramV2Raw 超级岛参数原文。
     * @param picMap 图片键到图片原文的映射。
     * @param appName 应用名。
     */
    fun sendToDevices(
        sourceId: String,
        title: String?,
        text: String?,
        paramV2Raw: String?,
        picMap: Map<String, String>?,
        appName: String? = null,
    ) = Unit
}

/** 由宿主提供实现；缺失时历史复刻与测试页均不动作。 */
val LocalSuperIslandDisplayPort = staticCompositionLocalOf<SuperIslandDisplayPort?> { null }

/**
 * 按历史条目的内容复刻一次超级岛展示。
 *
 * 源标识优先取映射后包名，回落原始包名、应用名，最后用条目 id：同一分组内的复刻因此覆盖前一版，
 * 与自动展示「同一来源刷新同一卡片」的口径一致。
 *
 * @param entry 要复刻的历史条目。
 */
fun SuperIslandDisplayPort.displayHistoryEntry(entry: SuperIslandHistoryEntry) {
    val sourceId =
        entry.mappedPackage?.takeIf { it.isNotBlank() }
            ?: entry.originalPackage?.takeIf { it.isNotBlank() }
            ?: entry.appName?.takeIf { it.isNotBlank() }
            ?: entry.id.toString()
    val title =
        entry.title?.takeIf { it.isNotBlank() }
            ?: entry.appName?.takeIf { it.isNotBlank() }
            ?: entry.mappedPackage?.takeIf { it.isNotBlank() }
            ?: entry.originalPackage.orEmpty()
    display(
        sourceId = sourceId,
        title = title,
        text = entry.text,
        paramV2Raw = entry.paramV2Raw,
        picMap = entry.picMap.takeIf { it.isNotEmpty() },
        appName = entry.appName,
    )
}

package com.xzyht.notifyrelay.domain.feature.notification.history

/** 超级岛历史条目的共有内容字段；数据库实体与领域视图都通过委托复用。 */
interface SuperIslandHistoryFields {
    val sourceDeviceUuid: String?
    val originalPackage: String?
    val mappedPackage: String?
    val appName: String?
    val title: String?
    val text: String?
    val paramV2Raw: String?
    val rawPayload: String?
    val featureId: String?
}

/**
 * 超级岛历史条目的共有内容字段实现。
 *
 * 主键 id、事件指纹 contentFingerprint 与图片映射 picMap 由各层自行持有。
 */
data class SuperIslandHistoryContent(
    override val sourceDeviceUuid: String? = null,
    override val originalPackage: String? = null,
    override val mappedPackage: String? = null,
    override val appName: String? = null,
    override val title: String? = null,
    override val text: String? = null,
    override val paramV2Raw: String? = null,
    override val rawPayload: String? = null,
    override val featureId: String? = null,
) : SuperIslandHistoryFields

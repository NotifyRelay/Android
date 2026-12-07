package com.xzyht.notifyrelay.data.database.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryContent
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryFields

/**
 * 超级岛历史记录。
 *
 * 图片引用不在本表：super_island_history_images 按（条目, 图片键）存指向 [SuperIslandImageEntity]
 * 的外键。读取时由仓储装配回 [picMap]，写入时由仓储拆成关联行。
 */
@Entity(
    tableName = "super_island_history",
    indices = [
        Index(name = "index_super_island_feature_id", value = ["featureId"]),
        Index(name = "index_super_island_device_feature", value = ["sourceDeviceUuid", "featureId"]),
        Index(name = "index_super_island_mapped_package_id", value = ["mappedPackage", "id"]),
        Index(name = "index_super_island_original_package_id", value = ["originalPackage", "id"]),
        Index(name = "index_super_island_content_fingerprint", value = ["contentFingerprint"]),
    ],
)
data class SuperIslandHistoryEntity(
    @PrimaryKey(autoGenerate = false) val id: Long,
    @Embedded val content: SuperIslandHistoryContent,
    /**
     * 事件身份指纹；同一活动的多次上报取值相同。
     *
     * 由 [com.xzyht.notifyrelay.data.database.history.SuperIslandContentFingerprint] 计算，
     * 进度、计时误差等随活动推进的字段在计算前已归一化，因此指纹相同即视为同一次事件。
     */
    val contentFingerprint: String? = null,
) : SuperIslandHistoryFields by content {
    /**
     * 图片键到图片原文（或历史遗留的图片 id）的映射。
     *
     * 不落库：由仓储在读取时从关联表装配，写入时拆回关联行。
     */
    @Ignore
    var picMap: Map<String, String> = emptyMap()
}
